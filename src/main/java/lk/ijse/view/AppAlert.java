package lk.ijse.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import lk.ijse.App;

/** Small styled app-owned popup for confirmations and feedback messages. */
public final class AppAlert {
    private AppAlert() { }

    public static void show(Window owner, String title, String message, String kind) {
        Stage stage = create(owner, title, message, kind, false);
        stage.centerOnScreen();
        stage.showAndWait();
    }

    public static boolean confirm(Window owner, String title, String message) {
        Stage stage = create(owner, title, message, "warning", true);
        final boolean[] accepted = {false};
        HBox buttons = (HBox) stage.getScene().lookup("#alertButtons");
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("button-secondary");
        cancel.setOnAction(event -> stage.close());
        Button proceed = new Button("Continue");
        proceed.getStyleClass().add("button-primary");
        proceed.setOnAction(event -> { accepted[0] = true; stage.close(); });
        buttons.getChildren().addAll(cancel, proceed);
        stage.sizeToScene();
        stage.centerOnScreen();
        stage.showAndWait();
        return accepted[0];
    }

    private static Stage create(Window owner, String title, String message, String kind, boolean confirmation) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) stage.initOwner(owner);
        stage.setTitle(title);
        Label mark = new Label("success".equals(kind) ? "✓" : "error".equals(kind) ? "!" : "i");
        mark.getStyleClass().addAll("alert-mark", "alert-mark-" + kind);
        Label heading = new Label(title);
        heading.getStyleClass().add("alert-heading");
        Label details = new Label(message);
        details.setWrapText(true);
        details.getStyleClass().add("alert-message");
        VBox text = new VBox(8, heading, details);
        HBox body = new HBox(14, mark, text);
        body.setAlignment(Pos.CENTER_LEFT);
        HBox buttons = new HBox(10);
        buttons.setId("alertButtons");
        buttons.setAlignment(Pos.CENTER_RIGHT);
        if (!confirmation) {
            Button ok = new Button("OK");
            ok.getStyleClass().add("button-primary");
            ok.setOnAction(event -> stage.close());
            buttons.getChildren().add(ok);
        }
        VBox content = new VBox(18, body, buttons);
        content.setPadding(new Insets(22));
        content.getStyleClass().add("app-alert");
        content.setPrefWidth(410);
        Scene scene = new Scene(content);
        scene.getStylesheets().add(App.class.getResource("styles.css").toExternalForm());
        stage.setScene(scene);
        stage.sizeToScene();
        stage.setResizable(false);
        return stage;
    }

}
