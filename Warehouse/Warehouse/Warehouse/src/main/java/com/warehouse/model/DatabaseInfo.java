package com.warehouse.model;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/**
 * Модель для хранения информации о базе данных
 * ИММУТАБЕЛЬНЫЙ КЛАСС для потокобезопасности
 */
public class DatabaseInfo {
    private final String name;
    private final String description;
    private final String filePath;
    private final boolean isDefault;

    // Приватный конструктор - используем Builder
    private DatabaseInfo(String name, String description, String filePath, boolean isDefault) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Название БД не может быть пустым");
        }
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new IllegalArgumentException("Путь к БД не может быть пустым");
        }

        this.name = name.trim();
        this.description = (description != null) ? description.trim() : "";
        this.filePath = normalizePath(filePath.trim());
        this.isDefault = isDefault;
    }

    /**
     * Нормализует путь к файлу БД
     * Убеждаемся, что путь заканчивается на .mv.db или .h2.db
     */
    private String normalizePath(String path) {
        Path normalized = Paths.get(path).normalize().toAbsolutePath();
        String normalizedPath = normalized.toString();

        // Добавляем расширение если его нет
        if (!normalizedPath.endsWith(".mv.db") && !normalizedPath.endsWith(".h2.db")) {
            normalizedPath += ".mv.db";
        }

        return normalizedPath;
    }

    // ГЕТТЕРЫ (без сеттеров - иммутабельность)
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getFilePath() { return filePath; }
    public boolean isDefault() { return isDefault; }

    /**
     * Создает копию с измененным флагом isDefault
     */
    public DatabaseInfo withDefaultFlag(boolean isDefault) {
        return new DatabaseInfo(this.name, this.description, this.filePath, isDefault);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DatabaseInfo that = (DatabaseInfo) o;
        return filePath.equals(that.filePath); // Уникальность по пути
    }

    @Override
    public int hashCode() {
        return Objects.hash(filePath);
    }

    @Override
    public String toString() {
        return String.format("DatabaseInfo{name='%s', path='%s', default=%s}",
                name, filePath, isDefault);
    }

    // ==================== BUILDER PATTERN ====================

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String name;
        private String description = "";
        private String filePath;
        private boolean isDefault = false;

        private Builder() {}

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder filePath(String filePath) {
            this.filePath = filePath;
            return this;
        }

        public Builder isDefault(boolean isDefault) {
            this.isDefault = isDefault;
            return this;
        }

        public DatabaseInfo build() {
            return new DatabaseInfo(name, description, filePath, isDefault);
        }
    }
}
