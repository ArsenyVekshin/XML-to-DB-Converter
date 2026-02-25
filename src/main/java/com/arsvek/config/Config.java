package com.arsvek.config;

public class Config {

    public static final String XML_URL = env(
            "XML_URL",
            "https://expro.ru/bitrix/catalog_export/export_Sai.xml"
    );

    public static final String DB_URL = env(
            "DB_URL",
            "jdbc:postgresql://localhost:5432/test_db"
    );

    public static final String DB_USER = env("DB_USER", "postgres");
    public static final String DB_PASS = env("DB_PASS", "postgres");

    private static String env(String key, String defaultValue) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val : defaultValue;
    }
}
