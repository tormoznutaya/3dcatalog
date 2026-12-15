-- =====================================================================
-- Физическая модель данных 3D-каталога товаров (КТ4)
-- СУБД: H2 (режим совместимости с PostgreSQL) / PostgreSQL 14+
-- Скрипт создаёт все таблицы, ключи и ограничения на пустой базе.
-- Совместим со стандартным SQL и выполняется как в H2 (MODE=PostgreSQL),
-- так и в PostgreSQL через "psql -f schema.sql".
-- Нормализация: 3НФ. Связь M:N (Model3D <-> Tag) разрешена через
-- связующую таблицу model_3d_tag.
-- =====================================================================

DROP TABLE IF EXISTS model_3d_tag;
DROP TABLE IF EXISTS request;
DROP TABLE IF EXISTS model_3d;
DROP TABLE IF EXISTS tag;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS app_user;

-- ---------------------------------------------------------------------
-- Пользователи (единая таблица с дискриминатором role).
-- Наследование Designer3D/ContentManager/Merchandiser -> User в Java
-- отображено в одну таблицу: у ролей нет специфичных атрибутов,
-- поэтому три отдельные таблицы + JOIN были бы избыточны (обоснование
-- отличия от логической модели — в отчёте, раздел 7.1).
-- Имя "user" зарезервировано в PostgreSQL, поэтому таблица названа app_user.
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id         BIGINT       PRIMARY KEY,
    full_name  VARCHAR(120) NOT NULL,
    role       VARCHAR(30)  NOT NULL
        CHECK (role IN ('3D-дизайнер', 'контент-менеджер', 'товаровед'))
);

-- ---------------------------------------------------------------------
-- Товары каталога.
-- ---------------------------------------------------------------------
CREATE TABLE product (
    id           BIGINT        PRIMARY KEY,
    name         VARCHAR(120)  NOT NULL,
    description  VARCHAR(500),
    price        NUMERIC(10,2) NOT NULL CHECK (price >= 0)
);

-- ---------------------------------------------------------------------
-- Теги (ключевые слова моделей). name уникален — справочник.
-- ---------------------------------------------------------------------
CREATE TABLE tag (
    id    BIGINT      PRIMARY KEY,
    name  VARCHAR(50) NOT NULL UNIQUE
);

-- ---------------------------------------------------------------------
-- 3D-модели. Каждая относится к одному товару (product_id, NOT NULL,
-- каскадное удаление: без товара модель не имеет смысла).
-- format и status ограничены CHECK по бизнес-правилам BPMN:
--   формат файла: glTF или GLB;
--   жизненный цикл модели: черновик -> на_проверке -> опубликована/отклонена.
-- size_bytes добавлен относительно логической модели КТ2 — нужен для
-- проверки размера файла в FormatRule (замечание #6 ревью КТ3).
-- created_at — служебный аудит (также добавлен в КТ4).
-- ---------------------------------------------------------------------
CREATE TABLE model_3d (
    id           BIGINT       PRIMARY KEY,
    product_id   BIGINT       NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    file_path    VARCHAR(255) NOT NULL,
    format       VARCHAR(10)  NOT NULL CHECK (format IN ('glTF', 'GLB')),
    status       VARCHAR(20)  NOT NULL
        CHECK (status IN ('черновик', 'на_проверке', 'опубликована', 'отклонена')),
    size_bytes   BIGINT       CHECK (size_bytes IS NULL OR size_bytes >= 0),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_model_3d_product ON model_3d(product_id);

-- ---------------------------------------------------------------------
-- Связующая таблица M:N между моделью и тегом.
-- Составной первичный ключ (model_id, tag_id); обе колонки — внешние
-- ключи с каскадным удалением (при удалении модели или тега связи
-- исчезают автоматически, не оставляя «висячих» записей).
-- Индекс по tag_id ускоряет обратный поиск (какие модели имеют тег X)
-- — основная операция Алгоритма 2 (поиск по тегам).
-- ---------------------------------------------------------------------
CREATE TABLE model_3d_tag (
    model_id  BIGINT NOT NULL REFERENCES model_3d(id) ON DELETE CASCADE,
    tag_id    BIGINT NOT NULL REFERENCES tag(id)      ON DELETE CASCADE,
    PRIMARY KEY (model_id, tag_id)
);
CREATE INDEX idx_model_3d_tag_tag ON model_3d_tag(tag_id);

-- ---------------------------------------------------------------------
-- Заявки товароведов на 3D-модель.
-- user_id NOT NULL: у заявки всегда есть инициатор (товаровед).
-- model_id и request_date — NULL: могут быть назначены позже, поэтому
-- заявка в состоянии NEW может храниться неполной; комплектность
-- проверяет на уровне приложения Алгоритм 1 (CompletenessRule).
-- Это позволяет сохранить тестовую неполную заявку в seed.sql.
-- status: NEW -> IN_PROGRESS -> CLOSED / REJECTED.
-- ---------------------------------------------------------------------
CREATE TABLE request (
    id            BIGINT      PRIMARY KEY,
    user_id       BIGINT      NOT NULL REFERENCES app_user(id),
    model_id      BIGINT      REFERENCES model_3d(id),
    request_date  DATE,
    status        VARCHAR(20) NOT NULL DEFAULT 'NEW'
        CHECK (status IN ('NEW', 'IN_PROGRESS', 'CLOSED', 'REJECTED')),
    created_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_request_user  ON request(user_id);
CREATE INDEX idx_request_model ON request(model_id);
