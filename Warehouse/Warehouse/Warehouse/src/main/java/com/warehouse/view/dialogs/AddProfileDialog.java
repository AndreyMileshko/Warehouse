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

        } catch (Exception e) {
            logger.error("Error initializing dialog data", e);
            statusLabel.setText("Ошибка загрузки данных: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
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
        });

        // ВАЛИДАЦИЯ КОЛИЧЕСТВА - ТОЛЬКО ЦЕЛЫЕ ПОЛОЖИТЕЛЬНЫЕ ЧИСЛА
        quantityField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                quantityField.setText(newValue.replaceAll("[^\\d]", ""));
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
        if (articleField.getText() == null || articleField.getText().trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите артикул профиля");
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
        } catch (NumberFormatException e) {
            statusLabel.setText("Ошибка: Некорректное количество");
            statusLabel.setStyle("-fx-text-fill: red;");
            quantityField.requestFocus();
            return false;
        }

        // ПРОВЕРКА ЦВЕТА
        if (colorField.getText() == null || colorField.getText().trim().isEmpty()) {
            statusLabel.setText("Ошибка: Введите цвет профиля");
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