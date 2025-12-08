package com.warehouse.service;

import com.warehouse.model.Profile;
import com.warehouse.model.StorageCell;
import com.warehouse.repository.ProfileRepository;
import com.warehouse.repository.StorageCellRepository;
import com.warehouse.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Основной сервис для управления складскими операциями.

 * ОСОБЕННОСТИ ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ:
 * - Все методы должны быть потокобезопасными
 * - Бизнес-логика должна учитывать возможность конфликтующих операций
 * - Используются атомарные операции репозиториев для критических секций
 */
public class WarehouseService {
    private static final Logger logger = LoggerFactory.getLogger(WarehouseService.class);

    private final StorageCellRepository storageCellRepository;
    private final ProfileRepository profileRepository;

    /**
     * Основной конструктор с внедрением зависимостей
     * Теперь сервис не зависит от фабрик - зависимости передаются извне
     *
     * @param storageCellRepository - репозиторий ячеек
     * @param profileRepository - репозиторий профилей
     */
    public WarehouseService(StorageCellRepository storageCellRepository, ProfileRepository profileRepository) {
        this.storageCellRepository = storageCellRepository;
        this.profileRepository = profileRepository;
        logger.info("WarehouseService initialized with dependency injection");
    }

    // ==================== ОПЕРАЦИИ С ЯЧЕЙКАМИ ====================

    /**
     * Создание новой складской ячейки
     * БИЗНЕС-ПРАВИЛА:
     * - Название ячейки должно быть уникальным
     * - Название не может быть пустым или null
     *
     * @param name - название ячейки (например, "А-15")
     * @param description - описание ячейки
     * @return созданная ячейка
     * @throws WarehouseException если ячейка с таким названием уже существует
     */
    public StorageCell createStorageCell(String name, String description) {
        logger.info("Creating storage cell: '{}'", name);

        // ВАЛИДАЦИЯ ВХОДНЫХ ДАННЫХ
        if (name == null || name.trim().isEmpty()) {
            throw new WarehouseException("Название ячейки не может быть пустым");
        }

        String trimmedName = name.trim();

        // ПРОВЕРКА УНИКАЛЬНОСТИ НАЗВАНИЯ
        if (storageCellRepository.existsByName(trimmedName)) {
            throw new WarehouseException("Ячейка с названием '" + trimmedName + "' уже существует");
        }

        // СОЗДАНИЕ И СОХРАНЕНИЕ ЯЧЕЙКИ
        StorageCell cell = new StorageCell(trimmedName, description);
        StorageCell savedCell = storageCellRepository.save(cell);

        logger.info("Storage cell created successfully: '{}' (id: {})", savedCell.getName(), savedCell.getId());
        return savedCell;
    }

    /**
     * Получение списка всех складских ячеек
     *
     * @return список всех ячеек, отсортированный по названию
     */
    public List<StorageCell> getAllStorageCells() {
        logger.debug("Retrieving all storage cells");
        List<StorageCell> cells = storageCellRepository.findAll();
        logger.debug("Retrieved {} storage cells", cells.size());
        return cells;
    }

