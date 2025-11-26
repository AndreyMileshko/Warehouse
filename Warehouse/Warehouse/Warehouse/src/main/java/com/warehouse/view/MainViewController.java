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
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Контроллер для главного окна приложения.
 * <p>
 * ОТВЕТСТВЕННОСТИ:
 * - Управление основным интерфейсом пользователя
 * - Обработка действий пользователя
 * - Обновление данных в реальном времени
 * - Координация работы между диалоговыми окнами
 */
public class MainViewController {
    private static final Logger logger = LoggerFactory.getLogger(MainViewController.class);

    private final WarehouseService warehouseService;
    private Stage primaryStage;

    // ОСНОВНЫЕ ДАННЫЕ
    private final ObservableList<Profile> profilesData;
    private List<StorageCell> storageCells;
    private final Map<Long, String> cellNameCache = new ConcurrentHashMap<>();

    // FXML ЭЛЕМЕНТЫ
    @FXML
    private Label statusLabel;
    @FXML
    private Label statsLabel;
    @FXML
    private Label tableStatusLabel;
    @FXML
    private TextField searchField;

    // ТАБЛИЦА ПРОФИЛЕЙ
    @FXML
    private TableView<Profile> profilesTable;
    @FXML
    private TableColumn<Profile, Long> idColumn;
    @FXML
    private TableColumn<Profile, String> articleColumn;
    @FXML
    private TableColumn<Profile, Integer> lengthColumn;
    @FXML
    private TableColumn<Profile, Integer> quantityColumn;
    @FXML
    private TableColumn<Profile, Double> volumeColumn;
    @FXML
    private TableColumn<Profile, String> colorColumn;
    @FXML
    private TableColumn<Profile, String> cellColumn;
    @FXML
    private TableColumn<Profile, Void> actionsColumn;

    public MainViewController() {
        this.warehouseService = ServiceFactory.getWarehouseService();
        this.profilesData = FXCollections.observableArrayList();
        logger.info("MainViewController initialized");
    }

    /**
     * Установка primary stage для модальных окон
     */
    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    /**
     * Инициализация контроллера после загрузки FXML
     */
    @FXML
    public void initialize() {
        logger.debug("Initializing MainViewController UI components");
        setupTableColumns();
        loadInitialData();
        setupTableListeners();
    }

