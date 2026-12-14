package lk.ijse;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lk.ijse.controller.PrimaryController;
import lk.ijse.model.LoginUser;

import java.io.IOException;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;

    @Override
    public void start(Stage stage) throws IOException {
        scene = new Scene(loadFXML("login"), 1360, 860);
        scene.getStylesheets().add(
                App.class.getResource("styles.css").toExternalForm());
        stage.setTitle("Nova Mobile Solutions");
        stage.setMinWidth(1120);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
    }

    public static boolean showDashboard(LoginUser user) {
        try {
            FXMLLoader loader = createLoader("primary");
            Parent dashboard = loader.load();
            PrimaryController controller = loader.getController();
            controller.setCurrentUser(user);
            scene.setRoot(dashboard);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    public static void showLogin() throws IOException {
        scene.setRoot(loadFXML("login"));
    }

    private static Parent loadFXML(String fxml) throws IOException {
        return createLoader(fxml).load();
    }

    private static FXMLLoader createLoader(String fxml) {
        return new FXMLLoader(App.class.getResource("view/" + fxml + ".fxml"));
    }

    public static void main(String[] args) {
        launch();
    }

}
