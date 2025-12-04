package com.warehouse.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Сущность "Партия профилей"
 * ВАЖНО ДЛЯ МНОГОПОЛЬЗОВАТЕЛЬСКОЙ РАБОТЫ:
 * - При изменении количества в партии возможны конфликты
 * - Два пользователя могут одновременно изменить количество
 * - Бизнес-логика в сервисе должна обрабатывать эти случаи
 * - H2 обеспечивает целостность данных на уровне транзакций
 */
public class Profile {
    private static final Logger logger = LoggerFactory.getLogger(Profile.class);

    private Long id;
    private String article;
    private int length; // в миллиметрах
    private int quantity;
    private double volume; // Расчетное поле
    private String color;
    private Long cellId; // Ссылка на ячейку (внешний ключ)
    private int version;

    // Конструкторы
    public Profile() {
    }

    public Profile(String article, int length, int quantity, String color, Long cellId) {
        this.article = article;
        this.length = length;
        this.quantity = quantity;
        this.color = color;
        this.cellId = cellId;
        calculateVolume();
    }

    public Profile(Long id, String article, int length, int quantity, String color, Long cellId) {
        this.id = id;
        this.article = article;
        this.length = length;
        this.quantity = quantity;
        this.color = color;
        this.cellId = cellId;
        calculateVolume();
    }

    // Геттеры и сеттеры
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getArticle() {
        return article;
    }

    public void setArticle(String article) {
        this.article = article;
    }

    public int getLength() {
        return length;
    }

    public void setLength(int length) {
        this.length = length;
        calculateVolume();
    }
    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    /**
     * Количество ламелей в партии
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ:
     * - При одновременном изменении возможна потеря данных
     * - Сервисный слой должен использовать атомарные UPDATE запросы
     * - Пример: UPDATE profiles SET quantity = quantity - 10 WHERE id = ?
     */
    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
        calculateVolume();
    }

    public double getVolume() {
        return volume;
    }

    private void setVolume(double volume) {
        this.volume = volume;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Long getCellId() {
        return cellId;
    }

    public void setCellId(Long cellId) {
        this.cellId = cellId;
    }

    /**
     * Расчет объема партии
     * В МНОГОПОЛЬЗОВАТЕЛЬСКОМ РЕЖИМЕ:
     * - Этот метод выполняется на клиенте
     * - Объем пересчитывается при каждом изменении на клиенте
     * - Сервер БД хранит только конечное значение
     */
    public void calculateVolume() {
        try {
            long totalLength = Math.multiplyExact(this.length, this.quantity);
            this.volume = totalLength / 1000.0;
            this.version++; // увеличиваем версию при изменении
        } catch (ArithmeticException e) {
            this.volume = Double.MAX_VALUE;
            logger.warn("Volume calculation overflow for profile: {}", this.article);
        }
    }

    @Override
    public String toString() {
        return String.format("%s (%dмм, %dшт, %s)", article, length, quantity, color);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Profile profile = (Profile) o;
        return id != null && id.equals(profile.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }
}