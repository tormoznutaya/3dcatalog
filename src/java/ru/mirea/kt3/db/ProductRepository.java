package ru.mirea.kt3.db;

import ru.mirea.kt3.domain.Product;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Доступ к таблице product. Используются параметризованные запросы.
 */
public final class ProductRepository {

    private final Connection connection;

    public ProductRepository(Connection connection) {
        this.connection = connection;
    }

    public Map<Integer, Product> findAll() throws SQLException {
        Map<Integer, Product> out = new LinkedHashMap<>();
        String sql = "SELECT id, name, description, price FROM product ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Product p = map(rs);
                out.put(p.getId(), p);
            }
        }
        return out;
    }

    public Optional<Product> findById(int id) throws SQLException {
        String sql = "SELECT id, name, description, price FROM product WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(map(rs));
                }
            }
        }
        return Optional.empty();
    }

    private Product map(ResultSet rs) throws SQLException {
        BigDecimal price = rs.getBigDecimal("price");
        String desc = rs.getString("description");
        return new Product(rs.getInt("id"), rs.getString("name"), desc, price);
    }
}
