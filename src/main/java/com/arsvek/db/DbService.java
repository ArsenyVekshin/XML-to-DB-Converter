package com.arsvek.db;

import com.arsvek.xml.XmlParserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;
import java.util.stream.Collectors;

public class DbService {

    private static final Logger log = LoggerFactory.getLogger(DbService.class);

    private final String dbUrl;
    private final String user;
    private final String password;
    private final XmlParserService xmlParser;

    public DbService(String dbUrl, String user, String password, XmlParserService xmlParser) {
        this.dbUrl = dbUrl;
        this.user = user;
        this.password = password;
        this.xmlParser = xmlParser;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, user, password);
    }

    public String getTableDDL(String tableName) {
        List<String> columns = xmlParser.getColumnNames(tableName);
        if (columns.isEmpty()) {
            throw new RuntimeException("В XML не найдено столбцов для таблицы: " + tableName);
        }

        String pk = pickPrimaryKey(tableName, columns);

        StringBuilder ddl = new StringBuilder("CREATE TABLE IF NOT EXISTS ")
                .append(quote(tableName)).append(" (\n");

        for (String col : columns) {
            ddl.append("    ").append(quote(col)).append(" TEXT");
            if (col.equalsIgnoreCase(pk)) {
                ddl.append(" PRIMARY KEY");
            }
            ddl.append(",\n");
        }
        ddl.setLength(ddl.length() - 2);
        ddl.append("\n);");

        return ddl.toString();
    }

    public List<String> getColumnNames(String tableName) {
        List<String> columns = new ArrayList<>();
        try (Connection conn = getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getColumns(null, null, tableName.toLowerCase(), null)) {
                while (rs.next()) {
                    columns.add(rs.getString("COLUMN_NAME"));
                }
            }
        } catch (SQLException e) {
            log.error("Ошибка при получении столбцов таблицы {}: {}", tableName, e.getMessage());
        }
        return columns;
    }

    public boolean isColumnId(String tableName, String columnName) {
        try (Connection conn = getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();

            try (ResultSet pk = meta.getPrimaryKeys(null, null, tableName.toLowerCase())) {
                while (pk.next()) {
                    if (columnName.equalsIgnoreCase(pk.getString("COLUMN_NAME"))) return true;
                }
            }

            try (ResultSet idx = meta.getIndexInfo(null, null, tableName.toLowerCase(), true, false)) {
                while (idx.next()) {
                    if (columnName.equalsIgnoreCase(idx.getString("COLUMN_NAME"))) return true;
                }
            }
        } catch (SQLException e) {
            log.error("Ошибка проверки уникальности столбца {}.{}: {}", tableName, columnName, e.getMessage());
        }
        return false;
    }

    public String getDDLChange(String tableName) {
        List<String> dbCols = getColumnNames(tableName);
        if (dbCols.isEmpty()) return "";

        List<String> xmlCols = xmlParser.getColumnNames(tableName);

        StringBuilder alter = new StringBuilder();
        for (String xmlCol : xmlCols) {
            if (dbCols.stream().noneMatch(d -> d.equalsIgnoreCase(xmlCol))) {
                if (!alter.isEmpty()) alter.append("\n");
                alter.append("ALTER TABLE ")
                        .append(quote(tableName))
                        .append(" ADD COLUMN ")
                        .append(quote(xmlCol))
                        .append(" TEXT;");
            }
        }
        return alter.toString();
    }

    public void update() {
        for (String table : xmlParser.getTableNames()) {
            update(table);
        }
    }

    public void update(String tableName) {
        List<Map<String, String>> data = xmlParser.getTableData(tableName);
        if (data.isEmpty()) {
            log.warn("Нет данных в XML для таблицы '{}'", tableName);
            return;
        }

        try (Connection conn = getConnection()) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(getTableDDL(tableName));
            }

            String alterSql = getDDLChange(tableName);
            if (!alterSql.isBlank()) {
                log.info("Добавляю новые столбцы в '{}': \n{}", tableName, alterSql);
                try (Statement stmt = conn.createStatement()) {
                    for (String line : alterSql.split("\n")) {
                        if (!line.isBlank()) stmt.execute(line);
                    }
                }
            }

            List<String> xmlCols = xmlParser.getColumnNames(tableName);
            conn.setAutoCommit(false);
            try {
                batchUpsert(conn, tableName, xmlCols, data);
                conn.commit();
                log.info("Таблица '{}' обновлена: {} строк", tableName, data.size());
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }

        } catch (RuntimeException e) {
            throw e;
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка БД при обновлении таблицы '" + tableName + "'", e);
        }
    }

    private void batchUpsert(Connection conn, String tableName, List<String> columns,
                             List<Map<String, String>> data) throws SQLException {
        String pk = pickPrimaryKey(tableName, columns);

        String colList = columns.stream()
                .map(this::quote)
                .collect(Collectors.joining(", "));
        String placeholders = columns.stream()
                .map(c -> "?")
                .collect(Collectors.joining(", "));
        String updateSet = columns.stream()
                .filter(c -> !c.equalsIgnoreCase(pk))
                .map(c -> quote(c) + " = EXCLUDED." + quote(c))
                .collect(Collectors.joining(", "));

        String sql = String.format(
                "INSERT INTO %s (%s) VALUES (%s) ON CONFLICT (%s) DO UPDATE SET %s",
                quote(tableName), colList, placeholders, quote(pk), updateSet
        );

        int skipped = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Map<String, String> row : data) {
                String pkValue = row.get(pk);
                if (pkValue == null || pkValue.isBlank()) {
                    log.warn("Пропуск строки: пустой первичный ключ '{}' (id={})", pk, row.get("id"));
                    skipped++;
                    continue;
                }
                for (int i = 0; i < columns.size(); i++) {
                    ps.setString(i + 1, row.getOrDefault(columns.get(i), null));
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
        if (skipped > 0) {
            log.warn("Таблица '{}': пропущено {} строк без первичного ключа '{}'", tableName, skipped, pk);
        }
    }

    private String pickPrimaryKey(String tableName, List<String> columns) {
        if ("offers".equalsIgnoreCase(tableName)) {
            return columns.stream()
                    .filter(c -> c.equalsIgnoreCase("vendorCode"))
                    .findFirst()
                    .orElseGet(() -> pickById(columns));
        }
        return pickById(columns);
    }

    private String pickById(List<String> columns) {
        return columns.stream()
                .filter(c -> c.equalsIgnoreCase("id"))
                .findFirst()
                .orElse(columns.get(0));
    }

    private String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
