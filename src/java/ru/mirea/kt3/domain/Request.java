package ru.mirea.kt3.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Заявка товароведа на 3D-модель.
 * userId — обязательно (у заявки всегда есть инициатор), в БД NOT NULL.
 * modelId и date — Integer/LocalDate (nullable): могут быть назначены
 * позже, что отражает реальный жизненный цикл заявки (NEW -> IN_PROGRESS
 * -> CLOSED). Именно nullable этих полей позволяет хранить в БД неполную
 * заявку и тестировать Алгоритм 1 (CompletenessRule).
 * Конструктор проверяет обязательные аргументы (замечание #5 ревью КТ3).
 */
public class Request {
    private final int id;
    private Integer userId;
    private Integer modelId;
    private LocalDate date;
    private String status;

    public Request(int id, Integer userId, Integer modelId, LocalDate date) {
        this(id, userId, modelId, date, "NEW");
    }

    public Request(int id, Integer userId, Integer modelId, LocalDate date, String status) {
        if (id <= 0) {
            throw new IllegalArgumentException("id заявки должен быть положительным: " + id);
        }
        this.id = id;
        this.userId = Objects.requireNonNull(userId, "userId не может быть null");
        this.modelId = modelId;     // nullable — назначается позже
        this.date = date;           // nullable — назначается позже
        setStatus(status);
    }

    public int getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getModelId() { return modelId; }
    public LocalDate getDate() { return date; }
    public String getStatus() { return status; }

    public void setUserId(Integer userId) {
        this.userId = Objects.requireNonNull(userId, "userId не может быть null");
    }

    public void setModelId(Integer modelId) { this.modelId = modelId; }
    public void setDate(LocalDate date) { this.date = date; }

    public void setStatus(String status) {
        Objects.requireNonNull(status, "status не может быть null");
        if (status.isBlank()) {
            throw new IllegalArgumentException("status не может быть пустым");
        }
        this.status = status;
    }
}
