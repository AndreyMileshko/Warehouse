package com.warehouse.repository.impl;

import com.warehouse.model.Profile;
import com.warehouse.repository.ProfileRepository;
import com.warehouse.service.WarehouseException;
import com.warehouse.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC-реализация репозитория для профилей.
 * <p>
 * ОСОБЕННОСТИ ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ С СЕТЕВЫМ ФАЙЛОМ:
 * - Критически важны атомарные операции для изменения количества
 * - Используем транзакции для операций, затрагивающих несколько таблиц
 * - Все SELECT запросы должны быть эффективными для минимизации времени блокировок
 */
public class JdbcProfileRepository implements ProfileRepository {
    private static final Logger logger = LoggerFactory.getLogger(JdbcProfileRepository.class);

    /**
     * Преобразует ResultSet в объект Profile
     * ВАЖНО: volume рассчитывается на клиенте, но хранится в БД для отчетности
     */
    private Profile mapResultSetToProfile(ResultSet rs) throws SQLException {
        Profile profile = new Profile();
        profile.setId(rs.getLong("id"));
        profile.setArticle(rs.getString("article"));
        profile.setLength(rs.getInt("length"));
        profile.setQuantity(rs.getInt("quantity"));
        profile.setColor(rs.getString("color"));
        profile.setCellId(rs.getLong("cell_id"));
        profile.setVersion(rs.getInt("version"));

        // ВАЖНОЕ ИСПРАВЛЕНИЕ:
        // Вместо прямого установления объема из БД, мы пересчитываем его
        // Это гарантирует, что объем всегда соответствует формуле
        profile.calculateVolume();

        // Но также проверяем, что объем в БД корректен (для диагностики)
        double dbVolume = rs.getDouble("volume");
        double calculatedVolume = profile.getVolume();

        if (Math.abs(dbVolume - calculatedVolume) > 0.01) {
            logger.warn("Volume mismatch for profile id {}: DB has {}, calculated {}. Using calculated value.",
                    profile.getId(), dbVolume, calculatedVolume);
        }

        return profile;
    }

    @Override
    public List<Profile> findAll() {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles ORDER BY article, length";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                Profile profile = mapResultSetToProfile(rs);
                profiles.add(profile);
            }

