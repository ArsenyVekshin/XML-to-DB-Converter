package com.arsvek.console;

import com.arsvek.db.DbService;
import com.arsvek.xml.XmlParserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Scanner;

public class ConsoleInterface {

    private static final Logger log = LoggerFactory.getLogger(ConsoleInterface.class);

    private final XmlParserService xmlParser;
    private final DbService dbService;
    private final Scanner scanner = new Scanner(System.in);

    public ConsoleInterface(XmlParserService xmlParser, DbService dbService) {
        this.xmlParser = xmlParser;
        this.dbService = dbService;
    }

    public void start() {
        System.out.println("XML-to-DB converter запущен.");
        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            if ("0".equals(choice)) {
                running = false;
            } else {
                handle(choice);
            }
        }
        System.out.println("Завершение работы.");
    }

    private void handle(String choice) {
        try {
            switch (choice) {
                case "1" -> listTables();
                case "2" -> showDdl();
                case "3" -> updateAll();
                case "4" -> updateTable();
                case "5" -> listColumns();
                case "6" -> checkUnique();
                case "7" -> showDdlChange();
                default -> System.out.println("Неверная команда.");
            }
        } catch (Exception e) {
            log.error("Ошибка при выполнении команды:", e);
            System.err.println("Ошибка: " + e.getMessage());
        }
    }

    private void listTables() {
        List<String> tables = xmlParser.getTableNames();
        System.out.println("Таблицы в XML: " + tables);
    }

    private void showDdl() {
        System.out.print("Имя таблицы: ");
        String name = scanner.nextLine().trim();
        System.out.println("\nDDL:\n" + dbService.getTableDDL(name));
    }

    private void updateAll() {
        System.out.println("Обновление всех таблиц...");
        dbService.update();
        System.out.println("Готово.");
    }

    private void updateTable() {
        System.out.print("Имя таблицы: ");
        String name = scanner.nextLine().trim();
        dbService.update(name);
        System.out.println("Таблица '" + name + "' обновлена.");
    }

    private void listColumns() {
        System.out.print("Источник (xml / db): ");
        String source = scanner.nextLine().trim().toLowerCase();
        System.out.print("Имя таблицы: ");
        String name = scanner.nextLine().trim();

        List<String> cols = "db".equals(source)
                ? dbService.getColumnNames(name)
                : xmlParser.getColumnNames(name);

        if (cols.isEmpty()) {
            System.out.println("Столбцы не найдены.");
        } else {
            System.out.println("Столбцы: " + cols);
        }
    }

    private void checkUnique() {
        System.out.print("Имя таблицы: ");
        String table = scanner.nextLine().trim();
        System.out.print("Имя столбца: ");
        String col = scanner.nextLine().trim();
        boolean unique = dbService.isColumnId(table, col);
        System.out.println(unique
                ? "Столбец уникален (PK / Unique Index)"
                : "Столбец не является уникальным");
    }

    private void showDdlChange() {
        System.out.print("Имя таблицы: ");
        String name = scanner.nextLine().trim();
        String ddl = dbService.getDDLChange(name);
        System.out.println(ddl.isBlank()
                ? "Изменений структуры нет."
                : "Необходимые изменения:\n" + ddl);
    }

    private void printMenu() {
        System.out.println("""
                
                === МЕНЮ ===
                1. Список таблиц из XML
                2. DDL таблицы (из XML)
                3. Обновить все таблицы
                4. Обновить конкретную таблицу
                5. Список столбцов (xml/db)
                6. Проверить уникальность столбца (БД)
                7. Показать изменения DDL (xml vs db)
                0. Выход
                """);
        System.out.print("Выберите действие: ");
    }
}
