package com.warehouse.view.dialogs;

import com.warehouse.model.Profile;
import com.warehouse.service.ServiceFactory;
import com.warehouse.service.WarehouseService;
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

/**
 * Диалоговое окно для выдачи (списания) профилей со склада
 */
public class RemoveProfileDialog {
    private static final Logger logger = LoggerFactory.getLogger(RemoveProfileDialog.class);

    private final WarehouseService warehouseService;
    private Stage dialogStage;
    private boolean confirmed = false;
    private final Profile profile;

    // FXML ЭЛЕМЕНТЫ
    @FXML
    Label profileInfoLabel;
    @FXML
    Label availableQuantityLabel;
    @FXML
    TextField quantityField;
    @FXML
    Label statusLabel;

    // РЕЗУЛЬТАТЫ ДИАЛОГА
    private int quantityToRemove;

    public RemoveProfileDialog(Profile profile) {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.profile = profile;
    }

    /**
     * Показывает диалог выдачи профиля
     */
    public boolean showDialog(Window owner) {
        try {
            // ЗАГРУЗКА FXML - устанавливаем контроллер явно
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/dialogs/remove_profile_dialog.fxml"));
            loader.setController(this);
            Parent root = loader.load();

            // СОЗДАНИЕ И НАСТРОЙКА ОКНА
            dialogStage = new Stage();
            dialogStage.setTitle("Выдача профиля со склада");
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
            logger.error("Error showing remove profile dialog", e);
            showErrorAlert();
            return false;
        }
    }

    /**
     * Инициализация данных диалога
     */
    private void initializeData() {
        try {
            // ЗАПОЛНЯЕМ ИНФОРМАЦИЮ О ПРОФИЛЕ
            profileInfoLabel.setText(profile.getArticle() + " (" + profile.getLength() + "мм, " + profile.getColor() + ")");
            availableQuantityLabel.setText("Доступно: " + profile.getQuantity() + " шт");

            // УСТАНАВЛИВАЕМ ПОДСКАЗКУ В ПОЛЕ КОЛИЧЕСТВА
            quantityField.setPromptText("Максимум: " + profile.getQuantity());

            // НАСТРОЙКА ВАЛИДАЦИИ
            setupValidation();

        } catch (Exception e) {
            logger.error("Error initializing dialog data", e);
            statusLabel.setText("Ошибка загрузки данных: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
    }

    /**
     * Настройка валидации
     */
    private void setupValidation() {
        // ВАЛИДАЦИЯ КОЛИЧЕСТВА - ТОЛЬКО ЦЕЛЫЕ ПОЛОЖИТЕЛЬНЫЕ ЧИСЛА
        quantityField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                quantityField.setText(newValue.replaceAll("\\D", "")); // Упрощено с \D
            }

            // ПРОВЕРКА ПРИ ВВОДЕ
            if (!newValue.isEmpty()) {
                try {
                    int quantity = Integer.parseInt(newValue);
                    if (quantity > profile.getQuantity()) {
                        statusLabel.setText("Ошибка: Запрошено больше чем доступно");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else if (quantity <= 0) {
                        statusLabel.setText("Ошибка: Количество должно быть положительным");
                        statusLabel.setStyle("-fx-text-fill: red;");
                    } else {
                        statusLabel.setText("Готово к выдаче");
                        statusLabel.setStyle("-fx-text-fill: green;");
                    }
                } catch (NumberFormatException e) {
                    statusLabel.setText("Ошибка: Некорректное количество");
                    statusLabel.setStyle("-fx-text-fill: red;");
                }
            } else {
                statusLabel.setText("Введите количество для выдачи");
                statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
            }
        });
    }

    /**
     * Обработчик нажатия кнопки "Выдать"
     */
    @FXML
    private void handleRemove() {
        if (validateInput()) {
            try {
                // УСТАНАВЛИВАЕМ quantityToRemove ПЕРЕД закрытием диалога
                quantityToRemove = Integer.parseInt(quantityField.getText());

                logger.debug("Setting quantityToRemove to: {}", quantityToRemove);
                confirmed = true;
                dialogStage.close();

            } catch (Exception e) {
                logger.error("Error in remove dialog", e);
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
     * Обработчик нажатия кнопки "Выдать все"
     */
    @FXML
    private void handleRemoveAll() {
        // УСТАНАВЛИВАЕМ ВСЕ ДОСТУПНОЕ КОЛИЧЕСТВО
        quantityField.setText(String.valueOf(profile.getQuantity()));

        // ТЕПЕРЬ ВЫЗЫВАЕМ handleRemove() чтобы установить quantityToRemove
        handleRemove();
    }

    /**
     * Валидация введенных данных
     */
    private boolean validateInput() {
        // ПРОВЕРКА КОЛИЧЕСТВА
        if (quantityField.getText() == null || quantityField.getText().trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите количество для выдачи");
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

            if (quantityValue > profile.getQuantity()) {
                statusLabel.setText("Ошибка: Недостаточно профилей для выдачи");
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

        // ВСЕ ПРОВЕРКИ ПРОЙДЕНЫ
        statusLabel.setText("Валидация успешна");
        statusLabel.setStyle("-fx-text-fill: green;");
        return true;
    }

    /**
     * Показ всплывающего сообщения об ошибке
     */
    private void showErrorAlert() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText("Не удалось открыть диалог выдачи профиля");
        alert.showAndWait();
    }

    // ГЕТТЕР ДЛЯ ПОЛУЧЕНИЯ РЕЗУЛЬТАТА

    public int getQuantityToRemove() {
        return quantityToRemove;
    }
}