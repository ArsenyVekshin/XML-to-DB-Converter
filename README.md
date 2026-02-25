# XML-to-DB Converter

## Переменные окружения
| Переменная | Значение по умолчанию |
|------------|-----------------------|
| `XML_URL`  | `https://expro.ru/bitrix/catalog_export/export_Sai.xml` |
| `DB_URL`   | `jdbc:postgresql://localhost:5432/test_db` |
| `DB_USER`  | `postgres` |
| `DB_PASS`  | `postgres` |

Переменные можно задать как через переменные среды, так и напрямую заменить их в docker.compose.yml.
Пример замены: (файл data.xml содержит фрагмент исходных данных, с дополнительным столбцом в таблицу offers)
```bash
  app:
    build: .
    depends_on:
      db:
        condition: service_healthy
    environment:
      #XML_URL: "/work/data.xml" # пример использования локального файла
      XML_URL: "https://expro.ru/bitrix/catalog_export/export_Sai.xml"
      DB_URL: "jdbc:postgresql://db:5432/test_db"
      DB_USER: postgres
      DB_PASS: postgres
    volumes:
      - ./:/work
    stdin_open: true
    tty: true
```

---

## Как запустить
1. Сборка
    ```bash
    docker compose build app
    ```
2. Запуск БД
    ```bash
    docker compose run --rm db
    ```
3. Запуск приложения
    ```bash
    docker compose run --rm app
    ```
4. Подключение к консоли БД 
    ```bash
    docker compose run --rm psql
    ```
## Работа с приложением

После запуска открывается интерактивное меню:

```
=== МЕНЮ ===
1. Список таблиц из XML
2. DDL таблицы (из XML)
3. Обновить все таблицы
4. Обновить конкретную таблицу
5. Список столбцов (xml/db)
6. Проверить уникальность столбца (БД)
7. Показать изменения DDL (xml vs db)
0. Выход
```

| Пункт | Действие |
|-------|----------|
| **1** | Вывести имена таблиц из XML (`currencies`, `categories`, `offers`) |
| **2** | Показать `CREATE TABLE` DDL для выбранной таблицы |
| **3** | Синхронизировать все таблицы (создать/обновить данные) |
| **4** | Синхронизировать одну таблицу |
| **5** | Список столбцов — из XML или из метаданных БД |
| **6** | Проверить, является ли столбец уникальным (PK / Unique Index в БД) |
| **7** | Показать `ALTER TABLE ADD COLUMN` для новых столбцов; выдаёт ошибку, если столбцы были удалены |