            logger.debug("Retrieved {} profiles from network database", profiles.size());

        } catch (SQLException e) {
            logger.error("Error retrieving all profiles from network database", e);
            throw new RuntimeException("Database error while retrieving profiles. Check network connection.", e);
        }

        return profiles;
    }

    @Override
    public Optional<Profile> findById(Long id) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    logger.debug("Found profile by id: {}", id);
                    return Optional.of(profile);
                }
            }

        } catch (SQLException e) {
            logger.error("Error finding profile by id: {} in network database", id, e);
            throw new RuntimeException("Database error while finding profile", e);
        }

        logger.debug("Profile not found by id: {}", id);
        return Optional.empty();
    }

    @Override
    public List<Profile> findByCellId(Long cellId) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE cell_id = ? ORDER BY article";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, cellId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    profiles.add(profile);
                }
            }

            logger.debug("Found {} profiles in cell id: {}", profiles.size(), cellId);

        } catch (SQLException e) {
            logger.error("Error finding profiles by cell id: {} in network database", cellId, e);
            throw new RuntimeException("Database error while finding profiles by cell", e);
        }

        return profiles;
    }

    @Override
    public List<Profile> findByArticle(String article) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE article = ? ORDER BY length";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, article);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    profiles.add(profile);
                }
            }

            logger.debug("Found {} profiles with article: {}", profiles.size(), article);

        } catch (SQLException e) {
            logger.error("Error finding profiles by article: {} in network database", article, e);
            throw new RuntimeException("Database error while finding profiles by article", e);
        }

        return profiles;
    }

    @Override
    public List<Profile> findByArticleContaining(String articlePart) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE article LIKE ? ORDER BY article, length";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, "%" + articlePart + "%");

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    profiles.add(profile);
                }
            }

            logger.debug("Found {} profiles containing article part: '{}'", profiles.size(), articlePart);

        } catch (SQLException e) {
            logger.error("Error searching profiles by article part: {} in network database", articlePart, e);
            throw new RuntimeException("Database error while searching profiles", e);
        }

        return profiles;
    }

    @Override
    public List<Profile> findByColor(String color) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE color = ? ORDER BY article, length";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, color);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    profiles.add(profile);
                }
            }

            logger.debug("Found {} profiles with color: {}", profiles.size(), color);

        } catch (SQLException e) {
            logger.error("Error finding profiles by color: {} in network database", color, e);
            throw new RuntimeException("Database error while finding profiles by color", e);
        }

        return profiles;
    }

    @Override
    public Profile save(Profile profile) {
        // Перед сохранением убедимся, что объем рассчитан
        profile.calculateVolume();

        if (profile.getId() == null) {
            return insert(profile);
        } else {
            return update(profile);
        }
    }

    /**
     * Вставка нового профиля в базу данных
     */
    private Profile insert(Profile profile) {
        // ИСПРАВЛЕННЫЙ SQL с 7 параметрами
        String sql = "INSERT INTO profiles (article, length, quantity, volume, color, cell_id, version) VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            // Убедимся, что объем рассчитан
            profile.calculateVolume();

            // ИСПРАВЛЕННЫЙ ВЫЗОВ - теперь 7 параметров
            stmt.setString(1, profile.getArticle());
            stmt.setInt(2, profile.getLength());
            stmt.setInt(3, profile.getQuantity());
            stmt.setDouble(4, profile.getVolume());
            stmt.setString(5, profile.getColor());
            stmt.setLong(6, profile.getCellId());
            stmt.setInt(7, profile.getVersion()); // ДОБАВЛЯЕМ версию

            int affectedRows = stmt.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Creating profile failed, no rows affected.");
            }

            // Получаем сгенерированный ID
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    profile.setId(generatedKeys.getLong(1));
                    logger.info("Created new profile: {} (id: {}) in cell: {}",
                            profile.getArticle(), profile.getId(), profile.getCellId());
                } else {
                    throw new SQLException("Creating profile failed, no ID obtained.");
                }
            }

        } catch (SQLException e) {
            logger.error("Error creating profile: {} in network database", profile.getArticle(), e);

            // Проверяем нарушение внешнего ключа (ячейка не существует)
            if (e.getMessage().contains("foreign key constraint") || e.getMessage().contains("Referential integrity")) {
                throw new RuntimeException("Ячейка с ID " + profile.getCellId() + " не существует", e);
            } else {
                throw new RuntimeException("Ошибка базы данных при создании профиля. Проверьте сетевое подключение.", e);
            }
        }

        return profile;
    }

    /**
     * Обновление существующего профиля с проверкой версии
     */
    private Profile update(Profile profile) {
        String sql = "UPDATE profiles SET article = ?, length = ?, quantity = ?, volume = ?, color = ?, cell_id = ?, version = version + 1 " +
                "WHERE id = ? AND version = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            addProfileToDatabase(profile, stmt);
            stmt.setLong(7, profile.getId());
            stmt.setInt(8, profile.getVersion()); // Текущая версия для проверки

            int affectedRows = stmt.executeUpdate();
            if (affectedRows == 0) {
                // Проверяем, существует ли еще профиль
                Optional<Profile> existing = findById(profile.getId());
                if (existing.isEmpty()) {
                    throw new WarehouseException("Профиль с ID " + profile.getId() + " не найден");
                } else {
                    throw new WarehouseException("Конфликт версий при обновлении профиля. Данные были изменены другим пользователем.");
                }
            }

            // Обновляем версию в объекте
            profile.setVersion(profile.getVersion() + 1);

            logger.info("Updated profile: {} (id: {})", profile.getArticle(), profile.getId());

        } catch (SQLException e) {
            logger.error("Error updating profile: {} (id: {}) in network database",
                    profile.getArticle(), profile.getId(), e);

            // Проверяем нарушение внешнего ключа
            if (e.getMessage().contains("foreign key constraint")) {
                throw new RuntimeException("Ячейка с ID " + profile.getCellId() + " не существует", e);
            } else {
                throw new RuntimeException("Database error while updating profile", e);
            }
        }

        return profile;
    }

    @Override
    public boolean deleteById(Long id) {
        String sql = "DELETE FROM profiles WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);

            int affectedRows = stmt.executeUpdate();
            boolean deleted = affectedRows > 0;

            if (deleted) {
                logger.info("Deleted profile with id: {}", id);
            } else {
                logger.debug("Profile with id: {} not found for deletion", id);
            }

            return deleted;

        } catch (SQLException e) {
            logger.error("Error deleting profile with id: {} from network database", id, e);
            throw new RuntimeException("Database error while deleting profile", e);
        }
    }

    @Override
    public boolean deleteById(Long id, Connection connection) throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("Connection is null or closed");
        }
        String sql = "DELETE FROM profiles WHERE id = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, id);

            int affectedRows = stmt.executeUpdate();
            boolean deleted = affectedRows > 0;

            if (deleted) {
                logger.debug("Deleted profile with id: {} in transaction", id);
            } else {
                logger.debug("Profile with id: {} not found for deletion in transaction", id);
            }

            return deleted;
        }
    }

    @Override
    public boolean updateQuantity(Long id, int newQuantity) {
        // Сначала получаем профиль, чтобы узнать длину и текущую версию
        Optional<Profile> profileOpt = findById(id);
        if (profileOpt.isEmpty()) {
            return false;
        }

        Profile profile = profileOpt.get();
        double newVolume = (profile.getLength() * newQuantity) / 1000.0;

        // Обновляем с проверкой версии
        String sql = "UPDATE profiles SET quantity = ?, volume = ?, version = version + 1 WHERE id = ? AND version = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, newQuantity);
            stmt.setDouble(2, newVolume);
            stmt.setLong(3, id);
            stmt.setInt(4, profile.getVersion()); // Текущая версия

            int affectedRows = stmt.executeUpdate();
            boolean updated = affectedRows > 0;

            if (updated) {
                logger.debug("Updated quantity to {} for profile id: {}", newQuantity, id);
            } else {
                logger.debug("Profile with id: {} not found for quantity update or version conflict", id);
            }

            return updated;

        } catch (SQLException e) {
            logger.error("Error updating quantity for profile id: {}", id, e);
            throw new RuntimeException("Database error while updating quantity", e);
        }
    }

    @Override
    public boolean increaseQuantity(Long id, int amount) {
        // АТОМАРНАЯ операция БЕЗ предварительного SELECT версии
        String sql = "UPDATE profiles SET quantity = quantity + ?, " +
                "volume = ((quantity + ?) * length) / 1000.0, " +
                "version = version + 1 " +
                "WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, amount);
            stmt.setInt(2, amount);
            stmt.setLong(3, id);

            int affectedRows = stmt.executeUpdate();
            boolean updated = affectedRows > 0;

            if (updated) {
                logger.debug("Increased quantity by {} for profile id: {}", amount, id);
            } else {
                logger.warn("Failed to increase quantity by {} for profile id: {} - profile not found",
                        amount, id);
            }
            return updated;

        } catch (SQLException e) {
            logger.error("Error increasing quantity for profile id: {}", id, e);
            throw new RuntimeException("Database error while increasing quantity", e);
        }
    }

    @Override
    public boolean increaseQuantity(Long id, int amount, Connection connection) throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("Connection is null or closed");
        }

        // Сначала получаем текущую версию в рамках транзакции
        String selectSql = "SELECT version FROM profiles WHERE id = ?";
        int currentVersion;

        try (PreparedStatement selectStmt = connection.prepareStatement(selectSql)) {
            selectStmt.setLong(1, id);
            try (ResultSet rs = selectStmt.executeQuery()) {
                if (rs.next()) {
                    currentVersion = rs.getInt("version");
                } else {
                    return false; // Профиль не найден
                }
            }
        }

        // АТОМАРНАЯ операция в рамках транзакции с проверкой версии
        String sql = "UPDATE profiles SET quantity = quantity + ?, volume = ((quantity + ?) * length) / 1000.0, version = version + 1 WHERE id = ? AND version = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, amount);
            stmt.setInt(2, amount);
            stmt.setLong(3, id);
            stmt.setInt(4, currentVersion);

            int affectedRows = stmt.executeUpdate();
            boolean updated = affectedRows > 0;

            if (updated) {
                logger.debug("Increased quantity by {} for profile id: {} in transaction", amount, id);
            } else {
                logger.warn("Failed to increase quantity by {} for profile id: {} in transaction - version conflict or profile not found",
                        amount, id);
            }
            return updated;
        }
    }

    @Override
    public boolean decreaseQuantity(Long id, int amount) {
        // АТОМАРНАЯ операция БЕЗ предварительного SELECT версии
        String sql = "UPDATE profiles SET quantity = quantity - ?, " +
                "volume = ((quantity - ?) * length) / 1000.0, " +
                "version = version + 1 " +
                "WHERE id = ? AND quantity - ? >= 0";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, amount);
            stmt.setInt(2, amount);
            stmt.setLong(3, id);
            stmt.setInt(4, amount);

            int affectedRows = stmt.executeUpdate();
            boolean updated = affectedRows > 0;

            if (updated) {
                logger.debug("Decreased quantity by {} for profile id: {}", amount, id);
            } else {
                logger.warn("Failed to decrease quantity by {} for profile id: {} - insufficient quantity or profile not found",
                        amount, id);
            }
            return updated;

        } catch (SQLException e) {
            logger.error("Error decreasing quantity for profile id: {}", id, e);
            throw new RuntimeException("Database error while decreasing quantity", e);
        }
    }

    @Override
    public boolean moveToCell(Long id, Long newCellId) {
        String sql = "UPDATE profiles SET cell_id = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, newCellId);
            stmt.setLong(2, id);

            int affectedRows = stmt.executeUpdate();
            boolean moved = affectedRows > 0;

            if (moved) {
                logger.info("Moved profile id: {} to cell id: {}", id, newCellId);
            } else {
                logger.debug("Profile with id: {} not found for move operation", id);
            }

            return moved;

        } catch (SQLException e) {
            logger.error("Error moving profile id: {} to cell id: {} in network database", id, newCellId, e);

            // Проверяем нарушение внешнего ключа
            if (e.getMessage().contains("foreign key constraint")) {
                throw new RuntimeException("Ячейка с ID " + newCellId + " не существует", e);
            } else {
                throw new RuntimeException("Database error while moving profile", e);
            }
        }
    }

    @Override
    public boolean moveToCell(Long id, Long newCellId, Connection connection) throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("Connection is null or closed");
        }

        // Получаем текущую версию
        String selectSql = "SELECT version FROM profiles WHERE id = ?";
        int currentVersion;

        try (PreparedStatement selectStmt = connection.prepareStatement(selectSql)) {
            selectStmt.setLong(1, id);
            try (ResultSet rs = selectStmt.executeQuery()) {
                if (rs.next()) {
                    currentVersion = rs.getInt("version");
                } else {
                    return false; // Профиль не найден
                }
            }
        }

        String sql = "UPDATE profiles SET cell_id = ?, version = version + 1 WHERE id = ? AND version = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, newCellId);
            stmt.setLong(2, id);
            stmt.setInt(3, currentVersion);

            int affectedRows = stmt.executeUpdate();
            boolean moved = affectedRows > 0;

            if (moved) {
                logger.debug("Moved profile id: {} to cell id: {} in transaction", id, newCellId);
            } else {
                logger.debug("Profile with id: {} not found for move operation in transaction or version conflict", id);
            }

            return moved;
        }
    }

    @Override
    public List<Profile> findByLengthBetween(int minLength, int maxLength) {
        String sql = "SELECT id, article, length, quantity, volume, color, cell_id, version FROM profiles WHERE length BETWEEN ? AND ? ORDER BY length, article";
        List<Profile> profiles = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, minLength);
            stmt.setInt(2, maxLength);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Profile profile = mapResultSetToProfile(rs);
                    profiles.add(profile);
                }
            }

            logger.debug("Found {} profiles with length between {} and {}", profiles.size(), minLength, maxLength);

        } catch (SQLException e) {
            logger.error("Error finding profiles by length range in network database", e);
            throw new RuntimeException("Database error while finding profiles by length", e);
        }

        return profiles;
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ====================
    private void addProfileToDatabase(Profile profile, PreparedStatement stmt) throws SQLException {
        stmt.setString(1, profile.getArticle());
        stmt.setInt(2, profile.getLength());
        stmt.setInt(3, profile.getQuantity());
        stmt.setDouble(4, profile.getVolume());
        stmt.setString(5, profile.getColor());
        stmt.setLong(6, profile.getCellId());
        // Версия устанавливается отдельно в каждом методе
    }
}