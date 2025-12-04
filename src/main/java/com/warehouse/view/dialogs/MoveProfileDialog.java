package com.warehouse.view.dialogs;

import com.warehouse.model.Profile;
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
import java.util.stream.Collectors;

/**
 * Диалоговое окно для перемещения профилей между ячейками
 */
public class MoveProfileDialog {
    private static final Logger logger = LoggerFactory.getLogger(MoveProfileDialog.class);

    private final WarehouseService warehouseService;
    private Stage dialogStage;
    private boolean confirmed = false;
    private Profile profile;

    // FXML ЭЛЕМЕНТЫ
    @FXML private Label profileInfoLabel;
    @FXML private Label currentCellLabel;
    @FXML private ComboBox<StorageCell> targetCellComboBox;
    @FXML private Label statusLabel;

    // РЕЗУЛЬТАТЫ ДИАЛОГА
    private Long targetCellId;

    public MoveProfileDialog(Profile profile) {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.profile = profile;
    }

    /**
     * Показывает диалог перемещения профиля
     */
    public boolean showDialog(Window owner) {
        try {
            // ЗАГРУЗКА FXML
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/dialogs/move_profile_dialog.fxml"));
            loader.setController(this);
            Parent root = loader.load();

            // СОЗДАНИЕ И НАСТРОЙКА ОКНА
            dialogStage = new Stage();
            dialogStage.setTitle("Перемещение профиля");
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
            logger.error("Error showing move profile dialog", e);
            showAlert(Alert.AlertType.ERROR, "Ошибка", "Не удалось открыть диалог перемещения профиля");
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

            // ПОЛУЧАЕМ ТЕКУЩУЮ ЯЧЕЙКУ
            StorageCell currentCell = warehouseService.getAllStorageCells().stream()
                    .filter(cell -> cell.getId().equals(profile.getCellId()))
                    .findFirst()
                    .orElse(null);

            if (currentCell != null) {
                currentCellLabel.setText("Текущая ячейка: " + currentCell.getName());
            } else {
                currentCellLabel.setText("Текущая ячейка: Неизвестно");
            }

            // ЗАГРУЗКА СПИСКА ЯЧЕЕК (ИСКЛЮЧАЯ ТЕКУЩУЮ)
            List<StorageCell> allCells = warehouseService.getAllStorageCells();
            List<StorageCell> availableCells = allCells.stream()
                    .filter(cell -> !cell.getId().equals(profile.getCellId()))
                    .collect(Collectors.toList());

            targetCellComboBox.setItems(FXCollections.observableArrayList(availableCells));
            // ЕСЛИ ЕСТЬ ДОСТУПНЫЕ ЯЧЕЙКИ - ВЫБИРАЕМ ПЕРВУЮ
            if (!availableCells.isEmpty()) {
                targetCellComboBox.getSelectionModel().select(0);
                statusLabel.setText("Выберите целевую ячейку");
                statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
            } else {
                statusLabel.setText("Нет доступных ячеек для перемещения");
                statusLabel.setStyle("-fx-text-fill: red;");
            }

        } catch (Exception e) {
            logger.error("Error initializing dialog data", e);
            statusLabel.setText("Ошибка загрузки данных: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
    }

    /**
     * Обработчик нажатия кнопки "Переместить"
     */
    @FXML
    private void handleMove() {
        if (validateInput()) {
            try {
                targetCellId = targetCellComboBox.getSelectionModel().getSelectedItem().getId();

                // ВЫПОЛНЕНИЕ ОПЕРАЦИИ
                warehouseService.moveProfile(profile.getId(), targetCellId);

                confirmed = true;
                dialogStage.close();

            } catch (Exception e) {
                logger.error("Error moving profile", e);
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
     * Обработчик изменения выбора ячейки
     */
    @FXML
    private void handleCellSelection() {
        if (targetCellComboBox.getSelectionModel().getSelectedItem() != null) {
            statusLabel.setText("Готово к перемещению");
            statusLabel.setStyle("-fx-text-fill: green;");
        } else {
            statusLabel.setText("Выберите целевую ячейку");
            statusLabel.setStyle("-fx-text-fill: #7f8c8d;");
        }
    }

    /**
     * Валидация введенных данных
     */
    private boolean validateInput() {
        // ПРОВЕРКА ВЫБОРА ЯЧЕЙКИ
        if (targetCellComboBox.getSelectionModel().isEmpty()) {
            statusLabel.setText("Ошибка: Выберите целевую ячейку");
            statusLabel.setStyle("-fx-text-fill: red;");
            targetCellComboBox.requestFocus();
            return false;
        }

        StorageCell selectedCell = targetCellComboBox.getSelectionModel().getSelectedItem();
        if (selectedCell.getId().equals(profile.getCellId())) {
            statusLabel.setText("Ошибка: Нельзя переместить в ту же ячейку");
            statusLabel.setStyle("-fx-text-fill: red;");
            targetCellComboBox.requestFocus();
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

    // ГЕТТЕР ДЛЯ ПОЛУЧЕНИЯ РЕЗУЛЬТАТА

    public Long getTargetCellId() {
        return targetCellId;
    }
}