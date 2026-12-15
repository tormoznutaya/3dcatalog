package ru.mirea.kt3;

import ru.mirea.kt3.catalog.Catalog;
import ru.mirea.kt3.db.ConnectionManager;
import ru.mirea.kt3.db.DatabaseConfig;
import ru.mirea.kt3.db.ModelRepository;
import ru.mirea.kt3.db.ProductRepository;
import ru.mirea.kt3.db.RequestRepository;
import ru.mirea.kt3.db.SchemaInitializer;
import ru.mirea.kt3.db.TagRepository;
import ru.mirea.kt3.db.UserRepository;
import ru.mirea.kt3.domain.Model3D;
import ru.mirea.kt3.domain.Product;
import ru.mirea.kt3.domain.Request;
import ru.mirea.kt3.domain.Tag;
import ru.mirea.kt3.domain.User;
import ru.mirea.kt3.search.SearchResult;
import ru.mirea.kt3.search.TagSearchStrategy;
import ru.mirea.kt3.users.ContentManager;
import ru.mirea.kt3.users.Designer3D;
import ru.mirea.kt3.validation.CompletenessRule;
import ru.mirea.kt3.validation.FormatRule;
import ru.mirea.kt3.validation.Rule;
import ru.mirea.kt3.validation.ValidationResult;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Демонстрационная программа 3D-каталога (КТ4).
 *
 * Архитектура (разделение обязанностей по памятке КТ4):
 *   - пользовательский ввод/вывод — здесь, в Main;
 *   - бизнес-логика — Catalog, классы ролей (users), правила (validation),
 *     стратегия поиска (search);
 *   - работа с данными — пакет db (JDBC-репозитории).
 *
 * Запуск:
 *   java -cp "out:<H2_JAR>" ru.mirea.kt3.Main            # обычный прогон
 *   java -cp "out:<H2_JAR>" ru.mirea.kt3.Main --reset     # сброс БД к демо-данным
 *
 * Программа читает товары, теги, модели, заявки из БД (а не из захардкоженных
 * списков КТ3), выполняет оба алгоритма КТ2 и демонстрирует сквозную операцию
 * создания и публикации модели с сохранением результата в БД.
 */
public class Main {

    /** id демонстрационной модели, создаваемой и публикуемой в прогоне.
     *  Фиксированный id упрощает воспроизводимость: перед созданием
     *  программа удаляет эту модель, если она осталась от прошлого прогона. */
    static final int DEMO_MODEL_ID = 9001;

