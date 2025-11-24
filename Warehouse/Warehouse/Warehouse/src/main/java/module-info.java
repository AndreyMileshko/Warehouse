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
    opens com.warehouse.repository to org.slf4j;
    opens com.warehouse.service to org.slf4j;
    opens com.warehouse.util to org.slf4j;

    exports com.warehouse;
    exports com.warehouse.view;
}