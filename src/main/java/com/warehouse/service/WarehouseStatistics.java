package com.warehouse.service;

/**
 * Класс для хранения статистики склада.
 * Используется для отчетности и дашбордов.
 */
public class WarehouseStatistics {
    private final int totalCells;
    private final long occupiedCells;
    private final long emptyCells;
    private final int totalProfileTypes;
    private final int totalItems;
    private final double totalVolume;

    public WarehouseStatistics(int totalCells, long occupiedCells, long emptyCells,
                               int totalProfileTypes, int totalItems, double totalVolume) {
        this.totalCells = totalCells;
        this.occupiedCells = occupiedCells;
        this.emptyCells = emptyCells;
        this.totalProfileTypes = totalProfileTypes;
        this.totalItems = totalItems;
        this.totalVolume = totalVolume;
    }

    // Геттеры
    public int getTotalCells() { return totalCells; }
    public long getOccupiedCells() { return occupiedCells; }
    public long getEmptyCells() { return emptyCells; }
    public int getTotalProfileTypes() { return totalProfileTypes; }
    public int getTotalItems() { return totalItems; }
    public double getTotalVolume() { return totalVolume; }

    /**
     * Процент занятых ячеек
     */
    public double getOccupancyPercentage() {
        return totalCells > 0 ? (occupiedCells * 100.0) / totalCells : 0.0;
    }

    @Override
    public String toString() {
        return String.format(
                "WarehouseStats[cells=%d/%d/%d (total/occupied/empty), profiles=%d types, items=%d, volume=%.2f]",
                totalCells, occupiedCells, emptyCells, totalProfileTypes, totalItems, totalVolume
        );
    }

    /**
     * Краткое описание для показа в UI
     */
    public String toShortString() {
        return String.format(
                "Ячеек: %d (%d занято, %d свободно) | Профилей: %d видов, %d шт | Объем: %.2f",
                totalCells, occupiedCells, emptyCells, totalProfileTypes, totalItems, totalVolume
        );
    }
}
