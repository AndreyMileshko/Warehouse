package com.warehouse.repository;

import com.warehouse.repository.impl.JdbcProfileRepository;
import com.warehouse.repository.impl.JdbcStorageCellRepository;

/**
 * Фабрика для создания экземпляров репозиториев.
 * ЦЕЛЬ: Централизованное создание репозиториев для всего приложения
 * ПРЕИМУЩЕСТВА:
 * - Легко заменить реализации (H2 → PostgreSQL в будущем)
 * - Единая точка конфигурации
 * - Упрощает тестирование (можно подменить mock-репозитории)
 */
public class RepositoryFactory {

    private static StorageCellRepository storageCellRepository;
    private static ProfileRepository profileRepository;

    /**
     * Получить репозиторий для работы со складскими ячейками
     * Используем синглтон паттерн - один экземпляр на все приложение
     */
    public static StorageCellRepository getStorageCellRepository() {
        if (storageCellRepository == null) {
            storageCellRepository = new JdbcStorageCellRepository();
        }
        return storageCellRepository;
    }

    /**
     * Получить репозиторий для работы с профилями
     * Используем синглтон паттерн - один экземпляр на все приложение
     */
    public static ProfileRepository getProfileRepository() {
        if (profileRepository == null) {
            profileRepository = new JdbcProfileRepository();
        }
        return profileRepository;
    }

    /**
     * Метод для сброса репозиториев (полезно в тестах)
     */
    public static void reset() {
        storageCellRepository = null;
        profileRepository = null;
    }
}