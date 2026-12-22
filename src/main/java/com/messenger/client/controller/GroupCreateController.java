
package com.messenger.client.controller;

import com.messenger.client.model.ChatResponse;
import com.messenger.client.model.UserResponse;
import com.messenger.client.service.ChatService;
import com.messenger.client.service.UserService;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

public class GroupCreateController {

    @FXML
    private TextField groupNameInput;

    @FXML
    private TextField searchInput;

    @FXML
    private Button searchButton;

    @FXML
    private Button createButton;

    @FXML
    private ListView<UserResponse> searchResults;

    @FXML
    private ListView<UserResponse> selectedList;

    @FXML
    private Label membersCount;

    private final UserService userService = new UserService();
    private final ChatService chatService = new ChatService();

    private final ObservableList<UserResponse> selectedItems =
            FXCollections.observableArrayList();

    private final List<UserResponse> selectedUsers = new ArrayList<>();

    private ChatResponse createdChat;

    public ChatResponse getCreatedChat() {
        return createdChat;
    }

    @FXML
    public void initialize() {

        selectedList.setItems(selectedItems);

        searchResults.setPlaceholder(
                new Label("Найди пользователей для своей группы")
        );

        selectedList.setPlaceholder(
                new Label("Пока никто не добавлен")
        );

        selectedItems.addListener(
                (javafx.collections.ListChangeListener<UserResponse>) change ->
                        membersCount.setText(
                                "Выбрано участников: " + selectedItems.size()
                        )
        );

        searchButton.setOnAction(event -> searchUsers());
        searchInput.setOnAction(event -> searchUsers());

        createButton.setOnAction(event -> createGroup());

        setupSearchResults();
        setupSelectedUsers();
    }

    private void setupSearchResults() {

        searchResults.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(UserResponse user, boolean empty) {
                super.updateItem(user, empty);

                if (empty || user == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                String username = user.getUsername() == null
                        ? "?"
                        : user.getUsername();

                Label avatar = createAvatar(username, 38, "#315b91");

                Label name = new Label(username);
                name.setStyle(
                        "-fx-text-fill: white;" +
                                "-fx-font-size: 13;" +
                                "-fx-font-weight: bold;"
                );

                Region spacer = new Region();
                HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

                Button addButton = new Button("+ Добавить");

                boolean alreadyAdded = selectedUsers.stream()
                        .anyMatch(existing ->
                                existing.getId().equals(user.getId())
                        );

                addButton.setDisable(alreadyAdded);

                if (alreadyAdded) {
                    addButton.setText("Добавлен");
                }

                addButton.setOnAction(event -> {

                    boolean exists = selectedUsers.stream()
                            .anyMatch(existing ->
                                    existing.getId().equals(user.getId())
                            );

                    if (!exists) {
                        selectedUsers.add(user);
                        selectedItems.add(user);
                        searchResults.refresh();
                    }
                });

                HBox row = new HBox(
                        11, avatar, name, spacer, addButton
                );

                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(7, 9, 7, 9));

                setGraphic(row);
                setText(null);
            }
        });
    }

    private void setupSelectedUsers() {

        selectedList.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(UserResponse user, boolean empty) {
                super.updateItem(user, empty);

                if (empty || user == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                String username = user.getUsername() == null
                        ? "?"
                        : user.getUsername();

                Label avatar = createAvatar(username, 34, "#285b52");

                Label name = new Label(username);
                name.setStyle(
                        "-fx-text-fill: white;" +
                                "-fx-font-weight: bold;"
                );

                Region spacer = new Region();
                HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

                Button removeButton = new Button("✕");

                removeButton.setOnAction(event -> {
                    selectedUsers.removeIf(existing ->
                            existing.getId().equals(user.getId())
                    );

                    selectedItems.remove(user);
                    searchResults.refresh();
                });

                HBox row = new HBox(
                        10, avatar, name, spacer, removeButton
                );

                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(6, 9, 6, 9));

                setGraphic(row);
                setText(null);
            }
        });
    }

    private Label createAvatar(
            String username,
            double size,
            String background
    ) {

        String letter = username.isEmpty()
                ? "?"
                : username.substring(0, 1).toUpperCase();

        Label avatar = new Label(letter);

        avatar.setMinSize(size, size);
        avatar.setMaxSize(size, size);
        avatar.setAlignment(Pos.CENTER);

        avatar.setStyle(
                "-fx-background-color: " + background + ";" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-background-radius: 50%;"
        );

        return avatar;
    }

    private void searchUsers() {

        String query = searchInput.getText().trim();

        if (query.isEmpty()) {
            return;
        }

        searchButton.setDisable(true);
        searchButton.setText("Поиск...");

        Task<List<UserResponse>> task = new Task<>() {

            @Override
            protected List<UserResponse> call() throws Exception {
                return userService.searchUsers(query);
            }
        };

        task.setOnSucceeded(event -> {

            searchResults.getItems().setAll(task.getValue());
            searchResults.refresh();

            searchButton.setDisable(false);
            searchButton.setText("Найти");
        });

        task.setOnFailed(event -> {

            searchButton.setDisable(false);
            searchButton.setText("Найти");

            showError(
                    "Ошибка поиска: "
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void createGroup() {

        String groupName = groupNameInput.getText().trim();

        if (groupName.isEmpty()) {
            showError("Введите название группы.");
            return;
        }

        List<Long> memberIds = selectedUsers.stream()
                .map(UserResponse::getId)
                .toList();

        createButton.setDisable(true);
        createButton.setText("Создание...");

        Task<ChatResponse> task = new Task<>() {

            @Override
            protected ChatResponse call() throws Exception {
                return chatService.createGroupChat(
                        groupName,
                        memberIds
                );
            }
        };

        task.setOnSucceeded(event -> {

            createdChat = task.getValue();

            Stage stage = (Stage) createButton.getScene().getWindow();
            stage.close();
        });

        task.setOnFailed(event -> {

            createButton.setDisable(false);
            createButton.setText("Создать группу");

            showError(
                    "Не удалось создать группу: "
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String message) {

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
