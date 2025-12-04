package com.warehouse.repository;

import com.warehouse.model.Profile;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Интерфейс репозитория для работы с профилями.
 * <p>
 * ОСОБЕННОСТИ ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ:
 * - Критически важны атомарные операции для изменения количества
 * - При одновременном изменении возможны блокировки (H2 управляет ими)
 * - Все операции должны быть идемпотентными, где это возможно
 */
public interface ProfileRepository {

    /**
     * Найти все профили в базе данных
     *
     * @return List<Profile> - список всех профилей
     */
    List<Profile> findAll();

    /**
     * Найти профиль по ID
     *
     * @param id - идентификатор профиля
     * @return Optional<Profile> - найденный профиль или empty
     */
    Optional<Profile> findById(Long id);

    /**
     * Найти все профили в указанной ячейке
     *
     * @param cellId - идентификатор ячейки
     * @return List<Profile> - список профилей в ячейке
     */
    List<Profile> findByCellId(Long cellId);

    /**
     * Найти профили по артикулу (точное совпадение)
     *
     * @param article - артикул для поиска
     * @return List<Profile> - список найденных профилей
     */
    List<Profile> findByArticle(String article);

    /**
     * Найти профили по части артикула (LIKE поиск)
     * Полезно для поиска, когда пользователь помнит только часть артикула
     *
     * @param articlePart - часть артикула для поиска
     * @return List<Profile> - список найденных профилей
     */
    List<Profile> findByArticleContaining(String articlePart);

    /**
     * Найти профили по цвету
     *
     * @param color - цвет для поиска
     * @return List<Profile> - список профилей указанного цвета
     */
    List<Profile> findByColor(String color);

    /**
     * Сохранить профиль (создать новый или обновить существующий)
     *
     * @param profile - объект профиля для сохранения
     * @return Profile - сохраненный профиль с присвоенным ID
     */
    Profile save(Profile profile);

    /**
     * Удалить профиль по ID
     *
     * @param id - идентификатор профиля для удаления
     * @return boolean - true если удаление успешно
     */
    boolean deleteById(Long id);

    /**
     * Атомарное обновление количества профилей в партии
     * ВАЖНО: Использует SQL UPDATE для атомарного изменения
     * Это безопасно в многопользовательском режиме
     *
     * @param id          - идентификатор профиля
     * @param newQuantity - новое количество
     * @return boolean - true если обновление успешно
     */
    boolean updateQuantity(Long id, int newQuantity);

    /**
     * Атомарное увеличение количества профилей
     * Безопасно в многопользовательском режиме
     *
     * @param id     - идентификатор профиля
     * @param amount - на сколько увеличить количество
     * @return boolean - true если обновление успешно
     */
    boolean increaseQuantity(Long id, int amount);

    /**
     * Атомарное уменьшение количества профилей
     * Безопасно в многопользовательском режиме
     *
     * @param id     - идентификатор профиля
     * @param amount - на сколько уменьшить количество
     * @return boolean - true если обновление успешно и количество не стало отрицательным
     */
    boolean decreaseQuantity(Long id, int amount);

    /**
     * Переместить профиль в другую ячейку
     * Использует собственное соединение с авто-комитом
     *
     * @param id        - идентификатор профиля
     * @param newCellId - идентификатор новой ячейки
     * @return boolean - true если перемещение успешно
     */
    boolean moveToCell(Long id, Long newCellId);

    /**
     * Переместить профиль в другую ячейку в рамках существующей транзакции
     * ВАЖНО: Для использования в сложных операциях, требующих атомарности
     * Управление транзакцией осуществляется вызывающим кодом
     *
     * @param id          - идентификатор профиля
     * @param newCellId   - идентификатор новой ячейки
     * @param connection  - существующее соединение с БД (транзакция должна быть начата вызывающим кодом)
     * @return boolean - true если перемещение успешно
     * @throws SQLException - если произошла ошибка базы данных
     */
    boolean moveToCell(Long id, Long newCellId, Connection connection) throws SQLException;

    /**
     * Удалить профиль по ID в рамках существующей транзакции
     * ВАЖНО: Для использования в сложных операциях, требующих атомарности
     * Управление транзакцией осуществляется вызывающим кодом
     *
     * @param id         - идентификатор профиля для удаления
     * @param connection - существующее соединение с БД (транзакция должна быть начата вызывающим кодом)
     * @return boolean - true если удаление успешно
     * @throws SQLException - если произошла ошибка базы данных
     */
    boolean deleteById(Long id, Connection connection) throws SQLException;

    /**
     * Увеличить количество профилей в рамках существующей транзакции
     * ВАЖНО: Для использования в сложных операциях, требующих атомарности
     * Управление транзакцией осуществляется вызывающим кодом
     *
     * @param id         - идентификатор профиля
     * @param amount     - на сколько увеличить количество
     * @param connection - существующее соединение с БД (транзакция должна быть начата вызывающим кодом)
     * @return boolean - true если обновление успешно
     * @throws SQLException - если произошла ошибка базы данных
     */
    boolean increaseQuantity(Long id, int amount, Connection connection) throws SQLException;

    /**
     * Найти профили по диапазону длин
     * Полезно для поиска профилей определенной длины
     *
     * @param minLength - минимальная длина (включительно)
     * @param maxLength - максимальная длина (включительно)
     * @return List<Profile> - список профилей в указанном диапазоне длин
     */
    List<Profile> findByLengthBetween(int minLength, int maxLength);
}