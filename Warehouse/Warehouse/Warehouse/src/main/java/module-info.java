module com.warehouse {
        requires javafx.controls;
        requires javafx.fxml;
        requires java.sql;
        requires org.slf4j;
        requires com.zaxxer.hikari;
        requires ch.qos.logback.classic;

        opens com.warehouse to javafx.fxml;
        opens com.warehouse.view to javafx.fxml;
        opens com.warehouse.view.dialogs to javafx.fxml;
        opens com.warehouse.model to javafx.base;

        exports com.warehouse;
        exports com.warehouse.view;

        // УДАЛЯЕМ лишние opens директивы для SLF4J
        // opens com.warehouse.repository to org.slf4j; - УДАЛИТЬ
        // opens com.warehouse.service to org.slf4j; - УДАЛИТЬ
        // opens com.warehouse.util to org.slf4j; - УДАЛИТЬ
        }