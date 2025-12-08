package com.warehouse.view.dialogs;

import com.warehouse.model.StorageCell;
import com.warehouse.service.ServiceFactory;
import com.warehouse.service.WarehouseService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Диалоговое окно для добавления (оприходования) профилей на склад
 */
public class AddProfileDialog {
    private static final Logger logger = LoggerFactory.getLogger(AddProfileDialog.class);

    private final WarehouseService warehouseService;
    private Stage dialogStage;
    private boolean confirmed = false;

    // FXML ЭЛЕМЕНТЫ
    @FXML
    private TextField articleField;
    @FXML
    private TextField lengthField;
    @FXML
    private TextField quantityField;
    @FXML
    private TextField colorField;
    @FXML
    private ComboBox<StorageCell> cellComboBox;
    @FXML
    private Label statusLabel;

    public AddProfileDialog() {
        this.warehouseService = ServiceFactory.getWarehouseService();
    }

    /**
     * Показывает диалог добавления профиля
     */
    public boolean showDialog(Window owner) {
        try {
            // ЗАГРУЗКА FXML
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/dialogs/add_profile_dialog.fxml"));
            loader.setController(this);
            Parent root = loader.load();

            // СОЗДАНИЕ И НАСТРОЙКА ОКНА
            dialogStage = new Stage();
            dialogStage.setTitle("Добавление профиля на склад");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(owner);
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);

            // ИНИЦИАЛИЗАЦИЯ ДАННЫХ
            initializeData();

            // ПОКАЗЫВАЕМ ОКНО И ЖДЕМ РЕЗУЛЬТАТ
            dialogStage.showAndWait();

            return confirmed;

        } catch (Exception e) {
            logger.error("Error showing add profile dialog", e);
            showAlert(Alert.AlertType.ERROR, "Ошибка", "Не удалось открыть диалог добавления профиля");
            return false;
        }
    }

    /**
     * Инициализация данных диалога
     */
    private void initializeData() {
        try {
            // ЗАГРУЗКА СПИСКА ЯЧЕЕК
            List<StorageCell> cells = warehouseService.getAllStorageCells();
            cellComboBox.setItems(FXCollections.observableArrayList(cells));

            // ЕСЛИ ЯЧЕЙКИ ЕСТЬ - ВЫБИРАЕМ ПЕРВУЮ
            if (!cells.isEmpty()) {
                cellComboBox.getSelectionModel().select(0);
            }

            // НАСТРОЙКА ВАЛИДАЦИИ ЧИСЛОВЫХ ПОЛЕЙ
            setupValidation();

            // УСТАНАВЛИВАЕМ ОГРАНИЧЕНИЯ ДЛИНЫ ТЕКСТА
            setupTextLimits();

        } catch (Exception e) {
            logger.error("Error initializing dialog data", e);
            statusLabel.setText("Ошибка загрузки данных: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
    }

    /**
     * Настройка ограничений длины текста
     */
    private void setupTextLimits() {
        // ОГРАНИЧЕНИЕ ДЛИНЫ АРТИКУЛА (100 символов)
        articleField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null && newValue.length() > 100) {
                articleField.setText(oldValue);
            }
        });

        // ОГРАНИЧЕНИЕ ДЛИНЫ ЦВЕТА (50 символов)
        colorField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null && newValue.length() > 50) {
                colorField.setText(oldValue);
            }
        });
    }

    /**
     * Настройка валидации числовых полей
     */
    private void setupValidation() {
        // ВАЛИДАЦИЯ ДЛИНЫ - ТОЛЬКО ЦЕЛЫЕ ПОЛОЖИТЕЛЬНЫЕ ЧИСЛА
        lengthField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                lengthField.setText(newValue.replaceAll("[^\\d]", ""));
            }

            // ПРОВЕРКА ПРИ ВВОДЕ
            if (!newValue.isEmpty()) {
                try {
                    int lengthValue = Integer.parseInt(newValue);
                    if (lengthValue > 10000) {
                        statusLabel.setText("Ошибка: Длина не должна превышать 10000 мм");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else if (lengthValue <= 0) {
                        statusLabel.setText("Ошибка: Длина должна быть положительной");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else {
                        statusLabel.setText("Продолжайте ввод...");
                        statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
                    }
                } catch (NumberFormatException e) {
                    statusLabel.setText("Ошибка: Некорректная длина");
                    statusLabel.setStyle("-fx-text-fill: red;");
                }
            } else {
                statusLabel.setText("Заполните все поля");
                statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
            }
        });

        // ВАЛИДАЦИЯ КОЛИЧЕСТВА - ТОЛЬКО ЦЕЛЫЕ ПОЛОЖИТЕЛЬНЫЕ ЧИСЛА
        quantityField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                quantityField.setText(newValue.replaceAll("[^\\d]", ""));
            }

            // ПРОВЕРКА ПРИ ВВОДЕ
            if (!newValue.isEmpty()) {
                try {
                    int quantityValue = Integer.parseInt(newValue);
                    if (quantityValue > 100000) {
                        statusLabel.setText("Ошибка: Количество не должно превышать 100000");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else if (quantityValue <= 0) {
                        statusLabel.setText("Ошибка: Количество должно быть положительным");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else {
                        // ПРОВЕРКА ОБЩЕЙ ДЛИНЫ
                        try {
                            String lengthText = lengthField.getText();
                            if (!lengthText.isEmpty()) {
                                int lengthValue = Integer.parseInt(lengthText);
                                long totalLength = Math.multiplyExact((long) lengthValue, (long) quantityValue);
                                if (totalLength > 10_000_000_000L) {
                                    statusLabel.setText("Предупреждение: Общая длина превышает 10,000 км");
                                    statusLabel.setStyle("-fx-text-fill: orange;");
                                } else {
                                    statusLabel.setText("Продолжайте ввод...");
                                    statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
                                }
                            }
                        } catch (ArithmeticException e) {
                            statusLabel.setText("Ошибка: Слишком большое количество для указанной длины");
                            statusLabel.setStyle("-fx-text-fill: red;");
                        }
                    }
                } catch (NumberFormatException e) {
                    statusLabel.setText("Ошибка: Некорректное количество");
                    statusLabel.setStyle("-fx-text-fill: red;");
                }
            } else {
                statusLabel.setText("Заполните все поля");
                statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
            }
        });
    }

    /**
     * Обработчик нажатия кнопки "Добавить"
     */
    @FXML
    private void handleAdd() {
        if (validateInput()) {
            try {
                // СОХРАНЕНИЕ ВВЕДЕННЫХ ДАННЫХ
                String article = articleField.getText().trim();
                int length = Integer.parseInt(lengthField.getText());
                int quantity = Integer.parseInt(quantityField.getText());
                String color = colorField.getText().trim();
                Long cellId = cellComboBox.getSelectionModel().getSelectedItem().getId();

                // ВЫПОЛНЕНИЕ ОПЕРАЦИИ
                warehouseService.addProfile(article, length, quantity, color, cellId);

                confirmed = true;
                dialogStage.close();

            } catch (Exception e) {
                logger.error("Error adding profile", e);
                statusLabel.setText("Ошибка: " + e.getMessage());
                statusLabel.setStyle("-fx-text-fill: red;");
            }
        }
    }

    /**
     * Обработчик нажатия кнопки "Отмена"
     */
    @FXML
    private void handleCancel() {
        confirmed = false;
        dialogStage.close();
    }

    /**
     * Валидация введенных данных
     */
    private boolean validateInput() {
        // ПРОВЕРКА АРТИКУЛА
        String article = articleField.getText();
        if (article == null || article.trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите артикул профиля");
            statusLabel.setStyle("-fx-text-fill: red;");
            articleField.requestFocus();
            return false;
        }

        String trimmedArticle = article.trim();
        if (trimmedArticle.length() > 100) {
            statusLabel.setText("Ошибка: Артикул не может превышать 100 символов");
            statusLabel.setStyle("-fx-text-fill: red;");
            articleField.requestFocus();
            return false;
        }

        // ПРОВЕРКА НЕДОПУСТИМЫХ СИМВОЛОВ В АРТИКУЛЕ
        if (!trimmedArticle.matches("^[a-zA-ZА-Яа-я0-9\\-\\s_.,/|]+$")) {
            statusLabel.setText("Ошибка: Артикул содержит недопустимые символы");
            statusLabel.setStyle("-fx-text-fill: red;");
            articleField.requestFocus();
            return false;
        }

        // ПРОВЕРКА ДЛИНЫ
        if (lengthField.getText() == null || lengthField.getText().trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите длину профиля");
            statusLabel.setStyle("-fx-text-fill: red;");
            lengthField.requestFocus();
            return false;
        }

        try {
            int lengthValue = Integer.parseInt(lengthField.getText());
            if (lengthValue <= 0) {
                statusLabel.setText("Ошибка: Длина должна быть положительной");
                statusLabel.setStyle("-fx-text-fill: red;");
                lengthField.requestFocus();
                return false;
            }
            if (lengthValue > 10000) { // Максимальная длина 10 метров
                statusLabel.setText("Ошибка: Длина не может превышать 10000 мм (10 м)");
                statusLabel.setStyle("-fx-text-fill: red;");
                lengthField.requestFocus();
                return false;
            }
        } catch (NumberFormatException e) {
            statusLabel.setText("Ошибка: Некорректная длина");
            statusLabel.setStyle("-fx-text-fill: red;");
            lengthField.requestFocus();
            return false;
        }

        // ПРОВЕРКА КОЛИЧЕСТВА
        if (quantityField.getText() == null || quantityField.getText().trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите количество");
            statusLabel.setStyle("-fx-text-fill: red;");
            quantityField.requestFocus();
            return false;
        }

        try {
            int quantityValue = Integer.parseInt(quantityField.getText());
            if (quantityValue <= 0) {
                statusLabel.setText("Ошибка: Количество должно быть положительным");
                statusLabel.setStyle("-fx-text-fill: red;");
                quantityField.requestFocus();
                return false;
            }
            if (quantityValue > 100000) { // Максимальное количество
                statusLabel.setText("Ошибка: Количество не может превышать 100000");
                statusLabel.setStyle("-fx-text-fill: red;");
                quantityField.requestFocus();
                return false;
            }
        } catch (NumberFormatException e) {
            statusLabel.setText("Ошибка: Некорректное количество");
            statusLabel.setStyle("-fx-text-fill: red;");
            quantityField.requestFocus();
            return false;
        }

        // ПРОВЕРКА ЦВЕТА
        String color = colorField.getText();
        if (color == null || color.trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите цвет профиля");
            statusLabel.setStyle("-fx-text-fill: red;");
            colorField.requestFocus();
            return false;
        }

        String trimmedColor = color.trim();
        if (trimmedColor.length() > 50) {
            statusLabel.setText("Ошибка: Цвет не может превышать 50 символов");
            statusLabel.setStyle("-fx-text-fill: red;");
            colorField.requestFocus();
            return false;
        }

        // ПРОВЕРКА ВЫБОРА ЯЧЕЙКИ
        if (cellComboBox.getSelectionModel().isEmpty()) {
            statusLabel.setText("Ошибка: Выберите ячейку для размещения");
            statusLabel.setStyle("-fx-text-fill: red;");
            cellComboBox.requestFocus();
            return false;
        }

        // ВСЕ ПРОВЕРКИ ПРОЙДЕНЫ
        statusLabel.setText("Валидация успешна");
        statusLabel.setStyle("-fx-text-fill: green;");
        return true;
    }

    /**
     * Показ всплывающего сообщения
     */
    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}