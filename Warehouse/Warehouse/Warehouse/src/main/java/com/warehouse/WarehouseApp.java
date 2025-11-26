package com.warehouse;

import com.warehouse.util.DatabaseConnection;
import com.warehouse.view.MainViewController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Главный класс JavaFX приложения для управления складом алюминиевых профилей.

 * ОСОБЕННОСТИ ЗАПУСКА:
 * - Проверяет подключение к общей БД при запуске
 * - Показывает информативное сообщение при проблемах с сетью
 * - Автоматически создает таблицы при первом запуске
 */
public class WarehouseApp extends Application {
    private static final Logger logger = LoggerFactory.getLogger(WarehouseApp.class);

    @Override
    public void start(Stage primaryStage) {
        try {
            logger.info("Starting Warehouse Management Application");

            // ПРОВЕРКА ПОДКЛЮЧЕНИЯ К БАЗЕ ДАННЫХ
            if (!DatabaseConnection.testConnection()) {
                showErrorAndExit(
                        "Ошибка подключения к базе данных",
                        """
                                Не удалось подключиться к общей базе данных.
                                
                                Возможные причины:
                                • Сетевой путь к базе данных недоступен
                                • Файл базы данных заблокирован другим пользователем
                                • Отсутствуют права доступа к сетевой папке
                                
                                Проверьте настройки сети и повторите попытку."""
                );
                return;
            }

            // ЗАГРУЗКА ГЛАВНОГО ОКНА
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/warehouse/view/main_view.fxml"));
            Parent root = loader.load();

            // ПОЛУЧАЕМ КОНТРОЛЛЕР ДЛЯ НАСТРОЙКИ
            MainViewController controller = loader.getController();
            controller.setPrimaryStage(primaryStage);

            // НАСТРОЙКА ГЛАВНОГО ОКНА
            primaryStage.setTitle("Склад алюминиевых профилей - Учетная система");
            primaryStage.setScene(new Scene(root, 1200, 800));
            primaryStage.setMinWidth(1000);
            primaryStage.setMinHeight(700);

            // НАСТРОЙКА ЗАКРЫТИЯ ПРИЛОЖЕНИЯ
            primaryStage.setOnCloseRequest(event -> {
                logger.info("Application closing...");
                DatabaseConnection.closeDataSource();
            });

            // ПОКАЗЫВАЕМ ОКНО
            primaryStage.show();
            logger.info("Main window displayed successfully");

        } catch (Exception e) {
            logger.error("Failed to start application", e);
            showErrorAndExit(
                    "Ошибка запуска приложения",
                    "Не удалось запустить приложение:\n" + e.getMessage()
            );
        }
    }

    /**
     * Показывает диалог ошибки и завершает приложение
     */
    private void showErrorAndExit(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText("Критическая ошибка");
        alert.setContentText(message);
        alert.showAndWait();
        System.exit(1);
    }

    public static void main(String[] args) {
        logger.info("Launching Warehouse Management Application");
        launch(args);
    }
}
