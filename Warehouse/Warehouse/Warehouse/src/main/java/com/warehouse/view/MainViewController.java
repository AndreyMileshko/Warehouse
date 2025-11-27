package com.warehouse.view;

import com.warehouse.model.Profile;
import com.warehouse.model.StorageCell;
import com.warehouse.service.ServiceFactory;
import com.warehouse.service.WarehouseService;
import com.warehouse.service.WarehouseStatistics;
import com.warehouse.view.dialogs.AddProfileDialog;
import com.warehouse.view.dialogs.RemoveProfileDialog;
import com.warehouse.view.dialogs.MoveProfileDialog;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Контроллер для главного окна приложения.
 */
public class MainViewController {
    private static final Logger logger = LoggerFactory.getLogger(MainViewController.class);

    // === ПОЛЯ КЛАССА ===
    private final WarehouseService warehouseService;
    private final ObservableList<Profile> profilesData;
    private final Map<Long, String> cellNameCache = new ConcurrentHashMap<>();
    private Stage primaryStage;
    private List<StorageCell> storageCells;

    // === FXML ЭЛЕМЕНТЫ ===
    @FXML private Label statusLabel;
    @FXML private Label statsLabel;
    @FXML private Label tableStatusLabel;
    @FXML private TextField searchField;
    @FXML private TableView<Profile> profilesTable;
    @FXML private TableColumn<Profile, Long> idColumn;
    @FXML private TableColumn<Profile, String> articleColumn;
    @FXML private TableColumn<Profile, Integer> lengthColumn;
    @FXML private TableColumn<Profile, Integer> quantityColumn;
    @FXML private TableColumn<Profile, Double> volumeColumn;
    @FXML private TableColumn<Profile, String> colorColumn;
    @FXML private TableColumn<Profile, String> cellColumn;
    @FXML private TableColumn<Profile, Void> actionsColumn;

    // === КОНСТРУКТОР И ИНИЦИАЛИЗАЦИЯ ===

    public MainViewController() {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.profilesData = FXCollections.observableArrayList();
        logger.info("MainViewController initialized");
    }

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    @FXML
    public void initialize() {
        logger.debug("Initializing MainViewController UI components");
        setupTableColumns();
        loadInitialData();
        setupTableListeners();
    }

    // === НАСТРОЙКА UI КОМПОНЕНТОВ ===

    private void setupTableColumns() {
        setupDataColumns();
        setupActionsColumn();
        profilesTable.setItems(profilesData);
    }

