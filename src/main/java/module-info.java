module lk.ijse {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;
    requires jakarta.mail;
    requires jasperreports;

    opens lk.ijse to javafx.fxml;
    opens lk.ijse.controller to javafx.fxml;
    exports lk.ijse.view;
    exports lk.ijse;
}
