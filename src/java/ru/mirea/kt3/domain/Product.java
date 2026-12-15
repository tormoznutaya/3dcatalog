package ru.mirea.kt3.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Товар каталога. Immutable-идентификатор, изменяемые атрибуты.
 * Конструктор проверяет аргументы (замечание #5 ревью КТ3 — теперь данные
 * приходят из БД, поэтому валидация входа обязательна).
 */
public class Product {
    private final int id;
    private String name;
    private String description;
    private BigDecimal price;

    public Product(int id, String name, String description, BigDecimal price) {
        if (id <= 0) {
            throw new IllegalArgumentException("id товара должен быть положительным: " + id);
        }
        this.id = id;
        setName(name);
        this.description = description; // описание может быть null (соответствует description VARCHAR NULL в схеме)
        setPrice(price);
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }

    public void setName(String name) {
        Objects.requireNonNull(name, "name не может быть null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name не может быть пустым");
        }
        this.name = name;
    }

    public void setDescription(String description) { this.description = description; }

    public void setPrice(BigDecimal price) {
        Objects.requireNonNull(price, "price не может быть null");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("price не может быть отрицательным: " + price);
        }
        this.price = price;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Product p)) return false;
        return id == p.id;
    }

    @Override
    public int hashCode() { return Objects.hash(id); }
}
