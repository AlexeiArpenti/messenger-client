
package com.messenger.client.controller;

import com.messenger.client.model.AuthResponse;
import com.messenger.client.service.AuthService;
import com.messenger.client.service.SessionManager;
import javafx.stage.StageStyle;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.fxml.Initializable;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;

import java.io.IOException;

public class AuthController {

    private static final int LEFT = 1;
    private static final int RIGHT = 2;
    private static final int TOP = 4;
    private static final int BOTTOM = 8;

    private boolean resizing;
    private int resizeEdges;

    private double startMouseX;
    private double startMouseY;

    private double startStageX;
    private double startStageY;
    private double startWidth;
    private double startHeight;

    @FXML
    private HBox windowBar;

    @FXML
    private VBox authCard;

    private double xOffset;
    private double yOffset;

    @FXML
    private TextField usernameField;

    @FXML
    private TextField emailField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private VBox emailBox;

    @FXML
    private VBox confirmPasswordBox;

    @FXML
    private Label titleLabel;

    @FXML
    private Label subtitleLabel;

    @FXML
    private Label errorLabel;

    @FXML
    private Button loginButton;

    @FXML
    private Button switchModeButton;

    private final AuthService authService = new AuthService();

    private boolean registrationMode = false;

    @FXML
    private void handleLogin() {

        if (registrationMode) {
            handleRegistration();
        } else {
            handleAuthentication();
        }
    }