    private void setupDataColumns() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        articleColumn.setCellValueFactory(new PropertyValueFactory<>("article"));
        lengthColumn.setCellValueFactory(new PropertyValueFactory<>("length"));
        quantityColumn.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        volumeColumn.setCellValueFactory(new PropertyValueFactory<>("volume"));
        colorColumn.setCellValueFactory(new PropertyValueFactory<>("color"));
        cellColumn.setCellValueFactory(cellData -> {
            Long cellId = cellData.getValue().getCellId();
            return new SimpleObjectProperty<>(findCellNameById(cellId));
        });
    }

    private void setupActionsColumn() {
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button deleteButton = new Button("Удалить");
            private final Button moveButton = new Button("Переместить");
            private final Button removeButton = new Button("Выдать");

            {
                setupActionButtons();
            }

            private void setupActionButtons() {
                deleteButton.getStyleClass().addAll("table-button", "delete-button");
                moveButton.getStyleClass().add("table-button");
                removeButton.getStyleClass().add("table-button");

                deleteButton.setOnAction(event -> handleProfileAction(getTableView().getItems().get(getIndex()), "delete"));
                moveButton.setOnAction(event -> handleProfileAction(getTableView().getItems().get(getIndex()), "move"));
                removeButton.setOnAction(event -> handleProfileAction(getTableView().getItems().get(getIndex()), "remove"));
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    HBox buttons = new HBox(5, removeButton, moveButton, deleteButton);
                    buttons.setAlignment(javafx.geometry.Pos.CENTER);
                    setGraphic(buttons);
                }
            }
        });
    }

    private void setupTableListeners() {
        profilesTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) {
                        tableStatusLabel.setText("Выбран профиль: " + newSelection.getArticle());
                    } else {
                        tableStatusLabel.setText("Загружено профилей: " + profilesData.size());
                    }
                }
        );
    }

    // === ОБРАБОТЧИКИ СОБЫТИЙ МЕНЮ ===

    @FXML
    private void handleCreateCell() {
        logger.debug("Create cell action triggered");
        showCreateCellDialog();
    }

    @FXML
    private void handleDeleteCell() {
        logger.debug("Delete cell action triggered");
        showDeleteCellDialog();
    }

    @FXML
    private void handleAddProfile() {
        logger.debug("Add profile action triggered");
        showAddProfileDialog();
    }

    @FXML
    private void handleRemoveProfile() {
        logger.debug("Remove profile action triggered");
        Profile selected = getSelectedProfile();
        if (selected != null) {
            showRemoveProfileDialog(selected);
        } else {
            showNoProfileSelectedWarning("выдачи");
        }
    }

    @FXML
    private void handleMoveProfile() {
        logger.debug("Move profile action triggered");
        Profile selected = getSelectedProfile();
        if (selected != null) {
            showMoveProfileDialog(selected);
        } else {
            showNoProfileSelectedWarning("перемещения");
        }
    }

    @FXML
    private void handleRefresh() {
        logger.debug("Refresh action triggered");
        loadInitialData();
    }

    @FXML
    private void handleSearch() {
        String searchText = searchField.getText().trim();
        if (searchText.isEmpty()) {
            showWarning("Поиск", "Введите текст для поиска");
            return;
        }
        performSearch(searchText);
    }

    @FXML
    private void handleResetSearch() {
        searchField.clear();
        loadInitialData();
    }

    // === ОБРАБОТЧИКИ КОНТЕКСТНОГО МЕНЮ ===

    @FXML
    private void handleViewDetails() {
        Profile selected = getSelectedProfile();
        if (selected != null) {
            showProfileDetails(selected);
        } else {
            showNoProfileSelectedWarning("просмотра деталей");
        }
    }

    @FXML
    private void handleDeleteProfile() {
        Profile selected = getSelectedProfile();
        if (selected != null) {
            confirmProfileDeletion(selected);
        } else {
            showNoProfileSelectedWarning("удаления");
        }
    }

    // === ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ДЛЯ UI ===

    private Profile getSelectedProfile() {
        return profilesTable.getSelectionModel().getSelectedItem();
    }

    private void showNoProfileSelectedWarning(String action) {
        showWarning("Выберите профиль", "Пожалуйста, выберите профиль для " + action);
    }

    private void handleProfileAction(Profile profile, String action) {
        switch (action) {
            case "delete" -> confirmProfileDeletion(profile);
            case "move" -> showMoveProfileDialog(profile);
            case "remove" -> showRemoveProfileDialog(profile);
        }
    }

    // === ОПЕРАЦИИ С ДАННЫМИ ===

    private void loadInitialData() {
        updateStatus("Загрузка данных...", "warning");
        cellNameCache.clear();

        new Thread(() -> {
            try {
                List<Profile> profiles = warehouseService.getFullInventory();
                storageCells = warehouseService.getAllStorageCells();

                Platform.runLater(() -> {
                    safeUpdateProfilesList(profiles);
                    updateCellNameCache();
                    setupTableSorting();
                    updateStatistics();
                    updateStatus("Данные загружены успешно", "success");
                    tableStatusLabel.setText("Загружено профилей: " + profiles.size());
                });

                logger.info("Initial data loaded: {} profiles, {} cells", profiles.size(), storageCells.size());

            } catch (Exception e) {
                logger.error("Error loading initial data", e);
                Platform.runLater(() -> {
                    updateStatus("Ошибка загрузки данных", "error");
                    showError("Ошибка загрузки", "Не удалось загрузить данные: " + e.getMessage());
                });
            }
        }).start();
    }

    private void setupTableSorting() {
        cellColumn.setSortType(TableColumn.SortType.ASCENDING);
        profilesTable.getSortOrder().clear();
        profilesTable.getSortOrder().add(cellColumn);
        profilesTable.sort();
    }

    private void updateStatistics() {
        try {
            WarehouseStatistics stats = warehouseService.getWarehouseStatistics();
            statsLabel.setText(stats.toShortString());
        } catch (Exception e) {
            logger.error("Error updating statistics", e);
            statsLabel.setText("Ошибка загрузки статистики");
        }
    }

    private void performSearch(String searchText) {
        updateStatus("Поиск...", "warning");

        new Thread(() -> {
            try {
                List<Profile> foundProfiles = warehouseService.searchProfilesByArticle(searchText);

                Platform.runLater(() -> {
                    safeUpdateProfilesList(foundProfiles);
                    updateStatus("Найдено профилей: " + foundProfiles.size(), "success");
                    tableStatusLabel.setText("Результаты поиска: " + foundProfiles.size() + " профилей");
                });

            } catch (Exception e) {
                logger.error("Error during search", e);
                Platform.runLater(() -> {
                    updateStatus("Ошибка поиска", "error");
                    showError("Ошибка поиска", "Не удалось выполнить поиск: " + e.getMessage());
                });
            }
        }).start();
    }

    // === ОПЕРАЦИИ С ЯЧЕЙКАМИ ===

    private void showDeleteCellDialog() {
        try {
            List<StorageCell> allCells = warehouseService.getAllStorageCells();

            if (allCells.isEmpty()) {
                showWarning("Удаление ячейки", "Нет доступных ячеек для удаления");
                return;
            }

            ChoiceDialog<StorageCell> dialog = new ChoiceDialog<>(allCells.get(0), allCells);
            dialog.setTitle("Удаление ячейки");
            dialog.setHeaderText("Выберите ячейку для удаления");
            dialog.setContentText("Ячейка:");

            setupDialogButtons(dialog.getDialogPane());
            dialog.showAndWait().ifPresent(this::confirmCellDeletion);

        } catch (Exception e) {
            logger.error("Error showing delete cell dialog", e);
            showError("Ошибка", "Не удалось открыть диалог удаления ячейки: " + e.getMessage());
        }
    }

    private void setupDialogButtons(DialogPane dialogPane) {
        Button okButton = (Button) dialogPane.lookupButton(ButtonType.OK);
        okButton.setText("Создать");
        Button cancelButton = (Button) dialogPane.lookupButton(ButtonType.CANCEL);
        cancelButton.setText("Отмена");
    }

    private void confirmCellDeletion(StorageCell cell) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Подтверждение удаления");
        confirmation.setHeaderText("Удаление ячейки");
        confirmation.setContentText(buildCellDeletionMessage(cell));

        confirmation.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                deleteCell(cell);
            }
        });
    }

    private String buildCellDeletionMessage(StorageCell cell) {
        return "Вы уверены, что хотите удалить ячейку:\n" +
                "Название: " + cell.getName() + "\n" +
                "Описание: " + (cell.getDescription() != null ? cell.getDescription() : "нет описания") + "\n\n" +
                "Это действие нельзя отменить!";
    }

    private void deleteCell(StorageCell cell) {
        new Thread(() -> {
            try {
                boolean deleted = warehouseService.deleteStorageCell(cell.getId());

                Platform.runLater(() -> {
                    if (deleted) {
                        loadInitialData();
                        showInfo("Успех", "Ячейка '" + cell.getName() + "' успешно удалена");
                        updateStatus("Ячейка удалена", "success");
                    } else {
                        showError("Ошибка", "Не удалось удалить ячейку");
                    }
                });

            } catch (Exception e) {
                logger.error("Error deleting cell", e);
                Platform.runLater(() -> {
                    showError("Ошибка удаления", e.getMessage());
                    updateStatus("Ошибка удаления ячейки", "error");
                });
            }
        }).start();
    }

    // === ДИАЛОГОВЫЕ ОКНА ===

    private void showCreateCellDialog() {
        try {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Создание ячейки");
            dialog.setHeaderText("Создание новой складской ячейки");
            dialog.setContentText("Введите название ячейки:");

            setupDialogButtons(dialog.getDialogPane());

            dialog.showAndWait().ifPresent(name -> {
                TextInputDialog descDialog = new TextInputDialog();
                descDialog.setTitle("Описание ячейки");
                descDialog.setHeaderText("Ячейка: " + name);
                descDialog.setContentText("Введите описание ячейки (необязательно):");

                descDialog.showAndWait().ifPresent(description -> createNewCell(name, description));
            });

        } catch (Exception e) {
            logger.error("Error showing create cell dialog", e);
            showError("Ошибка", "Не удалось открыть диалог создания ячейки");
        }
    }

    private void createNewCell(String name, String description) {
        new Thread(() -> {
            try {
                StorageCell newCell = warehouseService.createStorageCell(name, description);

                Platform.runLater(() -> {
                    storageCells = warehouseService.getAllStorageCells();
                    updateCellNameCache();
                    updateStatistics();
                    showInfo("Успех", "Ячейка '" + newCell.getName() + "' успешно создана");
                    updateStatus("Ячейка создана: " + newCell.getName(), "success");
                });
            } catch (Exception e) {
                logger.error("Error creating cell", e);
                Platform.runLater(() -> {
                    showError("Ошибка создания", e.getMessage());
                    updateStatus("Ошибка создания ячейки", "error");
                });
            }
        }).start();
    }

    private void showAddProfileDialog() {
        try {
            AddProfileDialog dialog = new AddProfileDialog();
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                loadInitialData();
                updateStatus("Профиль успешно добавлен", "success");
            }

        } catch (Exception e) {
            logger.error("Error in add profile dialog", e);
            showError("Ошибка", "Не удалось добавить профиль: " + e.getMessage());
        }
    }

    private void showRemoveProfileDialog(Profile profile) {
        try {
            RemoveProfileDialog dialog = new RemoveProfileDialog(profile);
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                int quantityToRemove = dialog.getQuantityToRemove();

                // ВЫПОЛНЯЕМ ОПЕРАЦИЮ ВЫДАЧИ
                new Thread(() -> {
                    try {
                        Profile updatedProfile = warehouseService.removeProfile(profile.getId(), quantityToRemove);

                        Platform.runLater(() -> {
                            if (updatedProfile != null) {
                                // Обновляем данные в таблице
                                loadInitialData();
                                showInfo("Успех", "Выдано " + quantityToRemove + " шт профиля '" + profile.getArticle() + "'");
                            } else {
                                // Профиль полностью выдан и удален
                                loadInitialData();
                                showInfo("Успех", "Профиль '" + profile.getArticle() + "' полностью выдан");
                            }
                            updateStatus("Профиль выдан", "success");
                        });

                    } catch (Exception e) {
                        logger.error("Error removing profile", e);
                        Platform.runLater(() -> {
                            showError("Ошибка выдачи", e.getMessage());
                            updateStatus("Ошибка выдачи", "error");
                        });
                    }
                }).start();
            }
        } catch (Exception e) {
            logger.error("Error in remove profile dialog", e);
            showError("Ошибка", "Не удалось выполнить выдачу: " + e.getMessage());
        }
    }

    private void showMoveProfileDialog(Profile profile) {
        try {
            MoveProfileDialog dialog = new MoveProfileDialog(profile);
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                loadInitialData();
                updateStatus("Профиль успешно перемещен", "success");
            }

        } catch (Exception e) {
            logger.error("Error in move profile dialog", e);
            showError("Ошибка", "Не удалось выполнить перемещение: " + e.getMessage());
        }
    }

    private void showProfileDetails(Profile profile) {
        showInfo("Детали профиля",
                "Артикул: " + profile.getArticle() + "\n" +
                        "Длина: " + profile.getLength() + " мм\n" +
                        "Количество: " + profile.getQuantity() + " шт\n" +
                        "Объем: " + profile.getVolume() + "\n" +
                        "Цвет: " + profile.getColor() + "\n" +
                        "Ячейка: " + findCellNameById(profile.getCellId()));
    }

    // === ОПЕРАЦИИ С ПРОФИЛЯМИ ===

    private void confirmProfileDeletion(Profile profile) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Подтверждение удаления");
        confirmation.setHeaderText("Удаление профиля");
        confirmation.setContentText(buildProfileDeletionMessage(profile));

        confirmation.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                deleteProfile(profile);
            }
        });
    }

    private String buildProfileDeletionMessage(Profile profile) {
        return "Вы уверены, что хотите УДАЛИТЬ профиль:\n" +
                "Артикул: " + profile.getArticle() + "\n" +
                "Количество: " + profile.getQuantity() + " шт\n\n" +
                "Это действие нельзя отменить!";
    }

    /**
     * Удаление профиля из БД (полное списание)
     */
    private void deleteProfile(Profile profile) {
        new Thread(() -> {
            try {
                // ПРАВИЛЬНО: полное удаление профиля
                warehouseService.deleteProfile(profile.getId());

                Platform.runLater(() -> {
                    loadInitialData(); // Полная перезагрузка данных
                    showInfo("Успех", "Профиль '" + profile.getArticle() + "' удален");
                    updateStatus("Профиль удален", "success");
                });

            } catch (Exception e) {
                logger.error("Error deleting profile", e);
                Platform.runLater(() -> {
                    showError("Ошибка удаления", e.getMessage());
                    updateStatus("Ошибка удаления", "error");
                });
            }
        }).start();
    }

    // === ПОТОКОБЕЗОПАСНЫЕ ОПЕРАЦИИ ===

    private void safeUpdateProfilesList(List<Profile> newProfiles) {
        if (Platform.isFxApplicationThread()) {
            synchronized (profilesData) {
                profilesData.setAll(newProfiles);
            }
        } else {
            Platform.runLater(() -> {
                synchronized (profilesData) {
                    profilesData.setAll(newProfiles);
                }
            });
        }
    }

    private void safeUpdateProfile(Profile oldProfile, Profile newProfile) {
        if (oldProfile == null || newProfile == null) return;

        Runnable updateTask = () -> {
            synchronized (profilesData) {
                int index = profilesData.indexOf(oldProfile);
                if (index >= 0) {
                    profilesData.set(index, newProfile);
                }
            }
        };

        if (Platform.isFxApplicationThread()) {
            updateTask.run();
        } else {
            Platform.runLater(updateTask);
        }
    }

    private void safeRemoveProfile(Profile profile) {
        if (profile == null) return;

        Runnable removeTask = () -> {
            synchronized (profilesData) {
                profilesData.remove(profile);
            }
        };

        if (Platform.isFxApplicationThread()) {
            removeTask.run();
        } else {
            Platform.runLater(removeTask);
        }
    }

    private void safeAddProfile(Profile profile) {
        if (profile == null) return;

        Runnable addTask = () -> {
            synchronized (profilesData) {
                profilesData.add(profile);
            }
        };

        if (Platform.isFxApplicationThread()) {
            addTask.run();
        } else {
            Platform.runLater(addTask);
        }
    }

    // === ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ===

    private String findCellNameById(Long cellId) {
        if (storageCells == null) return "Неизвестно";

        String cachedName = cellNameCache.get(cellId);
        if (cachedName != null) {
            return cachedName;
        }

        for (StorageCell cell : storageCells) {
            cellNameCache.put(cell.getId(), cell.getName());
        }

        return cellNameCache.getOrDefault(cellId, "Ячейка " + cellId);
    }

    private void updateCellNameCache() {
        cellNameCache.clear();
        if (storageCells != null) {
            for (StorageCell cell : storageCells) {
                cellNameCache.put(cell.getId(), cell.getName());
            }
        }
    }

    private void updateStatus(String message, String type) {
        statusLabel.setText(message);
        String style;
        switch (type) {
            case "success":
                style = "-fx-text-fill: #27ae60; -fx-font-weight: bold;";
                break;
            case "error":
                style = "-fx-text-fill: #e74c3c; -fx-font-weight: bold;";
                break;
            case "warning":
                style = "-fx-text-fill: #f39c12; -fx-font-weight: bold;";
                break;
            default:
                style = "-fx-text-fill: #7f8c8d; -fx-font-weight: bold;";
                break;
        }
        statusLabel.setStyle(style);
    }

    // === ВСПОМОГАТЕЛЬНЫЕ ДИАЛОГИ ===

    private void showError(String title, String message) {
        showAlert(Alert.AlertType.ERROR, title, message);
    }

    private void showWarning(String title, String message) {
        showAlert(Alert.AlertType.WARNING, title, message);
    }

    private void showInfo(String title, String message) {
        showAlert(Alert.AlertType.INFORMATION, title, message);
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}