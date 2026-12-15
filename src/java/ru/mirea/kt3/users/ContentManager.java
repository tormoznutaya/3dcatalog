package ru.mirea.kt3.users;

import ru.mirea.kt3.domain.Model3D;
import ru.mirea.kt3.domain.User;
import ru.mirea.kt3.validation.Rule;
import ru.mirea.kt3.validation.ValidationResult;

/**
 * Контент-менеджер: проверяет модель по правилу и публикует её.
 * Бизнес-логика здесь отделена от хранения: метод меняет статус
 * in-memory, а персистентность выполняет ModelRepository.updateStatus(...),
 * вызываемый в Main. Это разделение обязанностей (требование памятки КТ4).
 */
public class ContentManager extends User {
    public ContentManager(int id, String fullName) {
        super(id, fullName, "контент-менеджер");
    }

    @Override
    public String describeRole() {
        return "Контент-менеджер: проверяет модель, загружает её в каталог и публикует.";
    }

    /** Возвращает true, если модель прошла проверку и переведена в статус "опубликована". */
    public boolean validateAndPublish(Model3D model, Rule<Model3D> rule) {
        ValidationResult result = rule.validate(model);
        if (!result.isOk()) {
            return false;
        }
        model.setStatus("опубликована");
        return true;
    }
}