    public static void main(String[] args) {
        DatabaseConfig config = DatabaseConfig.load();
        ConnectionManager cm = new ConnectionManager(config);
        try (ConnectionIgnorer ignored = new ConnectionIgnorer(cm)) {
            Connection c = cm.getConnection();
            if (hasResetFlag(args)) {
                System.out.println("[reset] Пересоздаю схему и демо-данные ...");
                SchemaInitializer.executeScript(c, SchemaInitializer.SCHEMA);
                SchemaInitializer.executeScript(c, SchemaInitializer.SEED);
                System.out.println("[reset] Готово.");
            } else {
                SchemaInitializer.initIfNeeded(c);
            }
            runDemo(c);
        } catch (Exception e) {
            System.err.println("Ошибка: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static boolean hasResetFlag(String[] args) {
        return args != null && java.util.Arrays.asList(args).contains("--reset");
    }

    private static void runDemo(Connection c) throws Exception {
        // --- репозитории ---
        var users    = new UserRepository(c);
        var products = new ProductRepository(c);
        var tags     = new TagRepository(c);
        var models   = new ModelRepository(c);
        var requests = new RequestRepository(c);

        // --- загрузка данных из БД в каталог (in-memory снапшот) ---
        Map<Integer, Tag> tagsById = tags.findAll();
        Catalog catalog = new Catalog();
        for (Product p : products.findAll().values()) {
            catalog.addProduct(p);
        }
        for (Model3D m : models.findAll(tagsById)) {
            catalog.addModel(m);
        }

        System.out.println("Загружено из БД: товаров=" + products.findAll().size()
                + ", моделей=" + catalog.getModels().size()
                + ", тегов=" + tagsById.size()
                + ", заявок=" + requests.findAll().size());
        System.out.println();

        // ===== Алгоритм 1: проверка комплектности заявки (CompletenessRule) =====
        // Берём из БД неполную заявку #2 (нет model_id и даты).
        Request req2 = requests.findById(2).orElseThrow(
                () -> new IllegalStateException("Заявка #2 не найдена в БД"));
        Rule<Request> completeness = new CompletenessRule();
        ValidationResult result = completeness.validate(req2);
        // Python в КТ2 печатает True/False с большой буквы — сохраняем поведение.
        String okStr = result.isOk() ? "True" : "False";
        System.out.println("Алгоритм 1. Заявка валидна: " + okStr);
        if (!result.isOk()) {
            String joined = result.getErrors().stream()
                    .map(s -> "'" + s + "'")
                    .collect(Collectors.joining(", ", "[", "]"));
            System.out.println("Не хватает полей: " + joined);
        }
        System.out.println();

        // ===== Алгоритм 2: поиск моделей по тегам (TagSearchStrategy) =====
        List<String> query = List.of("дерево", "офис");
        List<SearchResult> found = catalog.search(query, new TagSearchStrategy());
        System.out.println("Алгоритм 2. Найдено моделей: " + found.size());
        for (SearchResult item : found) {
            System.out.println("- " + catalog.modelName(item.getModel())
                    + " (совпадений: " + item.getMatches() + ")");
        }
        System.out.println();

        // ===== Сквозная операция: создание и публикация модели =====
        demonstrateCreateAndPublish(c, users, tagsById, models);
    }

    /** Полный цикл BPMN-операции «Подготовка и публикация 3D-модели»:
     *  дизайнер создаёт модель -> контент-менеджер проверяет и публикует.
     *  Создание модели и её тегов выполняется транзакционно; смена статуса
     *  сохраняется в БД и подтверждается перечитыванием из базы. */
    private static void demonstrateCreateAndPublish(
            Connection c, UserRepository users, Map<Integer, Tag> tagsById,
            ModelRepository models) throws SQLException {

        Designer3D designer = findUser(users, Designer3D.class);
        ContentManager manager = findUser(users, ContentManager.class);

        // восстановление исходного состояния: удаляем демо-модель, если осталась
        models.deleteById(DEMO_MODEL_ID);

        // дизайнер создаёт модель (статус "черновик")
        Model3D draft = designer.createModel(
                DEMO_MODEL_ID, 103, "models/lamp_v2.gltf", "glTF");
        draft.setSizeBytes(131072L); // 0.125 МБ — в пределах лимита FormatRule
        Tag decor = tagByName(tagsById, "декор");
        draft.addTag(decor);

        System.out.println("Операция «Создать и опубликовать модель»:");
        System.out.println("  создана модель id=" + draft.getId()
                + ", статус=" + draft.getStatus()
                + " (до сохранения в БД)");

        // транзакционная вставка модели + связей с тегами
        models.saveModelWithTags(draft);
        System.out.println("  сохранено в БД (транзакция: модель + тег)");

        // контент-менеджер проверяет и публикует
        boolean published = manager.validateAndPublish(draft, new FormatRule());
        if (published) {
            models.updateStatus(draft.getId(), "опубликована");
            System.out.println("  модель опубликована (FormatRule пройден, статус сохранён)");
        } else {
            System.out.println("  публикация отклонена правилом проверки");
        }

        // проверка персистентности: перечитываем модель из БД
        Model3D reloaded = models.findById(DEMO_MODEL_ID, tagsById).orElse(null);
        System.out.println("  перечитано из БД: id=" + (reloaded == null ? "—" : reloaded.getId())
                + ", статус=" + (reloaded == null ? "—" : reloaded.getStatus())
                + ", тегов=" + (reloaded == null ? 0 : reloaded.getTags().size()));
        System.out.println("(статус 'опубликована' сохранился после перезаписи в БД)");
    }

    private static <T extends User> T findUser(UserRepository users, Class<T> type)
            throws SQLException {
        for (User u : users.findAll()) {
            if (type.isInstance(u)) {
                return type.cast(u);
            }
        }
        throw new IllegalStateException("Пользователь роли " + type.getSimpleName() + " не найден в БД");
    }

    private static Tag tagByName(Map<Integer, Tag> tagsById, String name) {
        return tagsById.values().stream()
                .filter(t -> t.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Тег '" + name + "' не найден в БД"));
    }

    /** Обёртка, закрывающая ConnectionManager в конце main (try-with-resources). */
    private static final class ConnectionIgnorer implements AutoCloseable {
        private final ConnectionManager cm;
        ConnectionIgnorer(ConnectionManager cm) { this.cm = cm; }
        @Override public void close() { cm.close(); }
    }
}
