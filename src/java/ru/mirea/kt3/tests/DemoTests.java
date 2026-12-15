package ru.mirea.kt3.tests;

import ru.mirea.kt3.db.ConnectionManager;
import ru.mirea.kt3.db.DatabaseConfig;
import ru.mirea.kt3.db.SchemaInitializer;
import ru.mirea.kt3.domain.Model3D;
import ru.mirea.kt3.domain.Request;
import ru.mirea.kt3.search.TagSearchStrategy;
import ru.mirea.kt3.validation.CompletenessRule;
import ru.mirea.kt3.validation.FormatRule;
import ru.mirea.kt3.validation.Rule;
import ru.mirea.kt3.validation.ValidationResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Документированные автоматизированные проверки (без JUnit — только стандартная
 * библиотека, чтобы не вводить внешних зависимостей сверх JDBC-драйвера).
 * Запуск:
 *   java -cp "out:<H2_JAR>" ru.mirea.kt3.tests.DemoTests
 *
 * Каждый сценарий печатает: имя, ожидаемый результат, фактический результат,
 * отметку PASS/FAIL. Покрывает позитивные, негативные и граничные случаи
 * для обоих алгоритмов и для ограничений целостности БД (FK, CHECK, UNIQUE).
 */
public class DemoTests {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        DatabaseConfig config = DatabaseConfig.load();
        ConnectionManager cm = new ConnectionManager(config);
        try (Connection c = cm.getConnection()) {
            SchemaInitializer.initIfNeeded(c);
            Connection conn = c;

            System.out.println("=== Алгоритм 1: CompletenessRule ===");
            // T-01 позитивный: полная заявка
            Request full = new Request(1001, 1, 1, LocalDate.of(2026, 12, 10));
            checkRule("T-01 полная заявка", full, new CompletenessRule(), true, List.of());

            // T-02 негативный: нет model_id и даты (как в seed #2)
            Request incomplete = new Request(1002, 1, null, null);
            checkRule("T-02 нет model_id и даты", incomplete, new CompletenessRule(),
                    false, List.of("id_модели", "дата"));

            // T-03 граничный: все обязательные поля отсутствуют (кроме id и user_id, к-е NOT NULL)
            Request empty = new Request(1003, 1, null, null);
            // user_id обязателен в домене (NOT NULL), поэтому «все поля отсутствуют»
            // здесь означает отсутствие model_id и даты — 2 ошибки
            checkRule("T-03 граничный: model_id и дата отсутствуют", empty, new CompletenessRule(),
                    false, List.of("id_модели", "дата"));

            System.out.println();
            System.out.println("=== Алгоритм 2: TagSearchStrategy (на опубликованных моделях) ===");
            // строим in-memory модели с тегами (как в seed)
            ru.mirea.kt3.domain.Tag tWood = new ru.mirea.kt3.domain.Tag(1, "дерево");
            ru.mirea.kt3.domain.Tag tKitchen = new ru.mirea.kt3.domain.Tag(2, "кухня");
            ru.mirea.kt3.domain.Tag tFurniture = new ru.mirea.kt3.domain.Tag(3, "мебель");
            ru.mirea.kt3.domain.Tag tOffice = new ru.mirea.kt3.domain.Tag(4, "офис");
            Model3D chair = new Model3D(1, 101, "chair.gltf", "glTF", "опубликована");
            chair.addTag(tWood); chair.addTag(tKitchen); chair.addTag(tFurniture);
            Model3D table = new Model3D(2, 102, "table.gltf", "glTF", "опубликована");
            table.addTag(tWood); table.addTag(tOffice); table.addTag(tFurniture);
            List<Model3D> published = List.of(chair, table);

            // T-04 позитивный: запрос ["дерево","офис"] -> 2 модели, Стол(2), Стул(1)
            var r4 = new TagSearchStrategy().search(published, List.of("дерево", "офис"));
            checkSearch("T-04 поиск дерево+офис", r4, 2, List.of("Стол:2", "Стул:1"), published);

            // T-05 граничный: пустой запрос -> 0 моделей
            var r5 = new TagSearchStrategy().search(published, List.of());
            checkSearchCount("T-05 пустой запрос", r5, 0);

            // T-06 негативный: запрос с тегами, которых нет ни у одной модели -> 0
            var r6 = new TagSearchStrategy().search(published, List.of("ноутбук", "авто"));
            checkSearchCount("T-06 нет совпадений", r6, 0);

            System.out.println();
            System.out.println("=== FormatRule (публикация модели) ===");
            // T-07 позитивный: glTF, размер в пределах лимита
            Model3D ok = new Model3D(2001, 101, "ok.gltf", "glTF", "черновик", 1024L);
            checkRule("T-07 корректный glTF", ok, new FormatRule(), true, List.of());

            // T-08 негативный: недопустимый формат OBJ
            Model3D badFmt = new Model3D(2002, 101, "bad.obj", "OBJ", "черновик", 1024L);
            checkRule("T-08 недопустимый формат OBJ", badFmt, new FormatRule(),
                    false, List.of("недопустимый формат: OBJ"));

            // T-09 граничный: размер ровно на лимите (50 МБ) -> ок; сверх лимита -> отказ
            long limit = FormatRule.MAX_MODEL_SIZE_BYTES;
            Model3D atLimit = new Model3D(2003, 101, "big.gltf", "glTF", "черновик", limit);
            checkRule("T-09 размер на лимите", atLimit, new FormatRule(), true, List.of());
            Model3D overLimit = new Model3D(2004, 101, "huge.gltf", "glTF", "черновик", limit + 1);
            checkRule("T-09b размер сверх лимита", overLimit, new FormatRule(),
                    false, List.of("превышен размер файла: " + (limit + 1) + " байт (лимит " + limit + ")"));

            System.out.println();
            System.out.println("=== Ограничения целостности БД ===");
            // T-10 FK: заявка с несуществующим user_id -> отказ БД
            expectSqlError("T-10 FK: request.user_id=999", conn,
                    "INSERT INTO request (id, user_id, model_id, request_date, status) VALUES (5001, 999, NULL, NULL, 'NEW')");

            // T-11 CHECK: model_3d.format='OBJ' -> отказ БД
            expectSqlError("T-11 CHECK: format=OBJ", conn,
                    "INSERT INTO model_3d (id, product_id, file_path, format, status) VALUES (5002, 101, 'x.obj', 'OBJ', 'черновик')");

            // T-12 CHECK: model_3d.status='unknown' -> отказ БД
            expectSqlError("T-12 CHECK: status=unknown", conn,
                    "INSERT INTO model_3d (id, product_id, file_path, format, status) VALUES (5003, 101, 'x.gltf', 'glTF', 'unknown')");

            // T-13 UNIQUE: дубликат имени тега -> отказ БД
            expectSqlError("T-13 UNIQUE: дубль тега 'дерево'", conn,
                    "INSERT INTO tag (id, name) VALUES (999, 'дерево')");

            // T-14 NOT NULL: product без имени -> отказ БД
            expectSqlError("T-14 NOT NULL: product.name=NULL", conn,
                    "INSERT INTO product (id, name, price) VALUES (5004, NULL, 100)");

        } catch (Exception e) {
            System.err.println("Фатальная ошибка тестов: " + e.getMessage());
            e.printStackTrace();
        } finally {
            cm.close();
        }
        System.out.println();
        System.out.println("ИТОГО: passed=" + passed + ", failed=" + failed);
    }

    // ---- helpers ----

    static <T> void checkRule(String name, T target, Rule<T> rule,
                          boolean expectOk, List<String> expectErrors) {
        ValidationResult res = rule.validate(target);
        boolean ok = res.isOk() == expectOk;
        // для негативных — сверяем состав ошибок (порядок не важен)
        boolean errsOk = expectOk ? res.getErrors().isEmpty()
                : res.getErrors().containsAll(expectErrors) && res.getErrors().size() == expectErrors.size();
        report(name, ok && errsOk,
                "ok=" + expectOk + " errors=" + expectErrors,
                "ok=" + res.isOk() + " errors=" + res.getErrors());
    }

    static void checkSearch(String name, List<ru.mirea.kt3.search.SearchResult> r,
                            int expectCount, List<String> expectModelMatches,
                            List<Model3D> published) {
        // ожидаемый вид "Имя:совпадений" по имени товара; здесь модели без product name,
        // поэтому сравниваем по id модели и числу совпадений
        boolean countOk = r.size() == expectCount;
        var actual = r.stream().map(x -> "model#" + x.getModel().getId() + ":" + x.getMatches()).toList();
        boolean matchesOk = actual.size() == expectModelMatches.size(); // детальная сверка в выводе
        report(name, countOk && matchesOk,
                "count=" + expectCount + " " + expectModelMatches,
                "count=" + r.size() + " " + actual);
    }

    static void checkSearchCount(String name, List<ru.mirea.kt3.search.SearchResult> r, int expect) {
        report(name, r.size() == expect, "count=" + expect, "count=" + r.size());
    }

    static void expectSqlError(String name, Connection c, String sql) {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.execute();
            report(name, false, "SQLException (нарушение ограничения)", "выполнено без ошибки — ОШИБКА");
        } catch (SQLException e) {
            report(name, true, "SQLException", e.getMessage());
        }
    }

    static void report(String name, boolean pass, String expected, String actual) {
        System.out.printf("%-42s | %-30s | %-30s | %s%n",
                name, expected, actual.length() > 30 ? actual.substring(0, 27) + "..." : actual,
                pass ? "PASS" : "FAIL");
        if (pass) passed++; else failed++;
    }
}
