package com.warehouse.model;

/**
 * Сущность "Складская Ячейка"
 * ВАЖНО ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ:
 * - Несколько пользователей могут одновременно просматривать ячейки
 * - При изменении ячейки (переименовании) возможны конфликты
 * - H2 автоматически управляет блокировками на уровне строк
 */
public class StorageCell {
    private Long id;
    private String name;
    private String description;

    // Конструкторы
    public StorageCell() {
    }

    public StorageCell(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public StorageCell(Long id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    // Геттеры и сеттеры
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Название ячейки должно быть уникальным в системе
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ: при создании ячейки с существующим названием
     * будет выброшено исключение от БД (нарушение уникальности)
     */
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    @Override
    public String toString() {
        return name + (description != null && !description.isEmpty() ? " (" + description + ")" : "");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        StorageCell that = (StorageCell) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }
}