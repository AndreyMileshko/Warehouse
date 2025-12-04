package com.warehouse.view.dialogs;

import com.warehouse.model.Profile;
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
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Диалоговое окно для массовой выдачи профилей со склада
 */
public class BulkRemoveProfileDialog {
    private static final Logger logger = LoggerFactory.getLogger(BulkRemoveProfileDialog.class);

    private final WarehouseService warehouseService;
    private Stage dialogStage;
    private boolean confirmed = false;
    private final List<Profile> selectedProfiles;

    // ТАБЛИЦА ДЛЯ УПРАВЛЕНИЯ КОЛИЧЕСТВОМ
    @FXML
    private TableView<ProfileQuantity> profilesTable;
    @FXML
    private TableColumn<ProfileQuantity, String> articleColumn;
    @FXML
    private TableColumn<ProfileQuantity, Integer> availableColumn;
    @FXML
    private TableColumn<ProfileQuantity, Integer> removeColumn;

    // ДРУГИЕ ЭЛЕМЕНТЫ
    @FXML
    private Label profilesCountLabel;
    @FXML
    private Label totalRemoveLabel;
    @FXML
    private Label statusLabel;

    private final ObservableList<ProfileQuantity> profilesData = FXCollections.observableArrayList();

    public BulkRemoveProfileDialog(List<Profile> selectedProfiles) {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.selectedProfiles = selectedProfiles;
    }

    /**
     * Класс для управления количеством выдачи по каждому профилю
     */
    public static class ProfileQuantity {
        private final Profile profile;
        private final IntegerProperty removeQuantity;

        public ProfileQuantity(Profile profile) {
            this.profile = profile;
            this.removeQuantity = new SimpleIntegerProperty(profile.getQuantity());
        }

        public Profile getProfile() { return profile; }
        public int getAvailableQuantity() { return profile.getQuantity(); }
        public int getRemoveQuantity() { return removeQuantity.get(); }
        public void setRemoveQuantity(int quantity) {
            // Ограничиваем максимальное количество доступным
            if (quantity > profile.getQuantity()) {
                removeQuantity.set(profile.getQuantity());
            } else if (quantity < 0) {
                removeQuantity.set(0);
            } else {
                removeQuantity.set(quantity);
            }
        }
        public IntegerProperty removeQuantityProperty() { return removeQuantity; }

        // ДОБАВЛЯЕМ МЕТОД ДЛЯ ОТОБРАЖЕНИЯ В ТАБЛИЦЕ
        public String getArticle() { return profile.getArticle(); }
    }

    /**
     * Показывает диалог массовой выдачи
     */
    public boolean showDialog(Window owner) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/dialogs/bulk_remove_profile_dialog.fxml"));
            loader.setController(this);
            Parent root = loader.load();

            dialogStage = new Stage();
            dialogStage.setTitle("Массовая выдача профилей");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(owner);
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(true);
            dialogStage.setMinWidth(600);
            dialogStage.setMinHeight(500);

            initializeData();

