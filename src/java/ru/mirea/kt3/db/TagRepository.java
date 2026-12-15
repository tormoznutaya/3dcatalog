package ru.mirea.kt3.db;

import ru.mirea.kt3.domain.Tag;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Доступ к таблице tag (справочник тегов).
 */
public final class TagRepository {

    private final Connection connection;

    public TagRepository(Connection connection) {
        this.connection = connection;
    }

    public Map<Integer, Tag> findAll() throws SQLException {
        Map<Integer, Tag> out = new LinkedHashMap<>();
        String sql = "SELECT id, name FROM tag ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Tag t = new Tag(rs.getInt("id"), rs.getString("name"));
                out.put(t.getId(), t);
            }
        }
        return out;
    }
}
