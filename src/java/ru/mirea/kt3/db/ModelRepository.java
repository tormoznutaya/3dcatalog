package ru.mirea.kt3.db;

import ru.mirea.kt3.domain.Model3D;
import ru.mirea.kt3.domain.Tag;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Доступ к таблицам model_3d и model_3d_tag.
 * saveModelWithTags(...) выполняет вставку модели и её тегов в одной
 * транзакции: либо все записи внесены, либо ни одной (атомарность
 * операции — требование памятки КТ4 для операций, меняющих несколько
 * связанных записей).
 */
public final class ModelRepository {

    private final Connection connection;

    public ModelRepository(Connection connection) {
        this.connection = connection;
    }

    public List<Model3D> findAll(Map<Integer, Tag> tagsById) throws SQLException {
        Map<Integer, Model3D> byId = new LinkedHashMap<>();
        String sql = "SELECT id, product_id, file_path, format, status, size_bytes "
                   + "FROM model_3d ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Model3D m = map(rs);
                byId.put(m.getId(), m);
            }
        }
        // один запрос на все связи M:N — нет проблемы N+1
        String tagSql = "SELECT model_id, tag_id FROM model_3d_tag ORDER BY model_id, tag_id";
        try (PreparedStatement ps = connection.prepareStatement(tagSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Model3D m = byId.get(rs.getInt("model_id"));
                Tag t = tagsById.get(rs.getInt("tag_id"));
                if (m != null && t != null) {
                    m.addTag(t);
                }
            }
        }
        return new ArrayList<>(byId.values());
    }

    public Optional<Model3D> findById(int id, Map<Integer, Tag> tagsById) throws SQLException {
        String sql = "SELECT id, product_id, file_path, format, status, size_bytes "
                   + "FROM model_3d WHERE id = ?";
        Model3D model = null;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    model = map(rs);
                }
            }
        }
        if (model == null) {
            return Optional.empty();
        }
        String tagSql = "SELECT tag_id FROM model_3d_tag WHERE model_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(tagSql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Tag t = tagsById.get(rs.getInt("tag_id"));
                    if (t != null) {
                        model.addTag(t);
                    }
                }
            }
        }
        return Optional.of(model);
    }

    /** Следующий свободный id модели (max(id) + 1). */
    public int nextId() throws SQLException {
        String sql = "SELECT COALESCE(MAX(id), 0) + 1 FROM model_3d";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** Вставка модели (без тегов). Параметризованный запрос. */
    public void insert(Model3D model) throws SQLException {
        String sql = "INSERT INTO model_3d (id, product_id, file_path, format, status, size_bytes) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, model.getId());
            ps.setInt(2, model.getProductId());
            ps.setString(3, model.getFilePath());
            ps.setString(4, model.getFormat());
            ps.setString(5, model.getStatus());
            Long size = model.getSizeBytes();
            if (size == null) {
                ps.setNull(6, java.sql.Types.BIGINT);
            } else {
                ps.setLong(6, size);
            }
            ps.executeUpdate();
        }
    }

    /** Вставка связи модель-тег. Параметризованный запрос. */
    public void insertTagLink(int modelId, int tagId) throws SQLException {
        String sql = "INSERT INTO model_3d_tag (model_id, tag_id) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, modelId);
            ps.setInt(2, tagId);
            ps.executeUpdate();
        }
    }

    /** Обновление статуса модели (например, публикация). Параметризованный запрос. */
    public void updateStatus(int modelId, String status) throws SQLException {
        String sql = "UPDATE model_3d SET status = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, modelId);
            ps.executeUpdate();
        }
    }

    /** Удаление модели по id. Связи model_3d_tag удаляются каскадно (ON DELETE CASCADE
     *  в схеме), поэтому висячих записей не остаётся. Используется для восстановления
     *  исходного состояния перед демонстрационной операцией создания модели. */
    public void deleteById(int modelId) throws SQLException {
        String sql = "DELETE FROM model_3d WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, modelId);
            ps.executeUpdate();
        }
    }

    /**
     * Транзакционная вставка модели вместе с её тегами.
     * Если на любом шаге возникает ошибка — откат, в БД не остаётся
     * ни модели, ни висячих связей.
     */
    public void saveModelWithTags(Model3D model) throws SQLException {
        boolean wasAuto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            insert(model);
            for (Tag t : model.getTags()) {
                insertTagLink(model.getId(), t.getId());
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(wasAuto);
        }
    }

    private Model3D map(ResultSet rs) throws SQLException {
        long size = rs.getLong("size_bytes");
        Long sizeBytes = rs.wasNull() ? null : size;
        return new Model3D(
                rs.getInt("id"),
                rs.getInt("product_id"),
                rs.getString("file_path"),
                rs.getString("format"),
                rs.getString("status"),
                sizeBytes);
    }
}
