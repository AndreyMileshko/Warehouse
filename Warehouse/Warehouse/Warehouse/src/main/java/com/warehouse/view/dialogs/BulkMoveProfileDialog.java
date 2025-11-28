package com.warehouse.view.dialogs;

import com.warehouse.model.Profile;
import com.warehouse.model.StorageCell;
import com.warehouse.service.ServiceFactory;
import com.warehouse.service.WarehouseService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Диалоговое окно для массового перемещения профилей между ячейками
 */
public class BulkMoveProfileDialog {
    private static final Logger logger = LoggerFactory.getLogger(BulkMoveProfileDialog.class);

    private final WarehouseService warehouseService;
    private Stage dialogStage;
    private boolean confirmed = false;
    private final List<Profile> selectedProfiles;

    // FXML ЭЛЕМЕНТЫ
    @FXML
    private Label profilesCountLabel;
    @FXML
    private TextArea profilesInfoArea;
    @FXML
    private ComboBox<StorageCell> targetCellComboBox;
    @FXML
    private Label statusLabel;

    private Long targetCellId;

    public BulkMoveProfileDialog(List<Profile> selectedProfiles) {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.selectedProfiles = new CopyOnWriteArrayList<>(selectedProfiles); // ПОТОКОБЕЗОПАСНАЯ КОПИЯ
    }

    /**
     * Показывает диалог массового перемещения
     */
    public boolean showDialog(Window owner) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/dialogs/bulk_move_profile_dialog.fxml"));
            loader.setController(this);
            Parent root = loader.load();

            dialogStage = new Stage();
            dialogStage.setTitle("Массовое перемещение профилей");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(owner);
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.setMinWidth(500);
            dialogStage.setMinHeight(450);

            initializeData();

            dialogStage.showAndWait();
            return confirmed;

        } catch (Exception e) {
            logger.error("Error showing bulk move profile dialog", e);
            showErrorAlert();
            return false;
        }
    }

    /**
     * Инициализация данных диалога
     */
    private void initializeData() {
        try {
            profilesCountLabel.setText("Выбрано профилей: " + selectedProfiles.size());

            // Формируем информацию о профилях
            StringBuilder info = new StringBuilder();
            for (int i = 0; i < selectedProfiles.size(); i++) {
                Profile profile = selectedProfiles.get(i);
                info.append(String.format("%d. %s (%dмм, %dшт, %s)\n",
                        i + 1, profile.getArticle(), profile.getLength(),
                        profile.getQuantity(), profile.getColor()));
            }
            profilesInfoArea.setText(info.toString());

            // Загружаем список доступных ячеек
            List<StorageCell> allCells = warehouseService.getAllStorageCells();
            ObservableList<StorageCell> cellsList = FXCollections.observableArrayList(allCells);
            targetCellComboBox.setItems(cellsList);

            // Выбираем первую ячейку по умолчанию, если есть
            if (!allCells.isEmpty()) {
                targetCellComboBox.getSelectionModel().select(0);
            }

            statusLabel.setText("Выберите целевую ячейку");
            statusLabel.setStyle("-fx-text-fill: #7f8c8d;");

        } catch (Exception e) {
            logger.error("Error initializing bulk move dialog data", e);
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
                confirmed = true;
                dialogStage.close();
            } catch (Exception e) {
                logger.error("Error in bulk move", e);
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
        if (selectedProfiles.isEmpty()) {
            statusLabel.setText("Ошибка: Нет выбранных профилей");
            statusLabel.setStyle("-fx-text-fill: red;");
            return false;
        }

        if (targetCellComboBox.getSelectionModel().isEmpty()) {
            statusLabel.setText("Ошибка: Выберите целевую ячейку");
            statusLabel.setStyle("-fx-text-fill: red;");
            targetCellComboBox.requestFocus();
            return false;
        }

        StorageCell selectedCell = targetCellComboBox.getSelectionModel().getSelectedItem();

        // Проверяем, не пытаемся ли переместить в ту же ячейку
        long sameCellProfiles = selectedProfiles.stream()
                .filter(profile -> profile.getCellId().equals(selectedCell.getId()))
                .count();

        if (sameCellProfiles > 0) {
            statusLabel.setText("Предупреждение: " + sameCellProfiles + " профилей уже находятся в выбранной ячейке");
            statusLabel.setStyle("-fx-text-fill: orange;");
            // Не блокируем операцию, просто предупреждаем
        }

        statusLabel.setText("Валидация успешна");
        statusLabel.setStyle("-fx-text-fill: green;");
        return true;
    }

    /**
     * Получение ID целевой ячейки
     */
    public Long getTargetCellId() {
        return targetCellId;
    }

    /**
     * Получение списка ID профилей для перемещения
     */
    public List<Long> getProfileIds() {
        return selectedProfiles.stream()
                .map(Profile::getId)
                .collect(CopyOnWriteArrayList::new, List::add, List::addAll);
    }

    private void showErrorAlert() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText("Не удалось открыть диалог массового перемещения");
        alert.showAndWait();
    }
}