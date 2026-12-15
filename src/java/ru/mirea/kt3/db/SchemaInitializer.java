package ru.mirea.kt3.db;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Автоинициализация схемы и демонстрационных данных.
 * Если в БД нет таблицы app_user — выполняются db/schema.sql и db/seed.sql
 * (читаются из каталога db/ относительно рабочей директории). Таким
 * образом первый запуск программы разворачивает БД с нуля, а повторные
 * запуски используют уже созданную базу — изменения сохраняются между
 * перезапусками (требование памятки КТ4).
 *
 * SQL-файлы остаются самостоятельными: их можно выполнить и вручную
 * (psql -f schema.sql / RunScript). Этот класс лишь автоматизирует
 * развёртывание для удобства запуска демонстрации.
 */
public final class SchemaInitializer {

    public static final Path SCHEMA = Paths.get("db", "schema.sql");
    public static final Path SEED   = Paths.get("db", "seed.sql");

    private SchemaInitializer() {}

    public static boolean isInitialized(Connection c) throws SQLException {
        // Прямая попытка прочитать из app_user надёжнее getMetaData().getTables(...):
        // не зависит от регистра имён таблиц (H2 хранит app_user в нижнем регистре,
        // PostgreSQL — тоже). Если таблицы нет — SQLException.
        try (Statement st = c.createStatement()) {
            st.executeQuery("SELECT 1 FROM app_user WHERE 1=0");
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    public static void initIfNeeded(Connection c) throws SQLException, IOException {
        if (isInitialized(c)) {
            return;
        }
        System.out.println("[init] База пуста — выполняю db/schema.sql и db/seed.sql ...");
        executeScript(c, SCHEMA);
        executeScript(c, SEED);
        System.out.println("[init] База развёрнута.");
    }

    /** Прочитать SQL-файл, убрать строки комментариев (--), разбить на
     *  операторы по ';' и выполнить каждый. */
    public static void executeScript(Connection c, Path file) throws SQLException, IOException {
        if (!Files.exists(file)) {
            throw new IOException("SQL-файл не найден: " + file.toAbsolutePath()
                    + ". Запускайте программу из корня репозитория.");
        }
        String text = Files.readString(file, StandardCharsets.UTF_8);
        for (String stmt : splitStatements(text)) {
            try (Statement st = c.createStatement()) {
                st.execute(stmt);
            }
        }
    }

    static List<String> splitStatements(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("--")) {
                continue; // строка комментария целиком
            }
            cur.append(line).append('\n');
            // разбиение по ';' — в нашем SQL нет ';' внутри строковых литералов,
            // поэтому простой сплит безопасен
            while (true) {
                int idx = cur.indexOf(";");
                if (idx < 0) break;
                String s = cur.substring(0, idx).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
                cur.delete(0, idx + 1);
            }
        }
        String tail = cur.toString().trim();
        if (!tail.isEmpty()) {
            out.add(tail);
        }
        return out;
    }
}
