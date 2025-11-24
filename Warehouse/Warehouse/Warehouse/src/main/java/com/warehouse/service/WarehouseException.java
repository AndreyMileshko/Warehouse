package com.warehouse.service;

/**
 * Исключение для бизнес-ошибок склада.
 *
 * ОТЛИЧИЯ ОТ STANDARD EXCEPTIONS:
 * - Содержит понятные пользователю сообщения
 * - Не требует stack trace для простых бизнес-ошибок
 * - Может быть показано напрямую в UI
 * - Не является критической ошибкой системы
 */
public class WarehouseException extends RuntimeException {

    public WarehouseException(String message) {
        super(message);
    }

    public WarehouseException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Конструктор для форматированных сообщений
     * Пример: new WarehouseException("Недостаточно %s, доступно: %d", "профилей", 5)
     */
    public WarehouseException(String format, Object... args) {
        super(String.format(format, args));
    }
}