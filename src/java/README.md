# 3D-каталог товаров — Java + СУБД (КТ4)

## Версии

| Компонент | Версия |
|-----------|--------|
| JDK | OpenJDK 21 (LTS), Temurin 21.0.13.1+2 (подойдёт любая совместимая JDK 17/21) |
| СУБД | H2 2.3.232 (встроенная, режим совместимости с PostgreSQL); SQL-скрипты переносимы на PostgreSQL 14+ |
| Сборка | `javac` без Maven/Gradle |
| Зависимости | единственная внешняя — JDBC-драйвер: `h2.jar` (для PostgreSQL — `postgresql-42.7.4.jar`) |

## Структура исходников

```
src/java/
├── README.md                       этот файл
├── db.properties.example           шаблон конфигурации подключения (секретов нет)
├── .gitignore                      db.properties, out/, data/, *.db не коммитятся
└── ru/mirea/kt3/                   пакет ru.mirea.kt3
    ├── Main.java                   точка входа, демо (оба алгоритма + публикация модели)
    ├── catalog/Catalog.java        in-memory снапшот каталога, бизнес-операции
    ├── domain/                     Product, Tag, Model3D, Request, User (с валидацией)
    ├── users/                      ContentManager, Designer3D, Merchandiser (роли)
    ├── validation/                 Rule, ValidationResult, CompletenessRule (Алг.1), FormatRule
    ├── search/                     SearchStrategy, SearchResult, TagSearchStrategy (Алг.2)
    ├── db/                         JDBC: DatabaseConfig, ConnectionManager, SchemaInitializer,
    │                               ProductRepository, TagRepository, ModelRepository,
    │                               RequestRepository, UserRepository
    └── tests/DemoTests.java        автоматизированные проверки (15 сценариев)
```

Слои разделены по требованию памятки: пользовательский ввод/вывод — `Main`,
бизнес-логика — `catalog`/`users`/`validation`/`search`, работа с данными — `db`.

## Подготовка окружения

1. Установить JDK 21 и убедиться, что `javac` и `java` доступны:
   ```bash
   javac -version    # javac 21...
   java -version     # openjdk version "21..."
   ```
2. Скачать JDBC-драйвер H2 (один JAR, ~2.6 МБ) и положить в `lib/h2.jar`
   относительно корня репозитория:
   - H2: https://repo1.maven.org/maven2/com/h2database/h2/2.3.232/h2-2.3.232.jar
   - (для PostgreSQL вместо H2: https://jdbc.postgresql.org/download/postgresql-42.7.4.jar)
3. Конфигурация подключения. По умолчанию используется встроенная H2
   (файл БД в `./data/`, отдельный сервер не нужен) — никакой правки не
   требуется. При желании скопируйте шаблон и измените значения:
   ```bash
   cp src/java/db.properties.example db.properties
   ```
   Файл `db.properties` уже в `.gitignore` — реальные пароли не попадут в репозиторий.
   Значения можно также задать переменными окружения `JDBC_URL`, `JDBC_USER`,
   `JDBC_PASSWORD`, `JDBC_DRIVER`.

## Развёртывание БД с нуля

SQL-скрипты лежат в `db/` корня репозитория и самостоятельны — БД
разворачивается с нуля по ним:

```bash
# Вариант A (рекомендуется): программа сама создаёт схему при первом запуске.
java -cp "out:lib/h2.jar" ru.mirea.kt3.Main          # при пустой БД выполнит db/schema.sql + db/seed.sql

# Вариант B: явный сброс к демо-данным в любой момент.
java -cp "out:lib/h2.jar" ru.mirea.kt3.Main --reset  # DROP + schema.sql + seed.sql

# Вариант C: выполнить SQL вручную (для PostgreSQL — psql -f db/schema.sql).
java -cp "lib/h2.jar" org.h2.tools.RunScript \
  -url "jdbc:h2:file:./data/kt4db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE" \
  -user sa -password "" -script db/schema.sql
java -cp "lib/h2.jar" org.h2.tools.RunScript -url "..." -user sa -password "" -script db/seed.sql
```

## Сборка и запуск

Из корня репозитория:

```bash
# Сборка (классы попадают в out/)
javac -encoding UTF-8 -cp "lib/h2.jar" -d out $(find src/java -name '*.java')

# Запуск демо
java -cp "out:lib/h2.jar" ru.mirea.kt3.Main
```

В Windows путь к классам разделяется `;` вместо `:`:
```powershell
javac -encoding UTF-8 -cp "lib\h2.jar" -d out (Get-ChildItem -Recurse -Filter *.java src\java | ForEach-Object { $_.FullName })
java -cp "out;lib\h2.jar" ru.mirea.kt3.Main
```

### Ожидаемый вывод

```
Загружено из БД: товаров=3, моделей=3, тегов=6, заявок=3

Алгоритм 1. Заявка валидна: False
Не хватает полей: ['id_модели', 'дата']

Алгоритм 2. Найдено моделей: 2
- Стол (совпадений: 2)
- Стул (совпадений: 1)

Операция «Создать и опубликовать модель»:
  создана модель id=9001, статус=черновик (до сохранения в БД)
  сохранено в БД (транзакция: модель + тег)
  модель опубликована (FormatRule пройден, статус сохранён)
  перечитано из БД: id=9001, статус=опубликована, тегов=1
(статус 'опубликована' сохранился после перезаписи в БД)
```

Вывод Алгоритмов 1 и 2 посимвольно совпадает с КТ3 (и процедурной версией КТ2),
но данные теперь читаются из СУБД, а не из захардкоженных списков.

## Повторение тестов и проверка в БД

```bash
# Автоматизированные проверки (15 сценариев: оба алгоритма + ограничения БД)
java -cp "out:lib/h2.jar" ru.mirea.kt3.tests.DemoTests
# Ожидается: ИТОГО: passed=15, failed=0

# Контрольные запросы (см. db/queries.sql)
java -cp "lib/h2.jar" org.h2.tools.Shell \
  -url "jdbc:h2:file:./data/kt4db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE" \
  -user sa -password "" -sql "SELECT status, COUNT(*) FROM model_3d GROUP BY status"
```

Протокол тестирования (исходное состояние, действия, ожидаемые и фактические
результаты) — в `tests/test_cases.md`.

## Параметризованные запросы и транзакции

- Все обращения к БД в пакете `db` используют `PreparedStatement` (защита от
  SQL-инъекций, параметры подставляются через `?`).
- Вставка модели вместе с тегами (`ModelRepository.saveModelWithTags`) выполняется
  одной транзакцией (`setAutoCommit(false)` … `commit()`/`rollback()`): либо
  модель и все связи внесены, либо ни одной.
- Реальные пароли не хранятся в коде и репозитории — только в локальном
  `db.properties` (в `.gitignore`) или переменных окружения.

## Отличия от КТ3

- Пакет переименован `java.ru.mirea.kt3` → `ru.mirea.kt3` (прежнее имя —
  запрещённое `java.*`, JVM не грузила классы).
- Данные загружаются из СУБД через репозитории, а не из `Main.loadTestData()`.
- Добавлены валидация аргументов в конструкторах доменных классов (замечание #5
  ревью КТ3) и поле `size_bytes` + проверка размера в `FormatRule` (замечание #6).
- Добавлен пакет `db` (JDBC) и `tests` (автоматизированные проверки).
