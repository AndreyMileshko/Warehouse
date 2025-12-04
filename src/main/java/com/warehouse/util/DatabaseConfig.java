package com.warehouse.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Класс конфигурации для подключения к базе данных
 */
public class DatabaseConfig {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConfig.class);

    // ЛОКАЛЬНАЯ БАЗА ДЛЯ РАЗРАБОТКИ - ИСПРАВЛЕННЫЙ URL
    public static final String JDBC_URL = "jdbc:h2:file:./warehouse_local_db;AUTO_SERVER=TRUE";

    /**
     * Учетные данные для подключения к БД
     */
    public static final String USERNAME = "warehouse_user";
    public static final String PASSWORD = "warehouse_pass123";

    /**
     * Настройки пула соединений для многопользовательской работы
     */
    public static final int MAX_POOL_SIZE = 10;
    public static final int MIN_IDLE = 2;
    public static final long CONNECTION_TIMEOUT = 30000;
    public static final long IDLE_TIMEOUT = 600000;

    /**
     * Метод для получения URL в зависимости от доступности сетевого пути
     */
    public static String getJdbcUrl() {
        // Всегда используем локальную БД для разработки
        logger.info("Using local database: warehouse_local_db.mv.db");
        return JDBC_URL;
    }

    /**
     * Метод для проверки доступности сетевой папки
     */
    public static String getConnectionInfo() {
        return String.format(
                "Подключение к локальной БД:\n" +
                        "Файл: warehouse_local_db.mv.db\n" +
                        "URL: %s\n" +
                        "Пользователь: %s",
                JDBC_URL, USERNAME
        );
    }
}