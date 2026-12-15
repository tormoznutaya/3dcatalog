package ru.mirea.kt3.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Фабрика подключений к БД. Драйвер загружается через Class.forName,
 * соединение открывается один раз на время работы программы и закрывается
 * в Main через try-with-resources / close().
 */
public final class ConnectionManager {

    private final DatabaseConfig config;
    private Connection connection;

    public ConnectionManager(DatabaseConfig config) {
        this.config = config;
    }

    public Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                Class.forName(config.getDriver());
                connection = DriverManager.getConnection(config.getUrl(), config.getUser(), config.getPassword());
            }
            return connection;
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("JDBC-драйвер не найден: " + config.getDriver()
                    + ". Добавьте JAR драйвера в classpath.", e);
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось подключиться к БД: " + e.getMessage(), e);
        }
    }

    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // закрытие в конце работы — ошибки не критичны
            }
        }
    }
}
