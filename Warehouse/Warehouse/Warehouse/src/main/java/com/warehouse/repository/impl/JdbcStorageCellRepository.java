package com.warehouse.repository.impl;

import com.warehouse.model.StorageCell;
import com.warehouse.repository.StorageCellRepository;
import com.warehouse.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC-реализация репозитория для складских ячеек.
 * <p>
 * ОСОБЕННОСТИ ДЛЯ СЕТЕВОГО ФАЙЛА:
 * - Все операции должны быть быстрыми чтобы минимизировать время блокировок
 * - Используем PreparedStatement для защиты от SQL-инъекций
 * - Закрываем все ресурсы в try-with-resources
 */
public class JdbcStorageCellRepository implements StorageCellRepository {
    private static final Logger logger = LoggerFactory.getLogger(JdbcStorageCellRepository.class);

    /**
     * Преобразует ResultSet в объект StorageCell
     * Вынесено в отдельный метод для избежания дублирования кода
     */
    private StorageCell mapResultSetToStorageCell(ResultSet rs) throws SQLException {
        StorageCell cell = new StorageCell();
        cell.setId(rs.getLong("id"));
        cell.setName(rs.getString("name"));
        cell.setDescription(rs.getString("description"));
        return cell;
    }

    @Override
    public List<StorageCell> findAll() {
        String sql = "SELECT id, name, description FROM storage_cells ORDER BY name";
        List<StorageCell> cells = new ArrayList<>();

        // try-with-resources автоматически закрывает Connection, PreparedStatement и ResultSet
        // Это важно для избежания утечек памяти в многопользовательском режиме
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                StorageCell cell = mapResultSetToStorageCell(rs);
                cells.add(cell);
            }

            logger.debug("Retrieved {} storage cells from database", cells.size());

        } catch (SQLException e) {
            logger.error("Error retrieving all storage cells from network database", e);
            throw new RuntimeException("Database error while retrieving storage cells. Check network connection.", e);
        }

        return cells;
    }

    @Override
    public Optional<StorageCell> findById(Long id) {
        String sql = "SELECT id, name, description FROM storage_cells WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    StorageCell cell = mapResultSetToStorageCell(rs);
                    logger.debug("Found storage cell by id: {}", id);
                    return Optional.of(cell);
                }
            }

        } catch (SQLException e) {
            logger.error("Error finding storage cell by id: {} in network database", id, e);
            throw new RuntimeException("Database error while finding storage cell", e);
        }

        logger.debug("Storage cell not found by id: {}", id);
        return Optional.empty();
    }

    @Override
    public Optional<StorageCell> findByName(String name) {
        String sql = "SELECT id, name, description FROM storage_cells WHERE name = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    StorageCell cell = mapResultSetToStorageCell(rs);
                    logger.debug("Found storage cell by name: {}", name);
                    return Optional.of(cell);
                }
            }

        } catch (SQLException e) {
            logger.error("Error finding storage cell by name: {} in network database", name, e);
            throw new RuntimeException("Database error while finding storage cell by name", e);
        }

        logger.debug("Storage cell not found by name: {}", name);
        return Optional.empty();
    }

    @Override
    public StorageCell save(StorageCell cell) {
        // Определяем, это новая ячейка или существующая
        if (cell.getId() == null) {
            return insert(cell);
        } else {
            return update(cell);
        }
    }

    /**
     * Вставка новой ячейки в базу данных
     */
    private StorageCell insert(StorageCell cell) {
        String sql = "INSERT INTO storage_cells (name, description) VALUES (?, ?)";

        // В H2 нужно указать RETURN_GENERATED_KEYS чтобы получить сгенерированный ID
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, cell.getName());
            stmt.setString(2, cell.getDescription());

            int affectedRows = stmt.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Creating storage cell failed, no rows affected.");
            }

            // Получаем сгенерированный ID
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    cell.setId(generatedKeys.getLong(1));
                    logger.info("Created new storage cell: {} with id: {}", cell.getName(), cell.getId());
                } else {
                    throw new SQLException("Creating storage cell failed, no ID obtained.");
                }
            }

        } catch (SQLException e) {
            logger.error("Error creating storage cell: {} in network database", cell.getName(), e);

            // Проверяем, это ошибка уникальности или другая
            if (e.getMessage().contains("unique constraint") || e.getMessage().contains("Unique index")) {
                throw new RuntimeException("Ячейка с названием '" + cell.getName() + "' уже существует", e);
            } else {
                throw new RuntimeException("Ошибка базы данных при создании ячейки. Проверьте сетевое подключение.", e);
            }
        }

        return cell;
    }

    /**
     * Обновление существующей ячейки
     */
    private StorageCell update(StorageCell cell) {
        String sql = "UPDATE storage_cells SET name = ?, description = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, cell.getName());
            stmt.setString(2, cell.getDescription());
            stmt.setLong(3, cell.getId());

            int affectedRows = stmt.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Updating storage cell failed, no rows affected.");
            }

            logger.info("Updated storage cell: {} (id: {})", cell.getName(), cell.getId());

        } catch (SQLException e) {
            logger.error("Error updating storage cell: {} (id: {}) in network database",
                    cell.getName(), cell.getId(), e);
            throw new RuntimeException("Database error while updating storage cell", e);
        }

        return cell;
    }

    @Override
    public boolean deleteById(Long id) {
        String sql = "DELETE FROM storage_cells WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);

            int affectedRows = stmt.executeUpdate();
            boolean deleted = affectedRows > 0;

            if (deleted) {
                logger.info("Deleted storage cell with id: {}", id);
            } else {
                logger.debug("Storage cell with id: {} not found for deletion", id);
            }

            return deleted;

        } catch (SQLException e) {
            logger.error("Error deleting storage cell with id: {} from network database", id, e);
            throw new RuntimeException("Database error while deleting storage cell", e);
        }
    }

    @Override
    public boolean existsByName(String name) {
        String sql = "SELECT 1 FROM storage_cells WHERE name = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name);

            try (ResultSet rs = stmt.executeQuery()) {
                boolean exists = rs.next();
                logger.debug("Storage cell exists by name '{}': {}", name, exists);
                return exists;
            }

        } catch (SQLException e) {
            logger.error("Error checking storage cell existence by name: {} in network database", name, e);
            throw new RuntimeException("Database error while checking storage cell existence", e);
        }
    }

    @Override
    public List<StorageCell> findByNameContaining(String namePart) {
        String sql = "SELECT id, name, description FROM storage_cells WHERE name LIKE ? ORDER BY name";
        List<StorageCell> cells = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            // LIKE с % для поиска по части названия
            stmt.setString(1, "%" + namePart + "%");

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    StorageCell cell = mapResultSetToStorageCell(rs);
                    cells.add(cell);
                }
            }

            logger.debug("Found {} storage cells containing '{}'", cells.size(), namePart);

        } catch (SQLException e) {
            logger.error("Error searching storage cells by name part: {} in network database", namePart, e);
            throw new RuntimeException("Database error while searching storage cells", e);
        }

        return cells;
    }
}
