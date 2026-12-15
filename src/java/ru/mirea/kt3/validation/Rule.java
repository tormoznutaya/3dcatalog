package ru.mirea.kt3.validation;

/**
 * Стратегия проверки доменного объекта (pattern Strategy).
 * Реализации: CompletenessRule (для Request), FormatRule (для Model3D).
 */
public interface Rule<T> {
    ValidationResult validate(T target);
}
