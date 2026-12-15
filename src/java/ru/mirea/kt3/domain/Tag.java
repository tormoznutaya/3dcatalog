package ru.mirea.kt3.domain;

import java.util.Objects;

/**
 * Тег (ключевое слово) модели. Value-object по полю id.
 * Конструктор проверяет аргументы (замечание #5 ревью КТ3).
 */
public class Tag {
    private final int id;
    private final String name;

    public Tag(int id, String name) {
        if (id <= 0) {
            throw new IllegalArgumentException("id тега должен быть положительным: " + id);
        }
        this.id = id;
        this.name = Objects.requireNonNull(name, "name не может быть null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name тега не может быть пустым");
        }
    }

    public int getId() { return id; }
    public String getName() { return name; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Tag t)) return false;
        return id == t.id;
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return name; }
}
