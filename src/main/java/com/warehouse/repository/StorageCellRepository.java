package com.warehouse.repository;

import com.warehouse.model.StorageCell;

import java.util.List;
import java.util.Optional;

/**
 * Интерфейс репозитория для работы со складскими ячейками.
 * <p>
 * ОСОБЕННОСТИ ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ:
 * - Методы должны быть готовы к одновременному доступу из нескольких клиентов
 * - H2 обеспечивает целостность данных на уровне транзакций
 * - Уникальность имени ячейки обеспечивается ограничением UNIQUE в БД
 */
public interface StorageCellRepository {

    /**
     * Найти все ячейки в базе данных
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ: возвращает актуальные данные на момент выполнения запроса
     *
     * @return List<StorageCell> - список всех ячеек, отсортированный по названию
     */
    List<StorageCell> findAll();

    /**
     * Найти ячейку по ID
     *
     * @param id - идентификатор ячейки
     * @return Optional<StorageCell> - обертка, которая может содержать ячейку или быть пустой
     */
    Optional<StorageCell> findById(Long id);

    /**
     * Найти ячейку по названию
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ: название должно быть уникальным
     *
     * @param name - название ячейки (например, "А-15")
     * @return Optional<StorageCell> - найденная ячейка или empty
     */
    Optional<StorageCell> findByName(String name);

    /**
     * Сохранить ячейку (создать новую или обновить существующую)
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ: при создании с существующим названием - SQLException
     *
     * @param cell - объект ячейки для сохранения
     * @return StorageCell - сохраненная ячейка с присвоенным ID
     * @throws RuntimeException если ячейка с таким названием уже существует
     */
    StorageCell save(StorageCell cell);

    /**
     * Удалить ячейку по ID
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ: каскадное удаление профилей (ON DELETE CASCADE)
     *
     * @param id - идентификатор ячейки для удаления
     * @return boolean - true если удаление успешно, false если ячейка не найдена
     */
    boolean deleteById(Long id);

    /**
     * Проверить существование ячейки с указанным названием
     *
     * @param name - название ячейки
     * @return boolean - true если ячейка с таким названием существует
     */
    boolean existsByName(String name);

    /**
     * Найти все ячейки, в названии которых содержится указанная строка
     * Полезно для поиска ячеек по части названия
     *
     * @param namePart - часть названия для поиска
     * @return List<StorageCell> - список подходящих ячеек
     */
    List<StorageCell> findByNameContaining(String namePart);
}