    /**
     * Поиск ячейки по названию
     *
     * @param name - название ячейки
     * @return Optional с найденной ячейкой или empty
     */
    public Optional<StorageCell> findStorageCellByName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return Optional.empty();
        }

        logger.debug("Searching for storage cell by name: '{}'", name);
        return storageCellRepository.findByName(name.trim());
    }

    /**
     * Удаление ячейки по ID
     * БИЗНЕС-ПРАВИЛА:
     * - Ячейка должна существовать
     * - В ячейке не должно быть профилей (каскадное удаление в БД, но предупреждаем пользователя)
     *
     * @param cellId - ID ячейки для удаления
     * @return true если удаление успешно
     * @throws WarehouseException если ячейка не существует или содержит профили
     */
    public boolean deleteStorageCell(Long cellId) {
        logger.info("Deleting storage cell with id: {}", cellId);

        // ПРОВЕРКА СУЩЕСТВОВАНИЯ ЯЧЕЙКИ
        StorageCell cell = storageCellRepository.findById(cellId)
                .orElseThrow(() -> new WarehouseException("Ячейка с ID " + cellId + " не найдена"));

        // ПРОВЕРКА НАЛИЧИЯ ПРОФИЛЕЙ В ЯЧЕЙКЕ
        List<Profile> profilesInCell = profileRepository.findByCellId(cellId);
        if (!profilesInCell.isEmpty()) {
            throw new WarehouseException(
                    "Невозможно удалить ячейку '" + cell.getName() + "'. " +
                            "В ячейке находится " + profilesInCell.size() + " профилей. " +
                            "Переместите или удалите профили перед удалением ячейки."
            );
        }

        // УДАЛЕНИЕ ЯЧЕЙКИ
        try {
            storageCellRepository.deleteById(cellId);
            logger.info("Storage cell '{}' (id: {}) deleted successfully", cell.getName(), cellId);
            return true;

        } catch (Exception e) {
            logger.error("Error deleting storage cell with id: {}", cellId, e);
            throw new WarehouseException("Ошибка при удалении ячейки: " + e.getMessage(), e);
        }
    }

    // ==================== ОПЕРАЦИИ С ПРОФИЛЯМИ ====================

    /**
     * Добавление (оприходование) профилей в складскую ячейку
     * БИЗНЕС-ПРАВИЛА:
     * - Ячейка должна существовать
     * - Количество должно быть положительным
     * - Длина должна быть положительной
     * - Если такой же профиль уже есть в ячейке - объединяем партии
     *
     * @param article - артикул профиля
     * @param length - длина ламели (мм)
     * @param quantity - количество ламелей
     * @param color - цвет профиля
     * @param cellId - ID ячейки для размещения
     * @return созданный или обновленный профиль
     * @throws WarehouseException если ячейка не существует или данные невалидны
     */
    public Profile addProfile(String article, int length, int quantity, String color, Long cellId) {
        logger.info("Adding profile: {} ({}mm, {}pcs, {}) to cell id: {}",
                article, length, quantity, color, cellId);

        // ВАЛИДАЦИЯ ВХОДНЫХ ДАННЫХ (включая проверку переполнения)
        validateProfileData(article, length, quantity, color, cellId);

        // ПРОВЕРКА СУЩЕСТВОВАНИЯ ЯЧЕЙКИ
        StorageCell cell = storageCellRepository.findById(cellId)
                .orElseThrow(() -> new WarehouseException("Ячейка с ID " + cellId + " не найдена"));

        // ПОИСК СУЩЕСТВУЮЩЕЙ ПАРТИИ ТАКОГО ЖЕ ПРОФИЛЯ В ЭТОЙ ЖЕ ЯЧЕЙКЕ
        Optional<Profile> existingProfile = findExistingProfileInCell(article, length, color, cellId);

        Profile resultProfile;
        if (existingProfile.isPresent()) {
            // ОБЪЕДИНЕНИЕ С СУЩЕСТВУЮЩЕЙ ПАРТИЕЙ
            Profile profile = existingProfile.get();
            logger.debug("Merging with existing profile id: {}, current quantity: {}",
                    profile.getId(), profile.getQuantity());

            // АТОМАРНОЕ УВЕЛИЧЕНИЕ КОЛИЧЕСТВА
            boolean updated = profileRepository.increaseQuantity(profile.getId(), quantity);
            if (!updated) {
                throw new WarehouseException("Не удалось объединить партии профилей");
            }

            // ОБНОВЛЯЕМ ДАННЫЕ ПРОФИЛЯ ДЛЯ ВОЗВРАТА
            profile.setQuantity(profile.getQuantity() + quantity);
            profile.calculateVolume(); // ПЕРЕСЧИТЫВАЕМ ОБЪЕМ
            resultProfile = profile;

            logger.info("Merged profile: {} in cell '{}'. New quantity: {}",
                    article, cell.getName(), resultProfile.getQuantity());
        } else {
            // СОЗДАНИЕ НОВОЙ ПАРТИИ
            Profile newProfile = new Profile(article, length, quantity, color, cellId);
            resultProfile = profileRepository.save(newProfile);

            logger.info("Created new profile: {} in cell '{}'. Quantity: {}",
                    article, cell.getName(), quantity);
        }

        return resultProfile;
    }

    /**
     * Выдача (списание) профилей со склада
     * БИЗНЕС-ПРАВИЛА:
     * - Профиль должен существовать
     * - Достаточное количество для списания
     * - Количество для списания должно быть положительным
     *
     * @param profileId - ID профиля для списания
     * @param quantityToRemove - количество для списания
     * @return обновленный профиль
     * @throws WarehouseException если профиль не найден или недостаточно количества
     */
    public Profile removeProfile(Long profileId, int quantityToRemove) {
        logger.info("Removing {} pieces from profile id: {}", quantityToRemove, profileId);

        if (quantityToRemove <= 0) {
            throw new WarehouseException("Количество для списания должно быть положительным");
        }

        // ПРОСТО ВЫЗЫВАЕМ АТОМАРНЫЙ МЕТОД БЕЗ ПОВТОРНЫХ ПОПЫТОК
        boolean updated = profileRepository.decreaseQuantity(profileId, quantityToRemove);

        if (!updated) {
            // Проверяем причину неудачи
            Profile currentProfile = profileRepository.findById(profileId)
                    .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден"));

            if (currentProfile.getQuantity() < quantityToRemove) {
                throw new WarehouseException(
                        "Недостаточно профилей для выдачи. Доступно: " +
                                currentProfile.getQuantity() + ", запрошено: " + quantityToRemove
                );
            }

            // Если количество достаточно, значит конфликт версий
            throw new WarehouseException(
                    "Не удалось выполнить списание. Данные были изменены другим пользователем. Попробуйте еще раз."
            );
        }

        // ПОЛУЧАЕМ ОБНОВЛЕННЫЙ ПРОФИЛЬ
        Profile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден после списания"));

        // ПРОВЕРЯЕМ, НУЖНО ЛИ УДАЛЯТЬ ПРОФИЛЬ (количество = 0)
        if (profile.getQuantity() == 0) {
            logger.info("Profile quantity reached 0, deleting profile: {} (id: {})",
                    profile.getArticle(), profileId);
            boolean deleted = profileRepository.deleteById(profileId);
            if (!deleted) {
                logger.warn("Failed to delete profile with zero quantity: {}", profileId);
            }
            return null;
        }

        logger.info("Successfully removed {} pieces from profile: {}. Remaining: {}",
                quantityToRemove, profile.getArticle(), profile.getQuantity());

        return profile;
    }

    /**
     * Перемещение профиля из одной ячейки в другую
     * БИЗНЕС-ПРАВИЛА:
     * - Профиль должен существовать
     * - Новая ячейка должна существовать
     * - Нельзя переместить в ту же ячейку
     * - Используется транзакция для обеспечения атомарности
     *
     * @param profileId - ID перемещаемого профиля
     * @param newCellId - ID новой ячейки
     * @return перемещенный профиль
     * @throws WarehouseException если профиль или ячейка не найдены
     */
    public Profile moveProfile(Long profileId, Long newCellId) {
        logger.info("Moving profile id: {} to cell id: {}", profileId, newCellId);

        // ВАЛИДАЦИЯ И ПРОВЕРКИ
        Profile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден"));

        if (profile.getCellId().equals(newCellId)) {
            throw new WarehouseException("Профиль уже находится в указанной ячейке");
        }

        StorageCell newCell = storageCellRepository.findById(newCellId)
                .orElseThrow(() -> new WarehouseException("Ячейка с ID " + newCellId + " не найдена"));

        Optional<Profile> existingProfileInNewCell = findExistingProfileInCell(
                profile.getArticle(), profile.getLength(), profile.getColor(), newCellId);

        // ИСПОЛЬЗУЕМ ТРАНЗАКЦИЮ ДЛЯ ОБЕСПЕЧЕНИЯ АТОМАРНОСТИ
        try (Connection conn = com.warehouse.util.DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false); // НАЧАЛО ТРАНЗАКЦИИ

            try {
                Profile resultProfile;

                if (existingProfileInNewCell.isPresent()) {
                    // ОБЪЕДИНЕНИЕ С СУЩЕСТВУЮЩЕЙ ПАРТИЕЙ В НОВОЙ ЯЧЕЙКЕ
                    Profile targetProfile = existingProfileInNewCell.get();

                    // АТОМАРНОЕ УВЕЛИЧЕНИЕ КОЛИЧЕСТВА В ЦЕЛЕВОЙ ПАРТИИ (в транзакции)
                    boolean quantityUpdated = profileRepository.increaseQuantity(
                            targetProfile.getId(), profile.getQuantity(), conn);
                    if (!quantityUpdated) {
                        throw new WarehouseException("Не удалось объединить партии при перемещении");
                    }

                    // УДАЛЕНИЕ ИСХОДНОЙ ПАРТИИ (в транзакции)
                    boolean deleted = profileRepository.deleteById(profileId, conn);
                    if (!deleted) {
                        throw new WarehouseException("Не удалось удалить исходную партию после объединения");
                    }

                    // ОБНОВЛЯЕМ ДАННЫЕ ЦЕЛЕВОГО ПРОФИЛЯ ДЛЯ ВОЗВРАТА
                    targetProfile.setQuantity(targetProfile.getQuantity() + profile.getQuantity());
                    targetProfile.calculateVolume();
                    resultProfile = targetProfile;

                    logger.info("Merged and moved profile: {} from cell {} to cell '{}'. New quantity: {}",
                            profile.getArticle(), profile.getCellId(), newCell.getName(), targetProfile.getQuantity());

                } else {
                    // ПРОСТОЕ ПЕРЕМЕЩЕНИЕ ПАРТИИ (в транзакции)
                    boolean moved = profileRepository.moveToCell(profileId, newCellId, conn);
                    if (!moved) {
                        throw new WarehouseException("Не удалось переместить профиль");
                    }

                    // ОБНОВЛЯЕМ ID ЯЧЕЙКИ В ОБЪЕКТЕ ПРОФИЛЯ
                    profile.setCellId(newCellId);
                    resultProfile = profile;

                    logger.info("Moved profile: {} to cell '{}'", profile.getArticle(), newCell.getName());
                }

                conn.commit(); // ПОДТВЕРЖДАЕМ ТРАНЗАКЦИЮ
                logger.debug("Transaction committed successfully for profile move");
                return resultProfile;

            } catch (Exception e) {
                // ОБЯЗАТЕЛЬНЫЙ ОТКАТ ПРИ ЛЮБОЙ ОШИБКЕ
                try {
                    conn.rollback();
                    logger.info("Transaction rolled back due to error");
                } catch (SQLException rollbackEx) {
                    logger.error("Failed to rollback transaction", rollbackEx);
                }

                logger.error("Transaction failed during profile move", e);
                if (e instanceof WarehouseException) {
                    throw (WarehouseException) e;
                }
                throw new WarehouseException("Ошибка при перемещении профиля: " + e.getMessage(), e);
            }

        } catch (SQLException e) {
            logger.error("Database error during profile move transaction", e);
            throw new WarehouseException("Ошибка базы данных при перемещении профиля", e);
        }
    }

    /**
     * Полное удаление профиля (партии) со склада
     * БИЗНЕС-ПРАВИЛА:
     * - Профиль должен существовать
     *
     * @param profileId - ID профиля для удаления
     * @return true если удаление успешно
     * @throws WarehouseException если профиль не найден
     */
    public boolean deleteProfile(Long profileId) {
        logger.info("Deleting profile with id: {}", profileId);

        // ПРОВЕРКА СУЩЕСТВОВАНИЯ ПРОФИЛЯ
        Profile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден"));

        // УДАЛЕНИЕ ПРОФИЛЯ
        boolean deleted = profileRepository.deleteById(profileId);
        if (deleted) {
            logger.info("Profile '{}' (id: {}) deleted successfully", profile.getArticle(), profileId);
        } else {
            logger.warn("Failed to delete profile with id: {}", profileId);
        }

        return deleted;
    }

    /**
     * Массовая выдача профилей в рамках одной транзакции
     */
    public BulkOperationResult bulkRemoveProfiles(ConcurrentHashMap<Long, Integer> profileQuantities) {
        logger.info("Bulk remove operation for {} profiles", profileQuantities.size());

        int successCount = 0;
        int errorCount = 0;
        List<String> errors = new CopyOnWriteArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try {
                ConcurrentHashMap<Long, Integer> quantities = new ConcurrentHashMap<>(profileQuantities);

                for (ConcurrentHashMap.Entry<Long, Integer> entry : quantities.entrySet()) {
                    Long profileId = entry.getKey();
                    Integer quantity = entry.getValue();

                    try {
                        boolean updated = profileRepository.decreaseQuantity(profileId, quantity);

                        if (updated) {
                            successCount++;
                            logger.debug("Successfully removed {} pieces from profile id: {}", quantity, profileId);

                            // ПРОВЕРЯЕМ И УДАЛЯЕМ ПРОФИЛИ С КОЛИЧЕСТВОМ 0
                            Profile currentProfile = profileRepository.findById(profileId).orElse(null);
                            if (currentProfile != null && currentProfile.getQuantity() == 0) {
                                logger.info("Profile quantity reached 0, deleting profile: {} (id: {})",
                                        currentProfile.getArticle(), profileId);
                                profileRepository.deleteById(profileId);
                            }
                        } else {
                            Profile currentProfile = profileRepository.findById(profileId)
                                    .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден"));

                            if (currentProfile.getQuantity() < quantity) {
                                errors.add("Профиль " + currentProfile.getArticle() + ": недостаточно количества (доступно: " + currentProfile.getQuantity() + ")");
                                errorCount++;
                            } else {
                                errors.add("Профиль " + currentProfile.getArticle() + ": конфликт версий");
                                errorCount++;
                            }
                        }

                    } catch (Exception e) {
                        errorCount++;
                        errors.add("Профиль ID " + profileId + ": " + e.getMessage());
                        logger.error("Error removing profile {} in bulk operation", profileId, e);
                    }
                }

                if (errorCount > 0) {
                    conn.rollback();
                    logger.warn("Bulk operation rolled back due to {} errors", errorCount);
                } else {
                    conn.commit();
                    logger.info("Bulk operation committed successfully: {} profiles", successCount);
                }

            } catch (SQLException e) {
                conn.rollback();
                throw new WarehouseException("Ошибка транзакции при массовой выдаче", e);
            }

        } catch (SQLException e) {
            throw new WarehouseException("Ошибка базы данных при массовой выдаче", e);
        }

        return new BulkOperationResult(successCount, errorCount, errors);
    }

    /**
     * Результат массовой операции
     */
    public static class BulkOperationResult {
        private final int successCount;
        private final int errorCount;
        private final List<String> errors;

        public BulkOperationResult(int successCount, int errorCount, List<String> errors) {
            this.successCount = successCount;
            this.errorCount = errorCount;
            this.errors = errors;
        }

        // Геттеры
        public int getSuccessCount() { return successCount; }
        public int getErrorCount() { return errorCount; }
        public List<String> getErrors() { return errors; }
        public boolean isCompleteSuccess() { return errorCount == 0; }
    }

    /**
     * Массовое перемещение профилей в рамках одной транзакции
     */
    public BulkOperationResult bulkMoveProfiles(List<Long> profileIds, Long targetCellId) {
        logger.info("Bulk move operation for {} profiles to cell {}", profileIds.size(), targetCellId);

        int successCount = 0;
        int errorCount = 0;
        List<String> errors = new CopyOnWriteArrayList<>();

        // Проверяем существование целевой ячейки
        StorageCell targetCell = storageCellRepository.findById(targetCellId)
                .orElseThrow(() -> new WarehouseException("Целевая ячейка с ID " + targetCellId + " не найдена"));

        // Используем транзакцию для атомарности
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Используем потокобезопасную копию
                List<Long> ids = new CopyOnWriteArrayList<>(profileIds);

                for (Long profileId : ids) {
                    try {
                        // Получаем актуальный профиль
                        Profile currentProfile = profileRepository.findById(profileId)
                                .orElseThrow(() -> new WarehouseException("Профиль с ID " + profileId + " не найден"));

                        // Проверяем, не пытаемся ли переместить в ту же ячейку
                        if (currentProfile.getCellId().equals(targetCellId)) {
                            logger.debug("Profile {} already in target cell, skipping", profileId);
                            successCount++; // Считаем успехом, т.к. профиль уже в нужной ячейке
                            continue;
                        }

                        // Выполняем атомарное перемещение
                        boolean moved = profileRepository.moveToCell(profileId, targetCellId);

                        if (moved) {
                            successCount++;
                            logger.debug("Successfully moved profile id: {} to cell id: {}", profileId, targetCellId);
                        } else {
                            errors.add("Профиль " + currentProfile.getArticle() + ": конфликт версий при перемещении");
                            errorCount++;
                        }

                    } catch (Exception e) {
                        errorCount++;
                        errors.add("Профиль ID " + profileId + ": " + e.getMessage());
                        logger.error("Error moving profile {} in bulk operation", profileId, e);
                    }
                }

                // Если есть ошибки - откатываем всю транзакцию
                if (errorCount > 0) {
                    conn.rollback();
                    logger.warn("Bulk move operation rolled back due to {} errors", errorCount);
                } else {
                    conn.commit();
                    logger.info("Bulk move operation committed successfully: {} profiles", successCount);
                }

            } catch (SQLException e) {
                conn.rollback();
                throw new WarehouseException("Ошибка транзакции при массовом перемещении", e);
            }

        } catch (SQLException e) {
            throw new WarehouseException("Ошибка базы данных при массовом перемещении", e);
        }

        return new BulkOperationResult(successCount, errorCount, errors);
    }

    // ==================== ПОИСК И ОТЧЕТЫ ====================

    /**
     * Получение полной инвентаризации склада
     *
     * @return список всех профилей на складе
     */
    public List<Profile> getFullInventory() {
        logger.debug("Retrieving full inventory");
        List<Profile> profiles = profileRepository.findAll();
        logger.debug("Retrieved {} profiles from inventory", profiles.size());
        return profiles;
    }

    /**
     * Поиск профилей по артикулу (частичное совпадение)
     *
     * @param articlePart - часть артикула для поиска
     * @return список найденных профилей
     */
    public List<Profile> searchProfilesByArticle(String articlePart) {
        if (articlePart == null || articlePart.trim().isEmpty()) {
            return List.of(); // возвращаем пустой список
        }

        logger.debug("Searching profiles by article part: '{}'", articlePart);
        return profileRepository.findByArticleContaining(articlePart.trim());
    }

    /**
     * Поиск профилей по ячейке
     *
     * @param cellId - ID ячейки
     * @return список профилей в указанной ячейке
     * @throws WarehouseException если ячейка не найдена
     */
    public List<Profile> getProfilesInCell(Long cellId) {
        // ПРОВЕРКА СУЩЕСТВОВАНИЯ ЯЧЕЙКИ
        storageCellRepository.findById(cellId)
                .orElseThrow(() -> new WarehouseException("Ячейка с ID " + cellId + " не найдена"));

        logger.debug("Retrieving profiles in cell id: {}", cellId);
        return profileRepository.findByCellId(cellId);
    }

    /**
     * Получение статистики по складу
     *
     * @return объект со статистикой
     */
    public WarehouseStatistics getWarehouseStatistics() {
        logger.debug("Calculating warehouse statistics");

        List<StorageCell> allCells = storageCellRepository.findAll();
        List<Profile> allProfiles = profileRepository.findAll();

        // ВЫЧИСЛЕНИЕ СТАТИСТИКИ
        int totalCells = allCells.size();
        int totalProfiles = allProfiles.size();
        int totalItems = allProfiles.stream().mapToInt(Profile::getQuantity).sum();
        double totalVolume = allProfiles.stream().mapToDouble(Profile::getVolume).sum();

        // ПОДСЧЕТ ЗАНЯТЫХ И СВОБОДНЫХ ЯЧЕЕК
        long occupiedCells = allCells.stream()
                .filter(cell -> !profileRepository.findByCellId(cell.getId()).isEmpty())
                .count();
        long emptyCells = totalCells - occupiedCells;

        WarehouseStatistics stats = new WarehouseStatistics(
                totalCells, occupiedCells, emptyCells, totalProfiles, totalItems, totalVolume
        );

        logger.info("Warehouse statistics calculated: {}", stats);
        return stats;
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ====================
    /**
     * Валидация данных профиля
     */
    private void validateProfileData(String article, int length, int quantity, String color, Long cellId) {
        if (article == null || article.trim().isEmpty()) {
            throw new WarehouseException("Артикул профиля не может быть пустым");
        }

        String trimmedArticle = article.trim();
        if (trimmedArticle.length() > 100) {
            throw new WarehouseException("Артикул не может превышать 100 символов");
        }

        // Проверка на допустимые символы (буквы, цифры, дефисы, пробелы, точки, запятые, подчеркивания)
        if (!trimmedArticle.matches("^[a-zA-ZА-Яа-я0-9\\-\\s_.,/|]+$")) {
            throw new WarehouseException("Артикул содержит недопустимые символы. Разрешены буквы, цифры, дефисы, пробелы, точки, запятые и подчеркивания");
        }

        if (length <= 0) {
            throw new WarehouseException("Длина профиля должна быть положительной");
        }
        if (length > 10000) {
            throw new WarehouseException("Длина не может превышать 10000 мм (10 м)");
        }

        if (quantity <= 0) {
            throw new WarehouseException("Количество профилей должно быть положительным");
        }
        if (quantity > 100000) {
            throw new WarehouseException("Количество не может превышать 100000");
        }

        if (color == null || color.trim().isEmpty()) {
            throw new WarehouseException("Цвет профиля не может быть пустым");
        }

        String trimmedColor = color.trim();
        if (trimmedColor.length() > 50) {
            throw new WarehouseException("Цвет не может превышать 50 символов");
        }

        if (cellId == null || cellId <= 0) {
            throw new WarehouseException("ID ячейки должен быть указан");
        }

        // ИСПРАВЛЕНИЕ: Безопасный расчет для избежания переполнения
        try {
            long totalLengthMm = Math.multiplyExact((long) length, (long) quantity);
            if (totalLengthMm > 10_000_000_000L) { // 10,000 км
                throw new WarehouseException("Общая длина партии слишком велика. Максимум: 10,000 км");
            }
        } catch (ArithmeticException e) {
            throw new WarehouseException("Общая длина партии слишком велика. Произошло переполнение при расчете");
        }
    }

    /**
     * Поиск существующей партии такого же профиля в указанной ячейке
     */
    private Optional<Profile> findExistingProfileInCell(String article, int length, String color, Long cellId) {
        List<Profile> profilesInCell = profileRepository.findByCellId(cellId);
        return profilesInCell.stream()
                .filter(p -> p.getArticle().equals(article) &&
                        p.getLength() == length &&
                        p.getColor().equals(color))
                .findFirst();
    }
}