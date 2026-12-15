package ru.mirea.kt3.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Конфигурация подключения к БД.
 * Источники (по приоритету): переменные окружения -> файл db.properties
 * в рабочем каталоге -> значения по умолчанию (embedded H2).
 *
 * Реальные пароли НЕ хранятся в коде и НЕ попадают в репозиторий:
 * файл db.properties добавлен в .gitignore; в репозитории лежит только
 * шаблон db.properties.example с заглушками. На машине разработчика
 * создаётся локальная копия db.properties с реальными значениями.
 */
public final class DatabaseConfig {

    private final String url;
    private final String user;
    private final String password;
    private final String driver;

    private DatabaseConfig(String url, String user, String password, String driver) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.driver = driver;
    }

    public String getUrl() { return url; }
    public String getUser() { return user; }
    public String getPassword() { return password; }
    public String getDriver() { return driver; }

    public static DatabaseConfig load() {
        Properties props = new Properties();
        // 1. файл db.properties рядом с программой (если есть)
        Path file = Paths.get("db.properties");
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Не удалось прочитать db.properties: " + e.getMessage(), e);
            }
        }
        // 2. переменные окружения перекрывают файл
        overrideWithEnv(props);
        // 3. значения по умолчанию (embedded H2, режим совместимости с PostgreSQL)
        String url  = props.getProperty("jdbc.url",
                "jdbc:h2:file:./data/kt4db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE");
        String user = props.getProperty("jdbc.user", "sa");
        String pwd  = props.getProperty("jdbc.password", "");
        String drv  = props.getProperty("jdbc.driver", "org.h2.Driver");
        return new DatabaseConfig(url, user, pwd, drv);
    }

    private static void overrideWithEnv(Properties props) {
        putIfEnv(props, "jdbc.url",      "JDBC_URL");
        putIfEnv(props, "jdbc.user",     "JDBC_USER");
        putIfEnv(props, "jdbc.password", "JDBC_PASSWORD");
        putIfEnv(props, "jdbc.driver",   "JDBC_DRIVER");
    }

    private static void putIfEnv(Properties props, String key, String env) {
        String v = System.getenv(env);
        if (v != null && !v.isBlank()) {
            props.setProperty(key, v);
        }
    }
}
