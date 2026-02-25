package com.arsvek;

import com.arsvek.config.Config;
import com.arsvek.console.ConsoleInterface;
import com.arsvek.db.DbService;
import com.arsvek.xml.XmlParserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        try {
            System.out.println("Загрузка XML из " + Config.XML_URL + " ...");
            XmlParserService xmlParser = new XmlParserService(Config.XML_URL);

            DbService dbService = new DbService(
                    Config.DB_URL, Config.DB_USER, Config.DB_PASS, xmlParser
            );

            new ConsoleInterface(xmlParser, dbService).start();

        } catch (Exception e) {
            log.error("Ошибка при запуске приложения", e);
            System.err.println("Ошибка запуска: " + e.getMessage());
        }
    }
}
