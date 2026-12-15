package ru.mirea.kt3.validation;

import ru.mirea.kt3.domain.Request;

import java.util.ArrayList;
import java.util.List;

/**
 * Алгоритм 1 (из КТ2): проверка комплектности заявки.
 * Обязательные поля: id_товароведа, id_модели, дата.
 * REQUIRED_FIELDS — единый источник имён для сообщений об ошибках
 * (замечание #2 ревью КТ3, исправлено ранее и сохранено).
 * Сложность: O(k), где k — число обязательных полей (константа 3).
 */
public class CompletenessRule implements Rule<Request> {
    private static final List<String> REQUIRED_FIELDS = List.of("id_товароведа", "id_модели", "дата");

    public static List<String> getRequiredFields() {
        return REQUIRED_FIELDS;
    }

    @Override
    public ValidationResult validate(Request req) {
        List<String> missing = new ArrayList<>();
        if (req.getUserId() == null) missing.add(REQUIRED_FIELDS.get(0));
        if (req.getModelId() == null) missing.add(REQUIRED_FIELDS.get(1));
        if (req.getDate() == null) missing.add(REQUIRED_FIELDS.get(2));
        if (missing.isEmpty()) {
            return ValidationResult.ok();
        }
        return ValidationResult.fail(missing);
    }
}
