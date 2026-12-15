-- =====================================================================
-- Контрольные запросы к БД 3D-каталога (КТ4)
-- Назначение: проверка состояния и результатов операций без Java.
-- Каждый запрос снабжён комментарием, какую операцию/инвариант он
-- проверяет. Запросы соответствуют операциям BPMN и обоим алгоритмам КТ2.
-- Выполняется после schema.sql + seed.sql.
-- =====================================================================

-- Q1. Сводка по статусам моделей (контроль жизненного цикла BPMN).
SELECT status, COUNT(*) AS cnt
FROM model_3d
GROUP BY status
ORDER BY status;

-- Q2. Сводка по статусам заявок.
SELECT status, COUNT(*) AS cnt
FROM request
GROUP BY status
ORDER BY status;

-- Q3. Алгоритм 1 в SQL: неполные заявки (нет model_id или request_date).
--    Это SQL-эквивалент CompletenessRule.validate().
SELECT id, user_id, model_id, request_date, status
FROM request
WHERE model_id IS NULL OR request_date IS NULL
ORDER BY id;

-- Q4. Алгоритм 2 в SQL: поиск опубликованных моделей по набору тегов.
--    Запрос ["дерево", "офис"]: ожидается Стол (2 совпадения) и Стул (1).
SELECT m.id,
       p.name         AS product_name,
       COUNT(mtt.tag_id) AS matches
FROM model_3d m
JOIN product p          ON p.id = m.product_id
JOIN model_3d_tag mtt   ON mtt.model_id = m.id
JOIN tag t              ON t.id = mtt.tag_id
WHERE m.status = 'опубликована'
  AND t.name IN ('дерево', 'офис')
GROUP BY m.id, p.name
ORDER BY matches DESC, p.name;

-- Q5. Полный каталог: модель -> товар -> теги (контроль целостности связей).
SELECT m.id    AS model_id,
       p.name  AS product,
       m.format,
       m.status,
       STRING_AGG(t.name, ', ' ORDER BY t.name) AS tags
FROM model_3d m
JOIN product p          ON p.id = m.product_id
LEFT JOIN model_3d_tag mtt ON mtt.model_id = m.id
LEFT JOIN tag t          ON t.id = mtt.tag_id
GROUP BY m.id, p.name, m.format, m.status
ORDER BY m.id;

-- Q6. Проверка уникальности тегов и отсутствия "висячих" связей M:N
--    (каждая запись model_3d_tag ссылается на существующие модель и тег).
SELECT
    (SELECT COUNT(*) FROM tag)                                   AS tags_total,
    (SELECT COUNT(DISTINCT name) FROM tag)                       AS tags_distinct,
    (SELECT COUNT(*) FROM model_3d_tag mtt
       WHERE mtt.model_id NOT IN (SELECT id FROM model_3d)
          OR mtt.tag_id   NOT IN (SELECT id FROM tag))           AS dangling_links;

-- Q7. Целостность заявок: каждая заявка ссылается на существующего
--    пользователя; model_id, если задан, — на существующую модель.
SELECT
    (SELECT COUNT(*) FROM request r
       WHERE r.user_id NOT IN (SELECT id FROM app_user))          AS bad_user_fk,
    (SELECT COUNT(*) FROM request r
       WHERE r.model_id IS NOT NULL
         AND r.model_id NOT IN (SELECT id FROM model_3d))         AS bad_model_fk;

-- Q8. Сводка размеров файлов моделей (для проверки FormatRule по size_bytes).
SELECT id, file_path, format, size_bytes,
       ROUND(size_bytes / 1048576.0, 2) AS size_mb
FROM model_3d
ORDER BY id;
