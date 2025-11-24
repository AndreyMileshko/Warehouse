package com.warehouse.service;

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
     */
    public static WarehouseService getWarehouseService() {
        if (warehouseService == null) {
            warehouseService = new WarehouseService();
        }
        return warehouseService;
    }

    /**
     * Метод для сброса сервисов (полезно в тестах)
     */
    public static void reset() {
        warehouseService = null;
    }
}
