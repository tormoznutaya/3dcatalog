package ru.mirea.kt3.domain;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 3D-модель товара. Теги хранятся во множестве (связь M:N с Tag,
 * в БД разрешена через таблицу model_3d_tag).
 * Поле sizeBytes добавлено в КТ4 (замечание #6 ревью КТ3) — нужно для
 * проверки размера файла в FormatRule. getTags() отдаёт неизменяемую
 * обёртку (замечание #1 ревью КТ3, исправлено ранее и сохранено).
 * Конструктор проверяет аргументы (замечание #5 ревью КТ3).
 */
public class Model3D {
    private final int id;
    private int productId;
    private String filePath;
    private String format;
    private String status;
    private Long sizeBytes;
    private final Set<Tag> tags = new HashSet<>();

    public Model3D(int id, int productId, String filePath, String format, String status) {
        this(id, productId, filePath, format, status, null);
    }

    public Model3D(int id, int productId, String filePath, String format, String status, Long sizeBytes) {
        if (id <= 0) {
            throw new IllegalArgumentException("id модели должен быть положительным: " + id);
        }
        if (productId <= 0) {
            throw new IllegalArgumentException("productId должен быть положительным: " + productId);
        }
        this.id = id;
        this.productId = productId;
        setFilePath(filePath);
        setFormat(format);
        setStatus(status);
        setSizeBytes(sizeBytes);
    }

    public int getId() { return id; }
    public int getProductId() { return productId; }
    public String getFilePath() { return filePath; }
    public String getFormat() { return format; }
    public String getStatus() { return status; }
    public Long getSizeBytes() { return sizeBytes; }
    public Set<Tag> getTags() { return Collections.unmodifiableSet(tags); }

    public void addTag(Tag tag) {
        tags.add(Objects.requireNonNull(tag, "tag не может быть null"));
    }

    public void setProductId(int productId) {
        if (productId <= 0) {
            throw new IllegalArgumentException("productId должен быть положительным: " + productId);
        }
        this.productId = productId;
    }

    public void setFilePath(String filePath) {
        Objects.requireNonNull(filePath, "filePath не может быть null");
        if (filePath.isBlank()) {
            throw new IllegalArgumentException("filePath не может быть пустым");
        }
        this.filePath = filePath;
    }

    public void setFormat(String format) {
        Objects.requireNonNull(format, "format не может быть null");
        if (format.isBlank()) {
            throw new IllegalArgumentException("format не может быть пустым");
        }
        this.format = format;
    }

    public void setStatus(String status) {
        Objects.requireNonNull(status, "status не может быть null");
        if (status.isBlank()) {
            throw new IllegalArgumentException("status не может быть пустым");
        }
        this.status = status;
    }

    public void setSizeBytes(Long sizeBytes) {
        if (sizeBytes != null && sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes не может быть отрицательным: " + sizeBytes);
        }
        this.sizeBytes = sizeBytes;
    }
}
