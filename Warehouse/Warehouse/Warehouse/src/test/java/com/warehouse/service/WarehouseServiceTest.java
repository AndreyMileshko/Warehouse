package com.warehouse.service;

import com.warehouse.model.Profile;
import com.warehouse.model.StorageCell;
import com.warehouse.repository.ProfileRepository;
import com.warehouse.repository.StorageCellRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Пример тестирования WarehouseService с mock-зависимостями
 */
class WarehouseServiceTest {

    private WarehouseService warehouseService;
    private StorageCellRepository storageCellRepository;
    private ProfileRepository profileRepository;

    @BeforeEach
    void setUp() {
        // СОЗДАЕМ MOCK-ЗАВИСИМОСТИ
        storageCellRepository = mock(StorageCellRepository.class);
        profileRepository = mock(ProfileRepository.class);

        // СОЗДАЕМ СЕРВИС С MOCK-ЗАВИСИМОСТЯМИ
        warehouseService = new WarehouseService(storageCellRepository, profileRepository);
    }

    @Test
    void testCreateStorageCell_Success() {
        // ПОДГОТОВКА
        String cellName = "А-01";
        String description = "Тестовая ячейка";
        StorageCell expectedCell = new StorageCell(1L, cellName, description);

        when(storageCellRepository.existsByName(cellName)).thenReturn(false);
        when(storageCellRepository.save(any(StorageCell.class))).thenReturn(expectedCell);

        // ВЫПОЛНЕНИЕ
        StorageCell result = warehouseService.createStorageCell(cellName, description);

        // ПРОВЕРКА
        assertNotNull(result);
        assertEquals(cellName, result.getName());
        assertEquals(description, result.getDescription());

        verify(storageCellRepository).existsByName(cellName);
        verify(storageCellRepository).save(any(StorageCell.class));
    }

    @Test
    void testAddProfile_Success() {
        // ПОДГОТОВКА
        String article = "TEST-001";
        int length = 3000;
        int quantity = 50;
        String color = "белый";
        Long cellId = 1L;

        StorageCell cell = new StorageCell(cellId, "А-01", "Тестовая ячейка");
        when(storageCellRepository.findById(cellId)).thenReturn(Optional.of(cell));
        when(profileRepository.findByCellId(cellId)).thenReturn(List.of());
        when(profileRepository.save(any(Profile.class))).thenAnswer(invocation -> {
            Profile profile = invocation.getArgument(0);
            profile.setId(1L);
            return profile;
        });

        // ВЫПОЛНЕНИЕ
        Profile result = warehouseService.addProfile(article, length, quantity, color, cellId);

        // ПРОВЕРКА
        assertNotNull(result);
        assertEquals(article, result.getArticle());
        assertEquals(length, result.getLength());
        assertEquals(quantity, result.getQuantity());

        verify(storageCellRepository).findById(cellId);
        verify(profileRepository).findByCellId(cellId);
        verify(profileRepository).save(any(Profile.class));
    }
}