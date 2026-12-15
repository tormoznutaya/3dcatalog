package ru.mirea.kt3.validation;

import ru.mirea.kt3.domain.Model3D;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Правило проверки формата и размера 3D-модели перед публикацией.
 * В КТ4 добавлена проверка размера файла (замечание #6 ревью КТ3):
 * теперь у Model3D есть поле sizeBytes, и размер сверяется с лимитом
 * MAX_MODEL_SIZE_MB. Если sizeBytes == null (размер неизвестен), проверка
 * размера пропускается — модель могла быть загружена до введения учёта размера.
 * Сложность: O(1) — проверки константные.
 */
public class FormatRule implements Rule<Model3D> {
    public static final Set<String> ALLOWED_FORMATS = Set.of("glTF", "GLB");
    public static final long MAX_MODEL_SIZE_MB = 50;
    public static final long MAX_MODEL_SIZE_BYTES = MAX_MODEL_SIZE_MB * 1024L * 1024L;

    @Override
    public ValidationResult validate(Model3D model) {
        List<String> errors = new ArrayList<>();
        if (!ALLOWED_FORMATS.contains(model.getFormat())) {
            errors.add("недопустимый формат: " + model.getFormat());
        }
        if (model.getFilePath() == null || model.getFilePath().isBlank()) {
            errors.add("не указан путь к файлу");
        }
        Long size = model.getSizeBytes();
        if (size != null && size > MAX_MODEL_SIZE_BYTES) {
            errors.add("превышен размер файла: " + size + " байт (лимит " + MAX_MODEL_SIZE_BYTES + ")");
        }
        return errors.isEmpty() ? ValidationResult.ok() : ValidationResult.fail(errors);
    }
}
