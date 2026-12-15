package ru.mirea.kt3.search;

import ru.mirea.kt3.domain.Model3D;
import ru.mirea.kt3.domain.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Алгоритм 2 (из КТ2): поиск моделей по тегам.
 * Для каждой модели считается число совпадений её тегов с запросом;
 * в результат попадают модели с matchCount > 0, отсортированные по
 * убыванию числа совпадений.
 *
 * Оценка сложности: O(N·(T + Q)), где
 *   N — число моделей, T — среднее число тегов модели, Q — число тегов запроса.
 * Теги запроса переносятся в HashSet за O(Q), проверка принадлежности — O(1),
 * поэтому внутренний цикл по тегам модели даёт O(T) на модель.
 * Для каталога из десятков–сотен моделей этого достаточно; при росте N поиск
 * переносится в SQL (см. queries.sql, Q4 — индекс idx_model_3d_tag_tag).
 */
public class TagSearchStrategy implements SearchStrategy {
    @Override
    public List<SearchResult> search(List<Model3D> models, List<String> queryTags) {
        Set<String> query = new HashSet<>(queryTags);
        List<SearchResult> results = new ArrayList<>();
        for (Model3D model : models) {
            Set<String> modelTagNames = new HashSet<>();
            for (Tag t : model.getTags()) {
                modelTagNames.add(t.getName());
            }
            int matchCount = 0;
            for (String tag : query) {
                if (modelTagNames.contains(tag)) {
                    matchCount++;
                }
            }
            if (matchCount > 0) {
                results.add(new SearchResult(model, matchCount));
            }
        }
        results.sort(Comparator.comparingInt(SearchResult::getMatches).reversed());
        return results;
    }
}