            dialogStage.showAndWait();
            return confirmed;

        } catch (Exception e) {
            logger.error("Error showing bulk remove profile dialog", e);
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

            // Заполняем таблицу данными
            for (Profile profile : selectedProfiles) {
                profilesData.add(new ProfileQuantity(profile));
            }

            setupTableColumns();
            profilesTable.setItems(profilesData);

            updateTotals();
            statusLabel.setText("Укажите количество для выдачи");
            statusLabel.setStyle("-fx-text-fill: #7f8c8d;");

        } catch (Exception e) {
            logger.error("Error initializing bulk dialog data", e);
            statusLabel.setText("Ошибка загрузки данных: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: red;");
        }
    }

    /**
     * Настройка колонок таблицы
     */
    private void setupTableColumns() {
        // ИСПРАВЛЯЕМ CellValueFactory ДЛЯ КОЛОНОК
        articleColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getProfile().getArticle()));

        availableColumn.setCellValueFactory(cellData ->
                new SimpleObjectProperty<>(cellData.getValue().getAvailableQuantity()));
        availableColumn.setStyle("-fx-alignment: CENTER;");

        removeColumn.setCellValueFactory(cellData ->
                cellData.getValue().removeQuantityProperty().asObject());

        removeColumn.setCellFactory(column -> new TableCell<ProfileQuantity, Integer>() {
            private final Spinner<Integer> spinner = new Spinner<>(0, Integer.MAX_VALUE, 0);

            {
                spinner.setEditable(true);
                spinner.valueProperty().addListener((obs, oldValue, newValue) -> {
                    ProfileQuantity item = getTableRow().getItem();
                    if (item != null) {
                        item.setRemoveQuantity(newValue);
                        updateTotals();
                    }
                });
            }

            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    ProfileQuantity profileQuantity = getTableRow().getItem();
                    SpinnerValueFactory.IntegerSpinnerValueFactory factory =
                            new SpinnerValueFactory.IntegerSpinnerValueFactory(0, profileQuantity.getAvailableQuantity(),
                                    profileQuantity.getRemoveQuantity());
                    spinner.setValueFactory(factory);
                    setGraphic(spinner);
                }
            }
        });
    }

    /**
     * Обновление итоговых значений
     */
    private void updateTotals() {
        int totalRemove = profilesData.stream().mapToInt(ProfileQuantity::getRemoveQuantity).sum();
        totalRemoveLabel.setText("Общее количество к выдаче: " + totalRemove + " шт");
    }

    /**
     * Обработчик нажатия кнопки "Выдать"
     */
    @FXML
    private void handleRemove() {
        if (validateInput()) {
            try {
                confirmed = true;
                dialogStage.close();
            } catch (Exception e) {
                logger.error("Error in bulk remove", e);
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
     * Обработчик нажатия кнопки "Выдать всё доступное"
     */
    @FXML
    private void handleRemoveAll() {
        for (ProfileQuantity pq : profilesData) {
            pq.setRemoveQuantity(pq.getAvailableQuantity());
        }
        profilesTable.refresh();
        updateTotals();

        // СРАЗУ ВЫПОЛНЯЕМ ОПЕРАЦИЮ
        if (validateInput()) {
            confirmed = true;
            dialogStage.close();
        }
    }

    /**
     * Валидация введенных данных
     */
    private boolean validateInput() {
        int totalToRemove = profilesData.stream().mapToInt(ProfileQuantity::getRemoveQuantity).sum();

        if (totalToRemove <= 0) {
            statusLabel.setText("Ошибка: Укажите количество для выдачи");
            statusLabel.setStyle("-fx-text-fill: red;");
            return false;
        }

        // Проверяем, что для всех профилей количество не превышает доступное
        for (ProfileQuantity pq : profilesData) {
            if (pq.getRemoveQuantity() > pq.getAvailableQuantity()) {
                statusLabel.setText("Ошибка: Количество превышает доступное для " + pq.getProfile().getArticle());
                statusLabel.setStyle("-fx-text-fill: red;");
                return false;
            }
        }

        statusLabel.setText("Валидация успешна");
        statusLabel.setStyle("-fx-text-fill: green;");
        return true;
    }

    /**
     * Получение данных для массовой операции
     */
    public ConcurrentHashMap<Long, Integer> getRemoveQuantities() {
        ConcurrentHashMap<Long, Integer> quantities = new ConcurrentHashMap<>();
        for (ProfileQuantity pq : profilesData) {
            if (pq.getRemoveQuantity() > 0) {
                quantities.put(pq.getProfile().getId(), pq.getRemoveQuantity());
            }
        }
        return quantities;
    }

    private void showErrorAlert() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText("Не удалось открыть диалог массовой выдачи");
        alert.showAndWait();
    }
}