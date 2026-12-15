package ru.mirea.kt3.domain;

import java.util.Objects;

/**
 * Пользователь системы (абстрактный). Конкретные роли — Designer3D,
 * ContentManager, Merchandiser — наследуются и реализуют describeRole().
 * В БД роли хранятся в одной таблице app_user с дискриминатором role.
 * Конструктор проверяет аргументы (замечание #5 ревью КТ3).
 */
public abstract class User {
    private final int id;
    private final String fullName;
    private final String role;

    protected User(int id, String fullName, String role) {
        if (id <= 0) {
            throw new IllegalArgumentException("id пользователя должен быть положительным: " + id);
        }
        this.id = id;
        this.fullName = Objects.requireNonNull(fullName, "fullName не может быть null");
        if (fullName.isBlank()) {
            throw new IllegalArgumentException("fullName не может быть пустым");
        }
        this.role = Objects.requireNonNull(role, "role не может быть null");
    }

    public int getId() { return id; }
    public String getFullName() { return fullName; }
    public String getRole() { return role; }

    public abstract String describeRole();
}
