package ru.mirea.kt3.db;

import ru.mirea.kt3.domain.Request;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Доступ к таблице request. Параметризованные запросы.
 * model_id и request_date читаются как nullable (поддержка неполных заявок).
 */
public final class RequestRepository {

    private final Connection connection;

    public RequestRepository(Connection connection) {
        this.connection = connection;
    }

    public List<Request> findAll() throws SQLException {
        List<Request> out = new ArrayList<>();
        String sql = "SELECT id, user_id, model_id, request_date, status FROM request ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(map(rs));
            }
        }
        return out;
    }

    public Optional<Request> findById(int id) throws SQLException {
        String sql = "SELECT id, user_id, model_id, request_date, status FROM request WHERE id = ?";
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

    private Request map(ResultSet rs) throws SQLException {
        int userId = rs.getInt("user_id");
        int modelId = rs.getInt("model_id");
        Integer modelIdVal = rs.wasNull() ? null : modelId;
        // wasNull относится к последнему прочитанному примитиву (model_id);
        // поэтому user_id проверяем отдельно через getInt (он NOT NULL по схеме)
        Date d = rs.getDate("request_date");
        return new Request(
                rs.getInt("id"),
                userId,
                modelIdVal,
                d == null ? null : d.toLocalDate(),
                rs.getString("status"));
    }
}
