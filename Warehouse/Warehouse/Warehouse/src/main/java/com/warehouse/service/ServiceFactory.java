package com.warehouse.service;

import com.warehouse.repository.RepositoryFactory;
import com.warehouse.repository.ProfileRepository;
import com.warehouse.repository.StorageCellRepository;

/**
 * Фабрика для создания сервисов.

 * ЦЕЛЬ: Централизованное создание сервисов для всего приложения
 * ПРЕИМУЩЕСТВА:
 * - Единая точка создания всех сервисов
 * - Легко управлять зависимостями между сервисами
 * - Упрощает тестирование (можно подменить mock-сервисы)
 * - Подготовка к внедрению Dependency Injection
 */
public class ServiceFactory {

    private static WarehouseService warehouseService;

    /**
     * Получить основной сервис управления складом
     * Используем синглтон паттерн - один экземпляр на все приложение
     * Теперь использует dependency injection вместо внутреннего создания зависимостей
     */
    public static WarehouseService getWarehouseService() {
        if (warehouseService == null) {
            StorageCellRepository storageCellRepository = RepositoryFactory.getStorageCellRepository();
            ProfileRepository profileRepository = RepositoryFactory.getProfileRepository();
            warehouseService = new WarehouseService(storageCellRepository, profileRepository);
        }
        return warehouseService;
    }

    /**
     * Метод для сброса сервисов (полезно в тестах)
     */
    public static void reset() {
        warehouseService = null;
    }

    /**
     * Метод для создания сервиса с кастомными зависимостями (для тестирования)
     *
     * @param storageCellRepository - кастомный репозиторий ячеек
     * @param profileRepository - кастомный репозиторий профилей
     * @return новый экземпляр WarehouseService
     */
    public static WarehouseService createWarehouseService(
            StorageCellRepository storageCellRepository,
            ProfileRepository profileRepository) {
        return new WarehouseService(storageCellRepository, profileRepository);
    }
}