    /**
     * Настройка колонок таблицы
     */
    private void setupTableColumns() {
        // ОСНОВНЫЕ КОЛОНКИ С ДАННЫМИ
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        articleColumn.setCellValueFactory(new PropertyValueFactory<>("article"));
        lengthColumn.setCellValueFactory(new PropertyValueFactory<>("length"));
        quantityColumn.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        volumeColumn.setCellValueFactory(new PropertyValueFactory<>("volume"));
        colorColumn.setCellValueFactory(new PropertyValueFactory<>("color"));

        // КОЛОНКА ЯЧЕЙКИ - ПОКАЗЫВАЕМ НАЗВАНИЕ ЯЧЕЙКИ ВМЕСТО ID
        cellColumn.setCellValueFactory(cellData -> {
            Long cellId = cellData.getValue().getCellId();
            String cellName = findCellNameById(cellId);
            return new SimpleObjectProperty<>(cellName);
        });

        // КОЛОНКА ДЕЙСТВИЙ С КНОПКАМИ
        actionsColumn.setCellFactory(param -> new TableCell<>() {

            private final Button deleteButton = new Button("Удалить");
            private final Button moveButton = new Button("Переместить");
            private final Button removeButton = new Button("Выдать");

            {
                // НАСТРОЙКА КНОПОК
                deleteButton.getStyleClass().addAll("table-button", "delete-button");
                moveButton.getStyleClass().add("table-button");
                removeButton.getStyleClass().add("table-button");

                // ОБРАБОТЧИКИ СОБЫТИЙ
                deleteButton.setOnAction(event -> {
                    Profile profile = getTableView().getItems().get(getIndex());
                    handleDeleteProfileAction(profile);
                });

                moveButton.setOnAction(event -> {
                    Profile profile = getTableView().getItems().get(getIndex());
                    handleMoveProfileAction(profile);
                });

                removeButton.setOnAction(event -> {
                    Profile profile = getTableView().getItems().get(getIndex());
                    handleRemoveProfileAction(profile);
                });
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

        // ПРИВЯЗЫВАЕМ ДАННЫЕ К ТАБЛИЦЕ
        profilesTable.setItems(profilesData);
    }

    /**
     * Загрузка начальных данных
     */
    private void loadInitialData() {
        updateStatus("Загрузка данных...", "warning");
        // СБРАСЫВАЕМ КЭШ ПРИ ПЕРЕЗАГРУЗКЕ ДАННЫХ
        cellNameCache.clear(); // ЗАМЕНИЛИ resetCellNameCache() на cellNameCache.clear()

        // ЗАГРУЗКА В ФОНОВОМ ПОТОКЕ ДЛЯ ИЗБЕЖАНИЯ ЗАВИСАНИЯ UI
        new Thread(() -> {
            try {
                // ЗАГРУЗКА ПРОФИЛЕЙ И ЯЧЕЕК
                List<Profile> profiles = warehouseService.getFullInventory();
                storageCells = warehouseService.getAllStorageCells();

                // ОБНОВЛЕНИЕ UI В GUI ПОТОКЕ
                Platform.runLater(() -> {
                    safeUpdateProfilesList(profiles);
                    // ОБНОВЛЯЕМ КЭШ ЯЧЕЕК
                    updateCellNameCache();
                    // Сортировка по колонке ячейки (по возрастанию, лексикографически)
                    cellColumn.setSortType(TableColumn.SortType.ASCENDING);
                    profilesTable.getSortOrder().clear();
                    profilesTable.getSortOrder().add(cellColumn);
                    profilesTable.sort();
                    updateStatistics();
                    updateStatus("Данные загружены успешно", "success");
                    tableStatusLabel.setText("Загружено профилей: " + profiles.size());
                });

                logger.info("Initial data loaded: {} profiles, {} cells",
                        profiles.size(), storageCells.size());

            } catch (Exception e) {
                logger.error("Error loading initial data", e);
                Platform.runLater(() -> {
                    updateStatus("Ошибка загрузки данных", "error");
                    showError("Ошибка загрузки", "Не удалось загрузить данные: " + e.getMessage());
                });
            }
        }).start();
    }

    /**
     * Обновление статистики склада
     */
    private void updateStatistics() {
        try {
            WarehouseStatistics stats = warehouseService.getWarehouseStatistics();
            statsLabel.setText(stats.toShortString());
        } catch (Exception e) {
            logger.error("Error updating statistics", e);
            statsLabel.setText("Ошибка загрузки статистики");
        }
    }

    /**
     * Настройка слушателей таблицы
     */
    private void setupTableListeners() {
        // ОБНОВЛЕНИЕ СТАТУСА ПРИ ИЗМЕНЕНИИ ВЫДЕЛЕНИЯ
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

    // ==================== ПОТОКОБЕЗОПАСНЫЕ МЕТОДЫ ОБНОВЛЕНИЯ ====================

    /**
     * Потокобезопасное обновление всего списка профилей
     */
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

    /**
     * Потокобезопасное обновление отдельного профиля
     */
    private void safeUpdateProfile(Profile oldProfile, Profile newProfile) {
        if (oldProfile == null || newProfile == null) {
            logger.warn("Attempt to update with null profile");
            return;
        }

        if (Platform.isFxApplicationThread()) {
            synchronized (profilesData) {
                int index = profilesData.indexOf(oldProfile);
                if (index >= 0) {
                    profilesData.set(index, newProfile);
                }
            }
        } else {
            Platform.runLater(() -> {
                synchronized (profilesData) {
                    int index = profilesData.indexOf(oldProfile);
                    if (index >= 0) {
                        profilesData.set(index, newProfile);
                    }
                }
            });
        }
    }

    /**
     * Потокобезопасное удаление профиля
     */
    private void safeRemoveProfile(Profile profile) {
        if (profile == null) {
            logger.warn("Attempt to remove null profile");
            return;
        }

        if (Platform.isFxApplicationThread()) {
            synchronized (profilesData) {
                profilesData.remove(profile);
            }
        } else {
            Platform.runLater(() -> {
                synchronized (profilesData) {
                    profilesData.remove(profile);
                }
            });
        }
    }

    /**
     * Потокобезопасное добавление профиля
     */
    private void safeAddProfile(Profile profile) {
        if (profile == null) {
            logger.warn("Attempt to add null profile");
            return;
        }

        if (Platform.isFxApplicationThread()) {
            synchronized (profilesData) {
                profilesData.add(profile);
            }
        } else {
            Platform.runLater(() -> {
                synchronized (profilesData) {
                    profilesData.add(profile);
                }
            });
        }
    }

    // ==================== ОБРАБОТЧИКИ СОБЫТИЙ МЕНЮ ====================

    @FXML
    private void handleCreateCell() {
        logger.debug("Create cell action triggered");
        showCreateCellDialog();
    }

    @FXML
    private void handleAddProfile() {
        logger.debug("Add profile action triggered");
        showAddProfileDialog();
    }

    @FXML
    private void handleRemoveProfile() {
        logger.debug("Remove profile action triggered");
        Profile selected = profilesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showRemoveProfileDialog(selected);
        } else {
            showWarning("Выберите профиль", "Пожалуйста, выберите профиль для выдачи");
        }
    }

    @FXML
    private void handleMoveProfile() {
        logger.debug("Move profile action triggered");
        Profile selected = profilesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showMoveProfileDialog(selected);
        } else {
            showWarning("Выберите профиль", "Пожалуйста, выберите профиль для перемещения");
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

    @FXML
    private void handleResetSearch() {
        searchField.clear();
        loadInitialData();
    }

    // ==================== ОБРАБОТЧИКИ КОНТЕКСТНОГО МЕНЮ ====================

    /**
     * Обработчик просмотра деталей из контекстного меню
     */
    @FXML
    private void handleViewDetails() {
        Profile selected = profilesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showProfileDetails(selected);
        } else {
            showWarning("Выберите профиль", "Пожалуйста, выберите профиль для просмотра деталей");
        }
    }

    /**
     * Обработчик удаления профиля из контекстного меню
     */
    @FXML
    private void handleDeleteProfile() {
        Profile selected = profilesTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            confirmDeletion(selected);
        } else {
            showWarning("Выберите профиль", "Пожалуйста, выберите профиль для удаления");
        }
    }

    // ==================== ОБРАБОТЧИКИ КОНТЕКСТНОГО МЕНЮ И КНОПОК ====================

    /**
     * Обработчик удаления профиля из контекстного меню (с параметром)
     */
    private void handleDeleteProfileAction(Profile profile) {
        confirmDeletion(profile);
    }

    /**
     * Обработчик перемещения профиля из контекстного меню (с параметром)
     */
    private void handleMoveProfileAction(Profile profile) {
        showMoveProfileDialog(profile);
    }

    /**
     * Обработчик выдачи профиля из контекстного меню (с параметром)
     */
    private void handleRemoveProfileAction(Profile profile) {
        showRemoveProfileDialog(profile);
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ====================

    /**
     * Эффективный поиск названия ячейки по ID (с использованием умного кэширования)
     */
    private String findCellNameById(Long cellId) {
        if (storageCells == null) return "Неизвестно";

        // Проверяем кэш
        String cachedName = cellNameCache.get(cellId);
        if (cachedName != null) {
            return cachedName;
        }

        // Если нет в кэше - ищем в списке ячеек и заполняем кэш
        for (StorageCell cell : storageCells) {
            cellNameCache.put(cell.getId(), cell.getName());
        }

        // Теперь должно быть в кэше
        return cellNameCache.getOrDefault(cellId, "Ячейка " + cellId);
    }
    /**
     * Метод для обновления кэша при изменении данных ячеек
     */
    private void updateCellNameCache() {
        cellNameCache.clear();
        if (storageCells != null) {
            for (StorageCell cell : storageCells) {
                cellNameCache.put(cell.getId(), cell.getName());
            }
        }
    }

    private void confirmDeletion(Profile selected) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Подтверждение удаления");
        confirmation.setHeaderText("Удаление профиля");
        confirmation.setContentText("Вы уверены, что хотите удалить профиль:\n" +
                "Артикул: " + selected.getArticle() + "\n" +
                "Количество: " + selected.getQuantity() + " шт\n\n" +
                "Это действие нельзя отменить!");

        Optional<ButtonType> result = confirmation.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            deleteProfile(selected);
        }
    }

    /**
     * Обновление статусной метки
     */
    private void updateStatus(String message, String type) {
        statusLabel.setText(message);
        switch (type) {
            case "success":
                statusLabel.setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                break;
            case "error":
                statusLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                break;
            case "warning":
                statusLabel.setStyle("-fx-text-fill: #f39c12; -fx-font-weight: bold;");
                break;
            default:
                statusLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-weight: bold;");
        }
    }

    /**
     * Показ диалога создания ячейки
     */
    private void showCreateCellDialog() {
        try {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Создание ячейки");
            dialog.setHeaderText("Создание новой складской ячейки");
            dialog.setContentText("Введите название ячейки:");

            DialogPane dialogPane = dialog.getDialogPane();
            Button okButton = (Button) dialogPane.lookupButton(ButtonType.OK);
            okButton.setText("Создать");

            Button cancelButton = (Button) dialogPane.lookupButton(ButtonType.CANCEL);
            cancelButton.setText("Отмена");

            Optional<String> result = dialog.showAndWait();
            result.ifPresent(name -> {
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

    /**
     * Создание новой ячейки
     */
    private void createNewCell(String name, String description) {
        new Thread(() -> {
            try {
                StorageCell newCell = warehouseService.createStorageCell(name, description);

                Platform.runLater(() -> {
                    // ПЕРЕЗАГРУЖАЕМ ДАННЫЕ ЯЧЕЕК
                    storageCells = warehouseService.getAllStorageCells();
                    // ОБНОВЛЯЕМ КЭШ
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

    /**
     * Удаление профиля из БД
     */
    private void deleteProfile(Profile profile) {
        new Thread(() -> {
            try {
                boolean deleted = warehouseService.deleteProfile(profile.getId());

                Platform.runLater(() -> {
                    if (deleted) {
                        safeRemoveProfile(profile);
                        updateStatistics();
                        showInfo("Успех", "Профиль '" + profile.getArticle() + "' удален");
                        updateStatus("Профиль удален", "success");
                    } else {
                        showError("Ошибка", "Не удалось удалить профиль");
                    }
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

    // ==================== ДИАЛОГОВЫЕ ОКНА ====================

    private void showAddProfileDialog() {
        try {
            AddProfileDialog dialog = new AddProfileDialog();
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                // ОБНОВЛЯЕМ ДАННЫЕ ПОСЛЕ УСПЕШНОГО ДОБАВЛЕНИЯ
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
                // ОБНОВЛЯЕМ ДАННЫЕ ПОСЛЕ УСПЕШНОЙ ВЫДАЧИ
                loadInitialData();
                updateStatus("Профиль успешно выдан", "success");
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
                // ОБНОВЛЯЕМ ДАННЫЕ ПОСЛЕ УСПЕШНОГО ПЕРЕМЕЩЕНИЯ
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

    // ==================== ВСПОМОГАТЕЛЬНЫЕ ДИАЛОГИ ====================

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}