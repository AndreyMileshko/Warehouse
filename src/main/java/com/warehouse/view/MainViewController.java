package com.warehouse.view;

import com.warehouse.model.Profile;
import com.warehouse.model.StorageCell;
import com.warehouse.service.ServiceFactory;
import com.warehouse.service.WarehouseService;
import com.warehouse.service.WarehouseStatistics;
import com.warehouse.view.dialogs.*;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import java.util.stream.Collectors;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Контроллер для главного окна приложения.
 */
public class MainViewController {
    private static final Logger logger = LoggerFactory.getLogger(MainViewController.class);

    // === ПОЛЯ КЛАССА ===
    private final WarehouseService warehouseService;
    private final Map<Long, String> cellNameCache = new ConcurrentHashMap<>();
    private Stage primaryStage;
    private List<StorageCell> storageCells;

    // === НОВЫЕ ПОЛЯ ДЛЯ ВЫБОРА ===
    private final ObservableList<ProfileWrapper> wrappedProfilesData = FXCollections.observableArrayList();
    private final Map<Long, ProfileWrapper> profileWrapperMap = new ConcurrentHashMap<>();
    private StorageCell selectedCellFilter = null;

    // === FXML ЭЛЕМЕНТЫ ===
    @FXML private Label statusLabel;
    @FXML private Label statsLabel;
    @FXML private Label tableStatusLabel;
    @FXML private TextField searchField;
    @FXML private TableView<ProfileWrapper> profilesTable;
    @FXML private TableColumn<ProfileWrapper, Boolean> selectColumn;
    @FXML private TableColumn<ProfileWrapper, String> articleColumn;
    @FXML private TableColumn<ProfileWrapper, Integer> lengthColumn;
    @FXML private TableColumn<ProfileWrapper, Integer> quantityColumn;
    @FXML private TableColumn<ProfileWrapper, Double> volumeColumn;
    @FXML private TableColumn<ProfileWrapper, String> colorColumn;
    @FXML private TableColumn<ProfileWrapper, String> cellColumn;
    @FXML private TableColumn<ProfileWrapper, Void> actionsColumn;
    @FXML private ComboBox<StorageCell> cellFilterComboBox;

    // === КОНСТРУКТОР И ИНИЦИАЛИЗАЦИЯ ===

    public MainViewController() {
        this.warehouseService = ServiceFactory.getWarehouseService();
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

    // === КЛАСС-ОБЕРТКА ДЛЯ ПРОФИЛЕЙ С ЧЕКБОКСОМ ===

    /**
     * Класс-обертка для отображения профиля с чекбоксом
     */
    private static class ProfileWrapper {
        private final Profile profile;
        private final BooleanProperty selected;

        public ProfileWrapper(Profile profile) {
            this.profile = profile;
            this.selected = new SimpleBooleanProperty(false);
        }

        public Profile getProfile() { return profile; }
        public boolean isSelected() { return selected.get(); }
        public void setSelected(boolean selected) { this.selected.set(selected); }
        public BooleanProperty selectedProperty() { return selected; }
    }

    // === НАСТРОЙКА UI КОМПОНЕНТОВ ===

    private void setupTableColumns() {
        setupSelectColumn(); // НОВАЯ КОЛОНКА С ЧЕКБОКСАМИ
        setupDataColumns();
        setupActionsColumn();
        profilesTable.setItems(wrappedProfilesData);
    }

    /**
     * Настройка колонки с чекбоксами для выбора
     */
    private void setupSelectColumn() {
        selectColumn.setCellValueFactory(cellData -> cellData.getValue().selectedProperty());
        selectColumn.setCellFactory(column -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();

            {
                checkBox.setOnAction(event -> {
                    ProfileWrapper wrapper = getTableRow().getItem();
                    if (wrapper != null) {
                        wrapper.setSelected(checkBox.isSelected());
                        updateMenuButtonsState();
                    }
                });
            }

            @Override
            protected void updateItem(Boolean selected, boolean empty) {
                super.updateItem(selected, empty);
                if (empty || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    ProfileWrapper wrapper = getTableRow().getItem();
                    checkBox.setSelected(wrapper.isSelected());
                    setGraphic(checkBox);
                }
            }
        });

        // Центрируем чекбоксы
        selectColumn.setStyle("-fx-alignment: CENTER;");
    }