    @FXML
    public void initialize() {

        windowBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });

        windowBar.setOnMouseDragged(event -> {
            Stage stage = (Stage) windowBar.getScene().getWindow();

            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);
        });

        windowBar.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                installResizeHandlers(newScene);
            }
        });
    }

    private void installResizeHandlers(Scene scene) {

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            if (resizing) return;

            int edges = getResizeEdges(event, scene);
            scene.setCursor(getResizeCursor(edges));
        });

        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {

            resizeEdges = getResizeEdges(event, scene);

            if (resizeEdges == 0) return;

            Stage stage = (Stage) windowBar.getScene().getWindow();

            resizing = true;

            startMouseX = event.getScreenX();
            startMouseY = event.getScreenY();

            startStageX = stage.getX();
            startStageY = stage.getY();

            startWidth = stage.getWidth();
            startHeight = stage.getHeight();

            event.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {

            if (!resizing) return;

            Stage stage = (Stage) windowBar.getScene().getWindow();

            double dx = event.getScreenX() - startMouseX;
            double dy = event.getScreenY() - startMouseY;

            double newWidth = startWidth;
            double newHeight = startHeight;
            double newX = startStageX;
            double newY = startStageY;

            if ((resizeEdges & RIGHT) != 0) {
                newWidth = Math.max(stage.getMinWidth(), startWidth + dx);
            }

            if ((resizeEdges & BOTTOM) != 0) {
                newHeight = Math.max(stage.getMinHeight(), startHeight + dy);
            }

            if ((resizeEdges & LEFT) != 0) {
                newWidth = Math.max(stage.getMinWidth(), startWidth - dx);
                newX = startStageX + startWidth - newWidth;
            }

            if ((resizeEdges & TOP) != 0) {
                newHeight = Math.max(stage.getMinHeight(), startHeight - dy);
                newY = startStageY + startHeight - newHeight;
            }

            stage.setX(newX);
            stage.setY(newY);
            stage.setWidth(newWidth);
            stage.setHeight(newHeight);

            event.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            resizing = false;
            resizeEdges = 0;
            scene.setCursor(Cursor.DEFAULT);
        });
    }

    private int getResizeEdges(MouseEvent event, Scene scene) {

        double x = event.getSceneX();
        double y = event.getSceneY();

        int edges = 0;
        double margin = 8;

        if (x <= margin) edges |= LEFT;
        if (x >= scene.getWidth() - margin) edges |= RIGHT;
        if (y <= margin) edges |= TOP;
        if (y >= scene.getHeight() - margin) edges |= BOTTOM;

        return edges;
    }

    private Cursor getResizeCursor(int edges) {

        return switch (edges) {
            case LEFT, RIGHT -> Cursor.H_RESIZE;
            case TOP, BOTTOM -> Cursor.V_RESIZE;

            case TOP | LEFT -> Cursor.NW_RESIZE;
            case BOTTOM | RIGHT -> Cursor.SE_RESIZE;

            case TOP | RIGHT -> Cursor.NE_RESIZE;
            case BOTTOM | LEFT -> Cursor.SW_RESIZE;

            default -> Cursor.DEFAULT;
        };
    }


    @FXML
    private void handleMinimize() {
        Stage stage = (Stage) windowBar.getScene().getWindow();
        stage.setIconified(true);
    }

    @FXML
    private void handleClose() {
        Stage stage = (Stage) windowBar.getScene().getWindow();
        stage.close();
    }

    private void handleAuthentication() {

        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        errorLabel.setText("");

        if (username.isEmpty() || password.isEmpty()) {
            showError("Заполните все поля");
            return;
        }

        setBusy(true, "Выполняется вход...");

        Task<AuthResponse> task = new Task<>() {

            @Override
            protected AuthResponse call() throws Exception {
                return authService.login(username, password);
            }
        };

        task.setOnSucceeded(event -> {

            AuthResponse response = task.getValue();

            if (response.getToken() == null
                    || response.getToken().isBlank()) {

                showError("Сервер не вернул токен авторизации");
                setBusy(false, "Войти");
                return;
            }

            SessionManager.saveSession(
                    response.getToken(),
                    username
            );

            openMainWindow();
        });

        task.setOnFailed(event -> {

            Throwable exception = task.getException();

            showError(exception.getMessage() != null
                    ? exception.getMessage()
                    : "Не удалось подключиться к серверу");

            setBusy(false, "Войти");
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // РЕГИСТРАЦИЯ
    // ==============================

    private void handleRegistration() {

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        errorLabel.setText("");

        if (username.isEmpty()
                || email.isEmpty()
                || password.isEmpty()
                || confirmPassword.isEmpty()) {

            showError("Заполните все поля");
            return;
        }

        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            showError("Введите корректный email");
            return;
        }

        if (password.length() < 6) {
            showError("Пароль должен содержать минимум 6 символов");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showError("Пароли не совпадают");
            return;
        }

        setBusy(true, "Создание аккаунта...");

        Task<Void> task = new Task<>() {

            @Override
            protected Void call() throws Exception {

                authService.register(
                        username,
                        email,
                        password
                );

                return null;
            }
        };

        task.setOnSucceeded(event -> {

            String registeredUsername = username;

            setBusy(false, "Создать аккаунт");

            openRegistration();

            usernameField.setText(registeredUsername);

            showSuccess(
                    "Аккаунт успешно создан! Теперь войдите."
            );

            passwordField.clear();
            confirmPasswordField.clear();
        });

        task.setOnFailed(event -> {

            Throwable exception = task.getException();

            showError(exception.getMessage() != null
                    ? exception.getMessage()
                    : "Не удалось создать аккаунт");

            setBusy(false, "Создать аккаунт");
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // ПЕРЕКЛЮЧЕНИЕ РЕЖИМОВ
    // ==============================

    @FXML
    private void openRegistration() {

        registrationMode = !registrationMode;

        errorLabel.setText("");
        errorLabel.getStyleClass().remove("success-label");

        emailBox.setVisible(registrationMode);
        emailBox.setManaged(registrationMode);

        confirmPasswordBox.setVisible(registrationMode);
        confirmPasswordBox.setManaged(registrationMode);

        if (registrationMode) {

            titleLabel.setText("Создание аккаунта");
            subtitleLabel.setText("Присоединяйтесь к ACS Messenger");

            loginButton.setText("Зарегистрироваться");
            switchModeButton.setText("Уже есть аккаунт? Войти");

        } else {

            titleLabel.setText("ACS Messenger");
            subtitleLabel.setText("Общайтесь без границ");

            loginButton.setText("Войти");
            switchModeButton.setText("Создать аккаунт");

            emailField.clear();
            confirmPasswordField.clear();
        }

        if (registrationMode) {
            if (!authCard.getStyleClass().contains("registration-mode")) {
                authCard.getStyleClass().add("registration-mode");
            }
        } else {
            authCard.getStyleClass().remove("registration-mode");
        }
    }

    // ==============================
    // ОТКРЫТИЕ ГЛАВНОГО ОКНА
    // ==============================


    private void openMainWindow() {

        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/main-view.fxml")
            );

            Parent root = loader.load();

            Scene scene = new Scene(root, 1100, 700);

            scene.getStylesheets().addAll(
                    getClass().getResource("/css/common.css").toExternalForm(),
                    getClass().getResource("/css/main.css").toExternalForm(),
                    getClass().getResource("/css/messages.css").toExternalForm(),
                    getClass().getResource("/css/window-chrome.css").toExternalForm(),
                    getClass().getResource("/css/auth.css").toExternalForm()
            );

            Stage loginStage = (Stage) loginButton.getScene().getWindow();

            Stage mainStage = new Stage();
            mainStage.initStyle(StageStyle.UNDECORATED);
            mainStage.setTitle("ACS Messenger");
            mainStage.setScene(scene);

            mainStage.setMinWidth(850);
            mainStage.setMinHeight(550);

            mainStage.setWidth(1100);
            mainStage.setHeight(700);

            mainStage.centerOnScreen();
            mainStage.show();

            loginStage.close();

        } catch (IOException exception) {

            showError("Не удалось открыть главное окно");

            setBusy(false, "Войти");

            exception.printStackTrace();
        }
    }


    // ==============================
    // ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ
    // ==============================

    private void setBusy(boolean busy, String buttonText) {

        loginButton.setDisable(busy);
        switchModeButton.setDisable(busy);

        loginButton.setText(buttonText);
    }

    private void showError(String message) {

        errorLabel.getStyleClass().remove("success-label");
        errorLabel.setText(message);
    }

    private void showSuccess(String message) {

        if (!errorLabel.getStyleClass().contains("success-label")) {
            errorLabel.getStyleClass().add("success-label");
        }

        errorLabel.setText(message);
    }
}
