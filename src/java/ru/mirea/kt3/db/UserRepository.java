package ru.mirea.kt3.db;

import ru.mirea.kt3.domain.User;
import ru.mirea.kt3.users.ContentManager;
import ru.mirea.kt3.users.Designer3D;
import ru.mirea.kt3.users.Merchandiser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Доступ к таблице app_user. Роль (дискриминатор) отображается в нужный
 * подкласс User (Merchandiser / Designer3D / ContentManager).
 */
public final class UserRepository {

    private final Connection connection;

    public UserRepository(Connection connection) {
        this.connection = connection;
    }

    public List<User> findAll() throws SQLException {
        List<User> out = new ArrayList<>();
        String sql = "SELECT id, full_name, role FROM app_user ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(map(rs.getInt("id"), rs.getString("full_name"), rs.getString("role")));
            }
        }
        return out;
    }

    public User findById(int id) throws SQLException {
        String sql = "SELECT id, full_name, role FROM app_user WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs.getInt("id"), rs.getString("full_name"), rs.getString("role"));
                }
            }
        }
        return null;
    }

    /** Дискриминатор role -> конкретный подкласс User. */
    private User map(int id, String fullName, String role) {
        return switch (role) {
            case "товаровед"            -> new Merchandiser(id, fullName);
            case "3D-дизайнер"           -> new Designer3D(id, fullName);
            case "контент-менеджер"      -> new ContentManager(id, fullName);
            default -> throw new IllegalStateException("Неизвестная роль пользователя: " + role);
        };
    }
}
