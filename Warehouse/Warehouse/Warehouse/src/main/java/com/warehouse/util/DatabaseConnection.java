package com.warehouse.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Класс для управления подключением к базе данных.
 * <p>
 * ОСОБЕННОСТИ РАБОТЫ С СЕТЕВЫМ ФАЙЛОМ:
 * - AUTO_SERVER=TRUE: H2 автоматически запускает мини-сервер при первом подключении
 * - Все последующие подключения идут через этот мини-сервер
 * - H2 сам управляет блокировками и целостностью данных
 */
public class DatabaseConnection {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConnection.class);

    private static HikariDataSource dataSource;

    // Статический блок инициализации - выполняется при первой загрузке класса
    static {
        try {
            createLogsDirectory(); // СОЗДАЕМ ПАПКУ ЛОГОВ
            initializeDataSource();
            initializeDatabaseSchema();
            createIndexes();
            logger.info("Database connection pool initialized successfully");
        } catch (Exception e) {
            logger.error("Failed to initialize database connection pool", e);
            throw new RuntimeException("Database initialization failed. Check database configuration.", e);
        }
    }

    /**
     * Создание папки logs для хранения лог-файлов
     */
    private static void createLogsDirectory() {
        File logsDir = new File("logs");
        if (!logsDir.exists()) {
            boolean created = logsDir.mkdirs();
            if (created) {
                logger.info("Created logs directory: {}", logsDir.getAbsolutePath());
            } else {
                logger.warn("Failed to create logs directory: {}", logsDir.getAbsolutePath());
            }
        } else {
            logger.debug("Logs directory already exists: {}", logsDir.getAbsolutePath());
        }
    }

    /**
     * Инициализация пула соединений HikariCP с оптимальными настройками
     * для многопользовательской работы с сетевым файлом
     */
    private static void initializeDataSource() {
        HikariConfig config = new HikariConfig();

        // Используем getJdbcUrl() вместо прямой ссылки
        config.setJdbcUrl(DatabaseConfig.getJdbcUrl());
        config.setUsername(DatabaseConfig.USERNAME);
        config.setPassword(DatabaseConfig.PASSWORD);
        config.setDriverClassName("org.h2.Driver");

        // Настройки пула соединений
        config.setMaximumPoolSize(DatabaseConfig.MAX_POOL_SIZE);
        config.setMinimumIdle(DatabaseConfig.MIN_IDLE);
        config.setConnectionTimeout(DatabaseConfig.CONNECTION_TIMEOUT);
        config.setIdleTimeout(DatabaseConfig.IDLE_TIMEOUT);
        config.setMaxLifetime(1800000);

        // Дополнительные настройки для сетевой работы
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        dataSource = new HikariDataSource(config);

        logger.debug("HikariCP configured with URL: {}", DatabaseConfig.getJdbcUrl());
    }

    /**
     * Создание таблиц и начальных данных, если они не существуют
     */
    private static void initializeDatabaseSchema() {
        // SQL скрипты для создания таблиц
        String[] createTableQueries = {
                """
        CREATE TABLE IF NOT EXISTS storage_cells (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            name VARCHAR(50) NOT NULL UNIQUE,
            description VARCHAR(255)
        )
        """,
                """
        CREATE TABLE IF NOT EXISTS profiles (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            article VARCHAR(100) NOT NULL CHECK (LENGTH(TRIM(article)) > 0 AND LENGTH(article) <= 100),
            length INT NOT NULL CHECK (length > 0 AND length <= 10000),        -- до 10м
            quantity INT NOT NULL CHECK (quantity >= 0 AND quantity <= 1000000), -- до 1 млн шт
            volume DOUBLE NOT NULL CHECK (volume >= 0 AND volume <= 10000000),   -- до 10,000 км
            color VARCHAR(50) NOT NULL CHECK (LENGTH(TRIM(color)) > 0 AND LENGTH(color) <= 50),
            cell_id BIGINT NOT NULL,
            FOREIGN KEY (cell_id) REFERENCES storage_cells(id) ON DELETE RESTRICT
        )
        """,
                """
        -- Вставляем тестовые ячейки только если их нет
        INSERT INTO storage_cells (name, description)
        SELECT 'А-01', 'Сектор А, ряд 1, верхняя полка'
        WHERE NOT EXISTS (SELECT 1 FROM storage_cells WHERE name = 'А-01')
        """,
                """
        INSERT INTO storage_cells (name, description)
        SELECT 'А-02', 'Сектор А, ряд 1, нижняя полка'
        WHERE NOT EXISTS (SELECT 1 FROM storage_cells WHERE name = 'А-02')
        """,
                """
        INSERT INTO storage_cells (name, description)
        SELECT 'Б-01', 'Сектор Б, ряд 1, проходная зона'
        WHERE NOT EXISTS (SELECT 1 FROM storage_cells WHERE name = 'Б-01')
        """,
                """
        INSERT INTO storage_cells (name, description)
        SELECT 'В-01', 'Сектор В, ряд 1, ближний к выходу'
        WHERE NOT EXISTS (SELECT 1 FROM storage_cells WHERE name = 'В-01')
        """
        };

        try (Connection conn = dataSource.getConnection();
             Statement statement = conn.createStatement()) {

            logger.info("Initializing database schema...");

            // Выполняем все CREATE и INSERT запросы
            for (String query : createTableQueries) {
                try {
                    statement.execute(query);
                    logger.debug("Executed SQL: {}",
                            query.substring(0, Math.min(50, query.length())) + "...");
                } catch (SQLException e) {
                    // Игнорируем ошибки "таблица уже существует" и "дубликат ключа"
                    if (!e.getMessage().contains("already exists") &&
                            !e.getMessage().contains("unique constraint") &&
                            !e.getMessage().contains("Unique index")) {
                        logger.error("SQL execution failed: {}", query, e);
                        throw e;
                    } else {
                        logger.debug("Table or record already exists, continuing...");
                    }
                }
            }

            logger.info("Database schema initialization completed");

        } catch (SQLException e) {
            logger.error("Failed to initialize database schema", e);
            throw new RuntimeException("Schema initialization failed. Check database permissions.", e);
        }
    }

    /**
     * Создание индексов для ускорения поисковых запросов
     */
    private static void createIndexes() {
        String[] createIndexQueries = {
                """
            -- Индексы для ускорения поиска профилей
            CREATE INDEX IF NOT EXISTS idx_profiles_article ON profiles(article)
            """,
                """
            CREATE INDEX IF NOT EXISTS idx_profiles_cell_id ON profiles(cell_id)
            """,
                """
            CREATE INDEX IF NOT EXISTS idx_profiles_color ON profiles(color)
            """,
                """
            CREATE INDEX IF NOT EXISTS idx_profiles_length ON profiles(length)
            """,
                """
            -- Индекс для ускорения поиска ячеек
            CREATE INDEX IF NOT EXISTS idx_storage_cells_name ON storage_cells(name)
            """
        };

        try (Connection conn = dataSource.getConnection();
             Statement statement = conn.createStatement()) {

            conn.setAutoCommit(true);
            logger.info("Creating database indexes...");

            for (String query : createIndexQueries) {
                try {
                    statement.execute(query);
                    logger.debug("Created index: {}", query.substring(0, 60));
                } catch (SQLException e) {
                    // Игнорируем ошибки "индекс уже существует"
                    if (!e.getMessage().contains("already exists")) {
                        logger.warn("Index creation warning: {}", e.getMessage());
                    } else {
                        logger.debug("Index already exists, continuing...");
                    }
                }
            }

            logger.info("Database indexes created successfully");

        } catch (SQLException e) {
            logger.error("Failed to create database indexes", e);
            throw new RuntimeException("Index creation failed", e);
        }
    }

    /**
     * Получение соединения из пула
     * ВАЖНО: Всегда закрывайте соединение после использования!
     *
     * @return Connection - JDBC соединение
     * @throws SQLException - если не удалось получить соединение (проверьте сеть)
     */
    public static Connection getConnection() throws SQLException {
        Connection conn = dataSource.getConnection();
        logger.debug("Connection acquired from pool. Active: {}, Idle: {}",
                dataSource.getHikariPoolMXBean().getActiveConnections(),
                dataSource.getHikariPoolMXBean().getIdleConnections());
        return conn;
    }

    /**
     * Закрытие пула соединений (вызывается при завершении приложения)
     */
    public static void closeDataSource() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            logger.info("Database connection pool closed");
        }
    }

    /**
     * Диагностика подключения - для проверки доступности БД
     */
    public static boolean testConnection() {
        try (Connection ignored = getConnection()) {
            logger.info("Database connection test: SUCCESS");
            return true;
        } catch (SQLException e) {
            logger.error("Database connection test: FAILED - {}", e.getMessage());
            return false;
        }
    }

    /**
     * Получение статистики пула соединений
     */
    public static String getPoolStats() {
        if (dataSource == null || dataSource.isClosed()) {
            return "Connection pool is not initialized";
        }

        var pool = dataSource.getHikariPoolMXBean();
        return String.format(
                "Pool stats: Active=%d, Idle=%d, Total=%d, Waiting=%d",
                pool.getActiveConnections(),
                pool.getIdleConnections(),
                pool.getTotalConnections(),
                pool.getThreadsAwaitingConnection()
        );
    }

    /**
     * Метод для принудительного пересоздания таблиц (для тестирования)
     */
    public static void recreateTables() {
        String[] dropAndCreateQueries = {
                "DROP TABLE IF EXISTS profiles",
                "DROP TABLE IF EXISTS storage_cells",
                """
            CREATE TABLE storage_cells (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                name VARCHAR(50) NOT NULL UNIQUE,
                description VARCHAR(255)
            )
            """,
                """
            CREATE TABLE IF NOT EXISTS profiles (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                article VARCHAR(100) NOT NULL CHECK (LENGTH(TRIM(article)) > 0 AND LENGTH(article) <= 100),
                length INT NOT NULL CHECK (length > 0 AND length <= 10000),        -- до 10м
                quantity INT NOT NULL CHECK (quantity >= 0 AND quantity <= 1000000), -- до 1 млн шт
                volume DOUBLE NOT NULL CHECK (volume >= 0 AND volume <= 10000000),   -- до 10,000 км
                color VARCHAR(50) NOT NULL CHECK (LENGTH(TRIM(color)) > 0 AND LENGTH(color) <= 50),
                cell_id BIGINT NOT NULL,
                FOREIGN KEY (cell_id) REFERENCES storage_cells(id) ON DELETE RESTRICT
            )
            """,
                """
            INSERT INTO storage_cells (id, name, description) VALUES\s
                (1, 'А-01', 'Сектор А, ряд 1, верхняя полка'),
                (2, 'А-02', 'Сектор А, ряд 1, нижняя полка'),
                (3, 'Б-01', 'Сектор Б, ряд 1, проходная зона'),
                (4, 'В-01', 'Сектор В, ряд 1, ближний к выходу')
           \s"""
        };

        try (Connection conn = dataSource.getConnection();
             Statement statement = conn.createStatement()) {

            conn.setAutoCommit(false);

            logger.info("Recreating database tables...");

            for (String query : dropAndCreateQueries) {
                try {
                    statement.execute(query);
                    logger.debug("Executed: {}", query.substring(0, Math.min(50, query.length())) + "...");
                } catch (SQLException e) {
                    logger.warn("Query execution warning: {}", e.getMessage());
                }
            }

            conn.commit();
            logger.info("Database tables recreated successfully");

        } catch (SQLException e) {
            logger.error("Failed to recreate tables", e);
            throw new RuntimeException("Table recreation failed", e);
        }
    }
}