    private void setupDataColumns() {
        articleColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getProfile().getArticle()));
        lengthColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getProfile().getLength()));
        quantityColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getProfile().getQuantity()));
        volumeColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getProfile().getVolume()));
        colorColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getProfile().getColor()));
        cellColumn.setCellValueFactory(cellData -> {
            Long cellId = cellData.getValue().getProfile().getCellId();
            return new SimpleObjectProperty<>(findCellNameById(cellId));
        });
    }

    private void setupActionsColumn() {
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button moveButton = new Button("Переместить");
            private final Button removeButton = new Button("Выдать");

            {
                setupActionButtons();
            }

            private void setupActionButtons() {
                moveButton.getStyleClass().add("table-button");
                removeButton.getStyleClass().add("table-button");

                moveButton.setOnAction(event -> handleProfileAction(getTableView().getItems().get(getIndex()).getProfile(), "move"));
                removeButton.setOnAction(event -> handleProfileAction(getTableView().getItems().get(getIndex()).getProfile(), "remove"));
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    HBox buttons = new HBox(5, removeButton, moveButton);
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
                        tableStatusLabel.setText("Выбран профиль: " + newSelection.getProfile().getArticle());
                    } else {
                        updateTableStatusLabel();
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
        List<Profile> selectedProfiles = getSelectedProfiles();
        if (selectedProfiles.isEmpty()) {
            showNoProfileSelectedWarning("выдачи");
        } else if (selectedProfiles.size() == 1) {
            // Одиночная операция
            Profile currentProfile = getCurrentProfile(selectedProfiles.get(0).getId());
            if (currentProfile != null) {
                showRemoveProfileDialog(currentProfile);
            } else {
                showError("Ошибка", "Выбранный профиль не найден");
            }
        } else {
            // Множественная операция
            showBulkRemoveProfileDialog(selectedProfiles);
        }
    }

    @FXML
    private void handleMoveProfile() {
        logger.debug("Move profile action triggered");
        List<Profile> selectedProfiles = getSelectedProfiles();
        if (selectedProfiles.isEmpty()) {
            showNoProfileSelectedWarning("перемещения");
        } else if (selectedProfiles.size() == 1) {
            // Одиночная операция
            Profile currentProfile = getCurrentProfile(selectedProfiles.get(0).getId());
            if (currentProfile != null) {
                showMoveProfileDialog(currentProfile);
            } else {
                showError("Ошибка", "Выбранный профиль не найден");
            }
        } else {
            // Множественная операция
            showBulkMoveProfileDialog(selectedProfiles);
        }
    }

    @FXML
    private void handleRefresh() {
        logger.debug("Refresh action triggered");
        loadInitialData();
    }

    /**
     * Обработчик поиска - теперь с учетом фильтра по ячейке
     */
    @FXML
    private void handleSearch() {
        String searchText = searchField.getText().trim();

        if (searchText.isEmpty()) {
            // Если поле поиска пустое, но выбран фильтр по ячейке
            if (selectedCellFilter != null) {
                filterByCellOnly();
            } else {
                showWarning("Поиск", "Введите текст для поиска или выберите ячейку");
            }
            return;
        }

        // Выполняем поиск с фильтрами
        applyFilters();
    }

    @FXML
    private void handleResetSearch() {
        searchField.clear();

        // Сбрасываем фильтр по ячейке
        if (cellFilterComboBox != null) {
            cellFilterComboBox.getSelectionModel().select(0);
            selectedCellFilter = null;
        }

        // Загружаем все данные
        loadInitialData();

        updateStatus("Фильтры сброшены, показаны все профили", "success");
    }

    /**
     * Обновляет список ячеек в фильтре после операций с ячейками
     */
    private void updateCellFilterAfterCellOperations() {
        new Thread(() -> {
            try {
                List<StorageCell> updatedCells = warehouseService.getAllStorageCells();

                Platform.runLater(() -> {
                    storageCells = updatedCells;
                    initializeCellFilterComboBox();
                    updateCellNameCache();

                    // Если выбранная ячейка была удалена, сбрасываем фильтр
                    if (selectedCellFilter != null) {
                        boolean cellStillExists = updatedCells.stream()
                                .anyMatch(cell -> cell.getId().equals(selectedCellFilter.getId()));

                        if (!cellStillExists) {
                            cellFilterComboBox.getSelectionModel().select(0);
                            selectedCellFilter = null;
                            updateStatus("Выбранная ячейка была удалена, фильтр сброшен", "warning");
                        }
                    }
                });

            } catch (Exception e) {
                logger.error("Error updating cell filter after operations", e);
            }
        }).start();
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

    private void searchByCellName(String cellName) {
        try {
            // Найти ячейку по имени
            Optional<StorageCell> cellOpt = warehouseService
                    .findStorageCellByName(cellName);

            if (cellOpt.isPresent()) {
                List<Profile> profiles = warehouseService
                        .getProfilesInCell(cellOpt.get().getId());
                safeUpdateProfilesList(profiles);
                updateStatus("Найдено профилей в ячейке '" +
                        cellName + "': " + profiles.size(), "success");
            } else {
                showWarning("Ячейка не найдена",
                        "Ячейка с названием '" + cellName + "' не существует");
            }
        } catch (Exception e) {
            logger.error("Error searching by cell", e);
            updateStatus("Ошибка поиска по ячейке", "error");
        }
    }

    // === ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ДЛЯ UI ===

    private Profile getSelectedProfile() {
        ProfileWrapper wrapper = profilesTable.getSelectionModel().getSelectedItem();
        return wrapper != null ? wrapper.getProfile() : null;
    }

    private void showNoProfileSelectedWarning(String action) {
        showWarning("Выберите профиль", "Пожалуйста, выберите профиль для " + action);
    }

    private void handleProfileAction(Profile profile, String action) {
        switch (action) {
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
                    initializeCellFilterComboBox();
                    updateStatus("Данные загружены успешно", "success");
                    updateTableStatusLabel();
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

    private void updateTableStatusLabel() {
        int selectedCount = getSelectedProfiles().size();
        if (selectedCount > 0) {
            tableStatusLabel.setText("Загружено профилей: " + wrappedProfilesData.size() + " | Выбрано: " + selectedCount);
        } else {
            tableStatusLabel.setText("Загружено профилей: " + wrappedProfilesData.size());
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

    // === МЕТОДЫ ДЛЯ РАБОТЫ С ВЫБРАННЫМИ ПРОФИЛЯМИ ===

    /**
     * Получение списка выбранных профилей
     */
    private List<Profile> getSelectedProfiles() {
        return wrappedProfilesData.stream()
                .filter(ProfileWrapper::isSelected)
                .map(ProfileWrapper::getProfile)
                .collect(Collectors.toList());
    }

    /**
     * Обновление состояния кнопок меню в зависимости от выбора
     */
    private void updateMenuButtonsState() {
        List<Profile> selectedProfiles = getSelectedProfiles();
        updateTableStatusLabel();
        logger.debug("Selected profiles: {}", selectedProfiles.size());
    }

    /**
     * Выполняет массовую операцию выдачи с транзакционной безопасностью
     */
    private void performBulkRemoveOperation(ConcurrentHashMap<Long, Integer> profileQuantities) {
        updateStatus("Массовая выдача...", "warning");

        new Thread(() -> {
            try {
                // Выполняем транзакционную операцию с переданными количествами
                WarehouseService.BulkOperationResult result =
                        warehouseService.bulkRemoveProfiles(profileQuantities);

                Platform.runLater(() -> {
                    loadInitialData(); // Обновляем данные

                    if (result.isCompleteSuccess()) {
                        showInfo("Успех", "Успешно выдано " + result.getSuccessCount() + " профилей");
                        updateStatus("Массовая выдача завершена", "success");
                    } else {
                        StringBuilder message = new StringBuilder();
                        message.append("Выдано профилей: ").append(result.getSuccessCount())
                                .append("\nОшибок: ").append(result.getErrorCount());

                        if (!result.getErrors().isEmpty()) {
                            message.append("\n\nОшибки:\n");
                            for (String error : result.getErrors()) {
                                message.append("• ").append(error).append("\n");
                            }
                        }

                        showWarning("Частичный успех", message.toString());
                        updateStatus("Массовая выдача завершена с ошибками", "warning");
                    }
                });

            } catch (Exception e) {
                logger.error("Error in bulk remove operation", e);
                Platform.runLater(() -> {
                    showError("Ошибка массовой выдачи", e.getMessage());
                    updateStatus("Ошибка массовой выдачи", "error");
                });
            }
        }).start();
    }

    /**
     * Выполняет массовую операцию перемещения с транзакционной безопасностью
     */
    private void performBulkMoveOperation(List<Long> profileIds, Long targetCellId) {
        updateStatus("Массовое перемещение...", "warning");

        new Thread(() -> {
            try {
                // Выполняем транзакционную операцию
                WarehouseService.BulkOperationResult result =
                        warehouseService.bulkMoveProfiles(profileIds, targetCellId);

                Platform.runLater(() -> {
                    loadInitialData(); // Обновляем данные

                    if (result.isCompleteSuccess()) {
                        showInfo("Успех", "Успешно перемещено " + result.getSuccessCount() + " профилей");
                        updateStatus("Массовое перемещение завершено", "success");
                    } else {
                        StringBuilder message = new StringBuilder();
                        message.append("Перемещено профилей: ").append(result.getSuccessCount())
                                .append("\nОшибок: ").append(result.getErrorCount());

                        if (!result.getErrors().isEmpty()) {
                            message.append("\n\nОшибки:\n");
                            for (String error : result.getErrors()) {
                                message.append("• ").append(error).append("\n");
                            }
                        }

                        showWarning("Частичный успех", message.toString());
                        updateStatus("Массовое перемещение завершено с ошибками", "warning");
                    }
                });

            } catch (Exception e) {
                logger.error("Error in bulk move operation", e);
                Platform.runLater(() -> {
                    showError("Ошибка массового перемещения", e.getMessage());
                    updateStatus("Ошибка массового перемещения", "error");
                });
            }
        }).start();
    }

    // === ПОТОКОБЕЗОПАСНЫЕ ОПЕРАЦИИ ===

    private void safeUpdateProfilesList(List<Profile> newProfiles) {
        if (Platform.isFxApplicationThread()) {
            synchronized (wrappedProfilesData) {
                updateWrappedProfiles(newProfiles);
            }
        } else {
            Platform.runLater(() -> {
                synchronized (wrappedProfilesData) {
                    updateWrappedProfiles(newProfiles);
                }
            });
        }
    }

    /**
     * Обновление обернутых профилей с сохранением состояния выбора
     */
    private void updateWrappedProfiles(List<Profile> newProfiles) {
        // Сохраняем текущее состояние выбора
        Map<Long, Boolean> selectionState = new ConcurrentHashMap<>();
        for (ProfileWrapper wrapper : wrappedProfilesData) {
            selectionState.put(wrapper.getProfile().getId(), wrapper.isSelected());
        }

        // Очищаем и обновляем данные
        wrappedProfilesData.clear();
        profileWrapperMap.clear();

        for (Profile profile : newProfiles) {
            ProfileWrapper wrapper = new ProfileWrapper(profile);
            // Восстанавливаем состояние выбора если профиль уже был выбран
            Boolean wasSelected = selectionState.get(profile.getId());
            if (wasSelected != null) {
                wrapper.setSelected(wasSelected);
            }
            wrappedProfilesData.add(wrapper);
            profileWrapperMap.put(profile.getId(), wrapper);
        }

        updateMenuButtonsState();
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
        okButton.setText("ОК");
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

                        // ОБНОВЛЯЕМ ФИЛЬТР ПО ЯЧЕЙКАМ
                        updateCellFilterAfterCellOperations();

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

    /**
     * Инициализация выпадающего списка для фильтрации по ячейкам
     */
    private void initializeCellFilterComboBox() {
        try {
            // Очищаем текущий список
            cellFilterComboBox.getItems().clear();

            // Добавляем пустой элемент для отображения всех ячеек
            cellFilterComboBox.getItems().add(null);

            // Добавляем все ячейки
            if (storageCells != null) {
                cellFilterComboBox.getItems().addAll(storageCells);
            }

            // Устанавливаем кастомный формат отображения
            cellFilterComboBox.setCellFactory(lv -> new ListCell<StorageCell>() {
                @Override
                protected void updateItem(StorageCell cell, boolean empty) {
                    super.updateItem(cell, empty);
                    setText(empty || cell == null ? "Все ячейки" : cell.getName());
                }
            });

            cellFilterComboBox.setButtonCell(new ListCell<StorageCell>() {
                @Override
                protected void updateItem(StorageCell cell, boolean empty) {
                    super.updateItem(cell, empty);
                    setText(empty || cell == null ? "Все ячейки" : cell.getName());
                }
            });

            // Выбираем пустой элемент по умолчанию
            cellFilterComboBox.getSelectionModel().select(0);
            selectedCellFilter = null;

            logger.debug("Cell filter ComboBox initialized with {} cells",
                    storageCells != null ? storageCells.size() : 0);

        } catch (Exception e) {
            logger.error("Error initializing cell filter ComboBox", e);
        }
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

                    // ОБНОВЛЯЕМ ФИЛЬТР ПО ЯЧЕЙКАМ
                    initializeCellFilterComboBox();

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
            // ПОЛУЧАЕМ АКТУАЛЬНЫЙ ПРОФИЛЬ ИЗ ТАБЛИЦЫ
            Profile currentProfile = getCurrentProfile(profile.getId());
            if (currentProfile == null) {
                showError("Ошибка", "Профиль не найден в таблице");
                return;
            }

            RemoveProfileDialog dialog = new RemoveProfileDialog(currentProfile);
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                int quantityToRemove = dialog.getQuantityToRemove();

                // ВЫПОЛНЯЕМ ОПЕРАЦИЮ ВЫДАЧИ
                new Thread(() -> {
                    try {
                        Profile updatedProfile = warehouseService.removeProfile(currentProfile.getId(), quantityToRemove);

                        Platform.runLater(() -> {
                            if (updatedProfile != null) {
                                // Обновляем данные в таблице
                                loadInitialData();
                                showInfo("Успех", "Выдано " + quantityToRemove + " шт профиля '" + currentProfile.getArticle() + "'");
                            } else {
                                // Профиль полностью выдан и удален
                                loadInitialData();
                                showInfo("Успех", "Профиль '" + currentProfile.getArticle() + "' полностью выдан");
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

    /**
     * Получает актуальный профиль из таблицы по ID
     */
    private Profile getCurrentProfile(Long profileId) {
        ProfileWrapper wrapper = profileWrapperMap.get(profileId);
        return wrapper != null ? wrapper.getProfile() : null;
    }

    private void showMoveProfileDialog(Profile profile) {
        try {
            // ПОЛУЧАЕМ АКТУАЛЬНЫЙ ПРОФИЛЬ ИЗ ТАБЛИЦЫ
            Profile currentProfile = getCurrentProfile(profile.getId());
            if (currentProfile == null) {
                showError("Ошибка", "Профиль не найден в таблице");
                return;
            }

            MoveProfileDialog dialog = new MoveProfileDialog(currentProfile);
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

    /**
     * Показывает диалог массовой выдачи профилей
     */
    private void showBulkRemoveProfileDialog(List<Profile> selectedProfiles) {
        try {
            BulkRemoveProfileDialog dialog = new BulkRemoveProfileDialog(selectedProfiles);
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                // ПОЛУЧАЕМ ВЫБРАННЫЕ КОЛИЧЕСТВА ИЗ ДИАЛОГА
                ConcurrentHashMap<Long, Integer> removeQuantities = dialog.getRemoveQuantities();

                if (removeQuantities.isEmpty()) {
                    showWarning("Предупреждение", "Не выбрано количество для выдачи");
                    return;
                }

                // Выполняем массовую выдачу с выбранными количествами
                performBulkRemoveOperation(removeQuantities);
            }

        } catch (Exception e) {
            logger.error("Error in bulk remove profile dialog", e);
            showError("Ошибка", "Не удалось выполнить массовую выдачу: " + e.getMessage());
        }
    }

    /**
     * Показывает диалог массового перемещения профилей
     */
    private void showBulkMoveProfileDialog(List<Profile> selectedProfiles) {
        try {
            BulkMoveProfileDialog dialog = new BulkMoveProfileDialog(selectedProfiles);
            boolean result = dialog.showDialog(primaryStage);

            if (result) {
                // Получаем данные из диалога
                List<Long> profileIds = dialog.getProfileIds();
                Long targetCellId = dialog.getTargetCellId();

                // Выполняем массовое перемещение
                performBulkMoveOperation(profileIds, targetCellId);
            }

        } catch (Exception e) {
            logger.error("Error in bulk move profile dialog", e);
            showError("Ошибка", "Не удалось выполнить массовое перемещение: " + e.getMessage());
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

    /**
     * Обработчик выбора ячейки для фильтрации
     */
    @FXML
    private void handleCellFilter() {
        StorageCell selectedCell = cellFilterComboBox.getSelectionModel().getSelectedItem();
        selectedCellFilter = selectedCell;

        // Автоматически применяем фильтр при выборе ячейки
        applyFilters();
    }

    /**
     * Применяет все активные фильтры (поиск по артикулу + фильтр по ячейке)
     */
    private void applyFilters() {
        String searchText = searchField.getText().trim();

        if (!searchText.isEmpty()) {
            // Если есть текст поиска, выполняем поиск с фильтром по ячейке
            performSearchWithFilters(searchText);
        } else if (selectedCellFilter != null) {
            // Если выбран фильтр по ячейке, но нет текста поиска
            filterByCellOnly();
        } else {
            // Если нет фильтров, показываем все профили
            loadInitialData();
        }
    }

    /**
     * Выполняет поиск с учетом фильтра по ячейке
     */
    private void performSearchWithFilters(String searchText) {
        updateStatus("Поиск с фильтрами...", "warning");

        new Thread(() -> {
            try {
                List<Profile> foundProfiles;

                if (selectedCellFilter != null) {
                    // Поиск по артикулу + фильтр по ячейке
                    foundProfiles = warehouseService.searchProfilesByArticle(searchText).stream()
                            .filter(profile -> profile.getCellId().equals(selectedCellFilter.getId()))
                            .collect(Collectors.toList());
                } else {
                    // Только поиск по артикулу
                    foundProfiles = warehouseService.searchProfilesByArticle(searchText);
                }

                Platform.runLater(() -> {
                    safeUpdateProfilesList(foundProfiles);

                    String statusMessage;
                    if (selectedCellFilter != null) {
                        statusMessage = String.format("Найдено %d профилей по запросу '%s' в ячейке '%s'",
                                foundProfiles.size(), searchText, selectedCellFilter.getName());
                    } else {
                        statusMessage = "Найдено профилей: " + foundProfiles.size();
                    }

                    updateStatus(statusMessage, "success");
                    tableStatusLabel.setText("Результаты поиска: " + foundProfiles.size() + " профилей");
                });

            } catch (Exception e) {
                logger.error("Error during search with filters", e);
                Platform.runLater(() -> {
                    updateStatus("Ошибка поиска", "error");
                    showError("Ошибка поиска", "Не удалось выполнить поиск: " + e.getMessage());
                });
            }
        }).start();
    }

    /**
     * Фильтрует профили только по выбранной ячейке
     */
    private void filterByCellOnly() {
        updateStatus("Фильтрация по ячейке...", "warning");

        new Thread(() -> {
            try {
                List<Profile> profilesInCell = warehouseService.getProfilesInCell(selectedCellFilter.getId());

                Platform.runLater(() -> {
                    safeUpdateProfilesList(profilesInCell);

                    String statusMessage = String.format("Профилей в ячейке '%s': %d",
                            selectedCellFilter.getName(), profilesInCell.size());

                    updateStatus(statusMessage, "success");
                    tableStatusLabel.setText(statusMessage);
                });

            } catch (Exception e) {
                logger.error("Error filtering by cell", e);
                Platform.runLater(() -> {
                    updateStatus("Ошибка фильтрации", "error");
                    showError("Ошибка фильтрации", "Не удалось отфильтровать по ячейке: " + e.getMessage());
                });
            }
        }).start();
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