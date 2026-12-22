
package com.messenger.client.controller;
import javafx.fxml.FXMLLoader;
import javafx.stage.Modality;
import javafx.event.ActionEvent;
import com.messenger.client.model.ChatMemberResponse;
import javafx.geometry.Insets;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.Priority;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import java.util.Map;
import java.util.HashMap;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Alert;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.format.DateTimeFormatter;
import com.messenger.client.model.ChatResponse;
import com.messenger.client.model.MessageResponse;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Set;
import com.messenger.client.service.ChatService;
import com.messenger.client.service.MessageService;
import com.messenger.client.service.SessionManager;
import com.messenger.client.service.WebSocketService;
import com.messenger.client.model.UserResponse;
import com.messenger.client.service.UserService;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import com.messenger.client.model.AttachmentResponse;
import com.messenger.client.service.AttachmentService;
import javafx.stage.FileChooser;
import java.io.File;
import java.nio.file.Path;


public class MainController {


// =====================================
// УПРАВЛЕНИЕ ОКНОМ
// =====================================

    private double windowDragOffsetX;
    private double windowDragOffsetY;

    @FXML
    private void handleWindowPressed(MouseEvent event) {
        Stage stage = (Stage) windowBar.getScene().getWindow();

        if (stage.isMaximized()) {
            return;
        }

        windowDragOffsetX = event.getScreenX() - stage.getX();
        windowDragOffsetY = event.getScreenY() - stage.getY();
    }

    @FXML
    private void handleWindowDragged(MouseEvent event) {
        Stage stage = (Stage) windowBar.getScene().getWindow();

        if (stage.isMaximized()) {
            return;
        }

        stage.setX(event.getScreenX() - windowDragOffsetX);
        stage.setY(event.getScreenY() - windowDragOffsetY);
    }

    @FXML
    private void handleWindowDoubleClick(MouseEvent event) {
        if (event.getClickCount() == 2
                && !(event.getTarget() instanceof Button)) {
            toggleMaximizeWindow();
        }
    }

    @FXML
    private void handleMinimizeWindow() {
        Stage stage = (Stage) windowBar.getScene().getWindow();
        stage.setIconified(true);
    }

    @FXML
    private void handleMaximizeWindow() {
        toggleMaximizeWindow();
    }

    private void toggleMaximizeWindow() {
        Stage stage = (Stage) windowBar.getScene().getWindow();
        stage.setMaximized(!stage.isMaximized());
    }

    @FXML
    private void handleCloseWindow() {
        Stage stage = (Stage) windowBar.getScene().getWindow();
        stage.close();
    }



    private void openGroupMembersDialog(ChatResponse chat) {

        Long chatId = chat.getId();

        Task<List<ChatMemberResponse>> task = new Task<>() {
            @Override
            protected List<ChatMemberResponse> call() throws Exception {
                return chatService.getChatMembers(chatId);
            }
        };

        task.setOnSucceeded(event -> {
            try {
                List<ChatMemberResponse> members = task.getValue();

                groupMembersCache.put(chatId, members);
                chatList.refresh();

                FXMLLoader loader = new FXMLLoader(
                        getClass().getResource("/fxml/group-members-view.fxml")
                );

                Parent root = loader.load();

                GroupMembersController controller = loader.getController();
                controller.setData(chat.getName(), members);

                Stage stage = new Stage();
                stage.setTitle("ACS Messenger — Участники группы");
                stage.initOwner(chatList.getScene().getWindow());
                stage.initModality(Modality.APPLICATION_MODAL);

                Scene scene = new Scene(root);

                var css = getClass().getResource("/css/group-members.css");
                if (css != null) {
                    scene.getStylesheets().add(css.toExternalForm());
                }

                stage.setScene(scene);
                stage.setMinWidth(400);
                stage.setMinHeight(480);
                stage.setResizable(false);
                stage.showAndWait();

            } catch (Exception e) {
                e.printStackTrace();
                showMessageError(
                        "Не удалось открыть список участников:\n" + e.getMessage()
                );
            }
        });

        task.setOnFailed(event ->
                showMessageError(
                        "Не удалось загрузить участников группы:\n"
                                + task.getException().getMessage()
                )
        );

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }



    private void loadGroupMembers(Long chatId) {

        Task<List<ChatMemberResponse>> task = new Task<>() {
            @Override
            protected List<ChatMemberResponse> call() throws Exception {
                return chatService.getChatMembers(chatId);
            }
        };

        task.setOnSucceeded(event -> {
            groupMembersCache.put(chatId, task.getValue());

            // Обновляем количество участников в списке чатов
            chatList.refresh();
        });

        task.setOnFailed(event -> {
            System.err.println(
                    "Ошибка загрузки участников группы "
                            + chatId + ": "
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private String getMembersCountText(int count) {

        int lastTwoDigits = count % 100;

        if (lastTwoDigits >= 11 && lastTwoDigits <= 14) {
            return count + " участников";
        }

        int lastDigit = count % 10;

        if (lastDigit == 1) {
            return count + " участник";
        }

        if (lastDigit >= 2 && lastDigit <= 4) {
            return count + " участника";
        }

        return count + " участников";
    }


    private void openAddMembersDialog(ChatResponse chat) {

        Dialog<Void> dialog = new Dialog<>();

        dialog.setTitle("Добавление участников");
        dialog.setHeaderText("Группа: " + chat.getName());

        ButtonType addType = new ButtonType(
                "Добавить",
                ButtonBar.ButtonData.OK_DONE
        );

        dialog.getDialogPane().getButtonTypes().addAll(
                addType,
                ButtonType.CANCEL
        );

        TextField searchInput = new TextField();
        searchInput.setPromptText("Имя пользователя...");

        Button searchButton = new Button("Найти");

        ListView<UserResponse> searchResults = new ListView<>();
        searchResults.getSelectionModel().setSelectionMode(
                SelectionMode.MULTIPLE
        );
        searchResults.setPrefHeight(180);

        ListView<UserResponse> selectedList = new ListView<>();
        selectedList.setPrefHeight(120);

        List<UserResponse> selectedUsers = new ArrayList<>();

        searchResults.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(UserResponse user, boolean empty) {
                super.updateItem(user, empty);
                setText(empty || user == null ? null : user.getUsername());
            }
        });

        selectedList.setItems(
                FXCollections.observableArrayList()
        );

        selectedList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(UserResponse user, boolean empty) {
                super.updateItem(user, empty);
                setText(empty || user == null ? null : user.getUsername());
            }
        });

        Runnable searchAction = () -> {

            String query = searchInput.getText().trim();

            if (query.isEmpty()) {
                return;
            }

            searchButton.setDisable(true);

            Task<List<UserResponse>> task = new Task<>() {
                @Override
                protected List<UserResponse> call() throws Exception {
                    return userService.searchUsers(query);
                }
            };

            task.setOnSucceeded(event -> {
                searchResults.getItems().setAll(task.getValue());
                searchButton.setDisable(false);
            });

            task.setOnFailed(event -> {
                searchButton.setDisable(false);
                showMessageError(
                        "Ошибка поиска: " + task.getException().getMessage()
                );
            });

            Thread thread = new Thread(task);
            thread.setDaemon(true);
            thread.start();
        };

        searchButton.setOnAction(event -> searchAction.run());
        searchInput.setOnAction(event -> searchAction.run());

        Button addSelectedButton = new Button("Выбрать участников");

        addSelectedButton.setOnAction(event -> {

            for (UserResponse user :
                    new ArrayList<>(
                            searchResults.getSelectionModel().getSelectedItems()
                    )) {

                boolean alreadySelected = selectedUsers.stream()
                        .anyMatch(existing ->
                                existing.getId().equals(user.getId())
                        );

                if (!alreadySelected) {
                    selectedUsers.add(user);
                    selectedList.getItems().add(user);
                }
            }

            searchResults.getSelectionModel().clearSelection();
        });

        Button removeButton = new Button("Убрать выбранного");

        removeButton.setOnAction(event -> {

            UserResponse user =
                    selectedList.getSelectionModel().getSelectedItem();

            if (user != null) {
                selectedUsers.removeIf(existing ->
                        existing.getId().equals(user.getId())
                );

                selectedList.getItems().remove(user);
            }
        });

        VBox content = new VBox(10);
        content.setPadding(new Insets(10));
        content.setPrefWidth(430);

        HBox searchBox = new HBox(8, searchInput, searchButton);
        HBox.setHgrow(searchInput, Priority.ALWAYS);

        content.getChildren().addAll(
                new Label("Найти пользователей:"),
                searchBox,
                searchResults,
                addSelectedButton,
                new Label("Будут добавлены:"),
                selectedList,
                removeButton
        );

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefWidth(480);

        Button confirmButton = (Button) dialog.getDialogPane()
                .lookupButton(addType);

        confirmButton.addEventFilter(ActionEvent.ACTION, event -> {

            if (selectedUsers.isEmpty()) {
                event.consume();
                showMessageError("Выбери хотя бы одного пользователя.");
                return;
            }

            List<Long> memberIds = selectedUsers.stream()
                    .map(UserResponse::getId)
                    .toList();

            confirmButton.setDisable(true);

            Task<Void> task = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    chatService.addMembersToGroup(
                            chat.getId(),
                            memberIds
                    );
                    return null;
                }
            };

            task.setOnSucceeded(e -> {

                dialog.close();

                // Обновляем список участников и их количество
                loadGroupMembers(chat.getId());

                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Группа");
                alert.setHeaderText(null);
                alert.setContentText("Участники успешно добавлены!");
                alert.showAndWait();

                System.out.println(
                        "Участники добавлены в группу " + chat.getId()
                );
            });

            task.setOnFailed(e -> {
                confirmButton.setDisable(false);

                showMessageError(
                        "Не удалось добавить участников: "
                                + task.getException().getMessage()
                );
            });

            Thread thread = new Thread(task);
            thread.setDaemon(true);
            thread.start();

            event.consume();
        });

        dialog.showAndWait();
    }

    @FXML
    private void handleCreateGroupChat() {

        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/group-create-view.fxml")
            );

            Parent root = loader.load();

            GroupCreateController controller = loader.getController();

            Stage stage = new Stage();
            stage.setTitle("ACS Messenger — Создание группы");
            stage.initOwner(chatList.getScene().getWindow());
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);

            Scene scene = new Scene(root);

            var css = getClass().getResource("/css/group-create.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            stage.setScene(scene);
            stage.setMinWidth(480);
            stage.setMinHeight(600);
            stage.showAndWait();

            // Получаем созданную группу из отдельного контроллера
            ChatResponse createdChat = controller.getCreatedChat();

            if (createdChat == null) {
                return; // Пользователь закрыл окно или отменил создание
            }

            // Добавляем группу в список, если её там ещё нет
            ChatResponse existingChat = chatList.getItems()
                    .stream()
                    .filter(chat -> chat.getId().equals(createdChat.getId()))
                    .findFirst()
                    .orElse(null);

            if (existingChat == null) {
                chatList.getItems().add(0, createdChat);
                existingChat = createdChat;
            }

            // Загружаем участников и выбираем новую группу
            if ("GROUP".equals(createdChat.getType())) {
                loadGroupMembers(createdChat.getId());
            }

            chatList.getSelectionModel().select(existingChat);

        } catch (Exception e) {
            e.printStackTrace();
            showMessageError(
                    "Не удалось открыть окно создания группы:\n"
                            + e.getMessage()
            );
        }
    }


    @FXML
    private TextField userSearchInput;

    @FXML
    private Label statusLabel;

    @FXML
    private ListView<UserResponse> userSearchList;
    @FXML
    private Label usernameLabel;

    @FXML
    private HBox windowBar;

    @FXML
    private ListView<ChatResponse> chatList;

    @FXML
    private Label profileStatusDot;

    @FXML
    private ListView<MessageResponse> messageList;

    @FXML
    private TextField messageInput;
    @FXML
    private HBox replyBox;

    @FXML
    private Label replyLabel;
    private final AttachmentService attachmentService = new AttachmentService();
    private MessageResponse selectedReplyMessage;
    private final Set<Long> readMessageIds = new HashSet<>();
    private final ChatService chatService = new ChatService();
    private final MessageService messageService = new MessageService();
    private final WebSocketService webSocketService = new WebSocketService();
    private final UserService userService = new UserService();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    private ChatResponse selectedChat;

    private final Map<Long, List<ChatMemberResponse>> groupMembersCache =
            new HashMap<>();

    private Long subscribedChatId;

    private boolean stompConnected = false;

    @FXML
    public void initialize() {

        usernameLabel.setText(SessionManager.getUsername());

        messageList.setCellFactory(list ->
                new MessageCell(
                        this::handleEditMessage,
                        this::handleDeleteMessage,
                        this::handleReplyMessage,
                        message -> readMessageIds.contains(message.getId()),
                        this::handleDownloadAttachment
                )
        );

        chatList.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(ChatResponse chat, boolean empty) {
                super.updateItem(chat, empty);

                if (empty || chat == null) {
                    setGraphic(null);
                    setText(null);
                    setContextMenu(null);
                    return;
                }

// Контекстное меню чата
                MenuItem viewMembersItem = new MenuItem("Посмотреть участников");
                MenuItem addMembersItem = new MenuItem("Добавить участников");
                MenuItem hideItem = new MenuItem("Удалить у себя");
                MenuItem deleteForEveryoneItem = new MenuItem("Удалить для всех");

                viewMembersItem.setOnAction(event ->
                        openGroupMembersDialog(chat)
                );

                addMembersItem.setOnAction(event ->
                        openAddMembersDialog(chat)
                );

                boolean isGroup = "GROUP".equals(chat.getType());

                viewMembersItem.setVisible(isGroup);
                addMembersItem.setVisible(isGroup);

                addMembersItem.setOnAction(event ->
                        openAddMembersDialog(chat)
                );

                addMembersItem.setVisible("GROUP".equals(chat.getType()));

                hideItem.setOnAction(event ->
                        confirmHideChat(chat)
                );

                deleteForEveryoneItem.setOnAction(event ->
                        confirmDeleteChatForEveryone(chat)
                );

                ContextMenu contextMenu = new ContextMenu(
                        viewMembersItem,
                        addMembersItem,
                        hideItem,
                        deleteForEveryoneItem
                );
                setContextMenu(contextMenu);

                String chatName = chat.getName();

                if ("GROUP".equals(chat.getType())) {

                    List<ChatMemberResponse> members =
                            groupMembersCache.get(chat.getId());

                    if (members != null) {
                        chatName += " · " + getMembersCountText(members.size());
                    }
                }

                Label nameLabel = new Label(chatName);
                nameLabel.getStyleClass().add("chat-name");

                Label unreadLabel = new Label();

                if (chat.getUnreadCount() > 0) {
                    unreadLabel.setText(
                            String.valueOf(chat.getUnreadCount())
                    );
                    unreadLabel.getStyleClass().add("unread-badge");
                    unreadLabel.setVisible(true);
                    unreadLabel.setManaged(true);
                } else {
                    unreadLabel.setVisible(false);
                    unreadLabel.setManaged(false);
                }

                Label typeLabel = new Label(
                        "PRIVATE".equals(chat.getType())
                                ? "Личный чат"
                                : "Групповой чат"
                );
                typeLabel.getStyleClass().add("chat-type");

                String preview = "";

                if (chat.getLastMessage() != null) {
                    String sender = SessionManager.getUsername()
                            .equals(chat.getLastMessageSender())
                            ? "Вы"
                            : chat.getLastMessageSender();

                    preview = sender + ": " + chat.getLastMessage();
                }

                Label previewLabel = new Label(preview);
                previewLabel.getStyleClass().add("chat-preview");

                String time = "";

                if (chat.getLastMessageAt() != null) {
                    time = chat.getLastMessageAt().format(
                            DateTimeFormatter.ofPattern("HH:mm")
                    );
                }

                Label timeLabel = new Label(time);

                timeLabel.getStyleClass().add("chat-time");



                Region spacer = new Region();
                HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

                HBox header = new HBox(
                        10,
                        nameLabel,
                        spacer,
                        unreadLabel,
                        timeLabel
                );
                header.setAlignment(Pos.CENTER_LEFT);

                VBox content = new VBox(4, header, typeLabel, previewLabel);

                setGraphic(content);
                setText(null);
                getStyleClass().add("chat-cell");

            }
        });

        userSearchList.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(UserResponse user, boolean empty) {
                super.updateItem(user, empty);

                if (empty || user == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                Label userLabel = new Label(user.getUsername());
                userLabel.getStyleClass().add("user-search-label");

                Label statusDot = new Label("●");

                boolean online = "ONLINE".equals(user.getStatus());

                statusDot.getStyleClass().add(
                        online ? "status-online" : "status-offline"
                );

                Label statusText = new Label(
                        online ? "В сети" : "Не в сети"
                );

                statusText.getStyleClass().add("user-status-text");

                VBox userInfo = new VBox(3, userLabel, new HBox(5, statusDot, statusText));

                Button writeButton = new Button("Написать");

                writeButton.getStyleClass().add("secondary-button");

                writeButton.setOnAction(event ->
                        createPrivateChat(user)
                );

                HBox row = new HBox(10, userInfo, writeButton);
                row.getStyleClass().add("user-search-row");

                row.setAlignment(Pos.CENTER_LEFT);

                setGraphic(row);
            }
        });
        chatList.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, oldChat, newChat) -> {

                    selectedChat = newChat;
                    handleCancelReply();

                    if (newChat != null) {

                        loadMessages(newChat);

                        subscribeToChat(newChat.getId());

                    } else {

                        unsubscribeFromChat();

                        messageList.getItems().clear();
                    }
                });

        connectWebSocket();

        loadChats();
    }

    // ==============================
    // ЗАГРУЗКА ЧАТОВ
    // ==============================

    private void loadChats() {
        loadChats(null);
    }

    private void loadChats(Long chatIdToSelect) {

        Task<List<ChatResponse>> task = new Task<>() {

            @Override
            protected List<ChatResponse> call() throws Exception {
                return chatService.getChats();
            }
        };

        task.setOnSucceeded(event -> {

            chatList.setItems(
                    FXCollections.observableArrayList(task.getValue())
            );

            groupMembersCache.clear();

            for (ChatResponse chat : task.getValue()) {

                if ("GROUP".equals(chat.getType())) {
                    loadGroupMembers(chat.getId());
                }
            }

            if (chatIdToSelect != null) {

                for (ChatResponse chat : task.getValue()) {

                    if (chat.getId().equals(chatIdToSelect)) {
                        chatList.getSelectionModel().select(chat);
                        break;
                    }
                }
            }

            System.out.println(
                    "Загружено чатов: " + task.getValue().size()
            );
        });

        task.setOnFailed(event -> {

            System.err.println(
                    "Ошибка загрузки чатов: " +
                            task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // ЗАГРУЗКА ИСТОРИИ СООБЩЕНИЙ
    // ==============================

    private void loadMessages(ChatResponse chat) {

        messageList.getItems().clear();

        Task<List<MessageResponse>> task = new Task<>() {

            @Override
            protected List<MessageResponse> call() throws Exception {

                return messageService.getMessages(chat.getId());
            }
        };

        task.setOnSucceeded(event -> {

            if (selectedChat == null
                    || !selectedChat.getId().equals(chat.getId())) {
                return;
            }

            messageList.setItems(
                    FXCollections.observableArrayList(task.getValue())
            );

            readMessageIds.clear();

            for (MessageResponse message : task.getValue()) {
                if (message.isRead()) {
                    readMessageIds.add(message.getId());
                }
            }

            messageList.refresh();

            System.out.println(
                    "Загружено сообщений: " + task.getValue().size()
            );

            messageList.scrollTo(messageList.getItems().size() - 1);

            // После загрузки истории отмечаем входящие сообщения прочитанными
            markMessagesAsRead(chat.getId());
        });

        task.setOnFailed(event -> {

            System.err.println(
                    "Ошибка загрузки сообщений: "
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // ОТМЕТКА СООБЩЕНИЙ КАК ПРОЧИТАННЫХ
    // ==============================

    private void markMessagesAsRead(Long chatId) {

        Task<Void> task = new Task<>() {

            @Override
            protected Void call() throws Exception {

                messageService.markMessagesAsRead(chatId);

                return null;
            }
        };

        task.setOnSucceeded(event -> {

            for (ChatResponse chat : chatList.getItems()) {
                if (chat.getId().equals(chatId)) {
                    chat.setUnreadCount(0);
                    break;
                }
            }

            chatList.refresh();

            System.out.println(
                    "Сообщения чата " + chatId + " отмечены прочитанными"
            );
        });

        task.setOnFailed(event -> {

            System.err.println(
                    "Ошибка отметки прочтения: "
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // ОТПРАВКА СООБЩЕНИЙ ЧЕРЕЗ WEBSOCKET
    // ==============================

    @FXML
    private void handleSendMessage() {

        if (selectedChat == null) {
            System.out.println("Сначала выберите чат");
            return;
        }

        String content = messageInput.getText().trim();

        if (content.isEmpty()) {
            return;
        }

        Long chatId = selectedChat.getId();

        messageInput.setDisable(true);

        Long replyToMessageId = selectedReplyMessage != null
                ? selectedReplyMessage.getId()
                : null;

        webSocketService.sendMessage(
                        chatId,
                        content,
                        replyToMessageId
                )
                .whenComplete((result, error) -> {

                    Platform.runLater(() -> {

                        messageInput.setDisable(false);

                        if (error != null) {

                            showMessageError(
                                    "Ошибка отправки сообщения: "
                                            + error.getMessage()
                            );

                        } else {

                            messageInput.clear();
                            handleCancelReply();

                            System.out.println(
                                    "Сообщение отправлено через WebSocket"
                            );
                        }
                    });
                });
    }

    // ==============================
    // РЕДАКТИРОВАНИЕ СООБЩЕНИЯ
    // ==============================

    private void handleEditMessage(MessageResponse message) {

        Long chatId = message.getChatId();
        Long messageId = message.getId();

        Task<MessageResponse> task = new Task<>() {

            @Override
            protected MessageResponse call() throws Exception {

                return messageService.editMessage(
                        chatId,
                        messageId,
                        message.getContent()
                );
            }
        };

        task.setOnSucceeded(event -> {

            if (selectedChat == null
                    || !selectedChat.getId().equals(chatId)) {
                return;
            }

            int index = -1;

            for (int i = 0; i < messageList.getItems().size(); i++) {

                if (messageList.getItems().get(i).getId()
                        .equals(messageId)) {

                    index = i;
                    break;
                }
            }

            if (index >= 0) {
                messageList.getItems().set(index, task.getValue());
            }
        });

        task.setOnFailed(event -> showMessageError(
                "Не удалось изменить сообщение: "
                        + task.getException().getMessage()
        ));

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
    // УДАЛЕНИЕ СООБЩЕНИЯ
    // ==============================

    private void handleDeleteMessage(MessageResponse message) {

        Long chatId = message.getChatId();
        Long messageId = message.getId();

        Task<Void> task = new Task<>() {

            @Override
            protected Void call() throws Exception {

                messageService.deleteMessage(chatId, messageId);

                return null;
            }
        };

        task.setOnSucceeded(event -> {

            if (selectedChat == null
                    || !selectedChat.getId().equals(chatId)) {
                return;
            }

            messageList.getItems().removeIf(
                    item -> item.getId().equals(messageId)
            );
        });

        task.setOnFailed(event -> showMessageError(
                "Не удалось удалить сообщение: "
                        + task.getException().getMessage()
        ));

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
// УДАЛЕНИЕ ЧАТОВ
// ==============================

    private void confirmHideChat(ChatResponse chat) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Удаление чата");
        alert.setHeaderText("Удалить чат у себя?");
        alert.setContentText(
                "Чат «" + chat.getName() +
                        "» исчезнет из твоего списка.\n" +
                        "У другого участника переписка сохранится."
        );

        alert.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                hideChat(chat);
            }
        });
    }

    private void confirmDeleteChatForEveryone(ChatResponse chat) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Удаление чата для всех");
        alert.setHeaderText("Полностью удалить чат?");
        alert.setContentText(
                "Чат «" + chat.getName() + "» будет удалён у всех участников.\n" +
                        "Все сообщения и вложения будут удалены.\n" +
                        "Это действие нельзя отменить."
        );

        alert.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                deleteChatForEveryone(chat);
            }
        });
    }

    private void hideChat(ChatResponse chat) {

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                chatService.hideChat(chat.getId());
                return null;
            }
        };

        task.setOnSucceeded(event -> {
            removeChatFromList(chat.getId());

            System.out.println(
                    "Чат " + chat.getId() + " скрыт у себя"
            );
        });

        task.setOnFailed(event ->
                showMessageError(
                        "Не удалось удалить чат у себя:\n" +
                                task.getException().getMessage()
                )
        );

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void deleteChatForEveryone(ChatResponse chat) {

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                chatService.deleteChatForEveryone(chat.getId());
                return null;
            }
        };

        task.setOnSucceeded(event -> {
            removeChatFromList(chat.getId());

            System.out.println(
                    "Чат " + chat.getId() + " удалён для всех"
            );
        });

        task.setOnFailed(event ->
                showMessageError(
                        "Не удалось удалить чат для всех:\n" +
                                task.getException().getMessage()
                )
        );

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // Удаление чата из интерфейса без автоматического выбора другого чата
    private void removeChatFromList(Long chatId) {

        boolean isSelected = selectedChat != null
                && selectedChat.getId().equals(chatId);

        if (isSelected) {
            chatList.getSelectionModel().clearSelection();
        }

        chatList.getItems().removeIf(
                chat -> chat.getId().equals(chatId)
        );

        if (isSelected) {
            selectedChat = null;
            messageList.getItems().clear();
            readMessageIds.clear();
            handleCancelReply();
            unsubscribeFromChat();
        }

        chatList.refresh();
    }

    // ==============================
    // ПОДКЛЮЧЕНИЕ WEBSOCKET
    // ==============================

    private void subscribeToUserChats() {
        new Thread(() -> {
            try {
                Long userId = userService.getCurrentUserId();

                Platform.runLater(() -> {
                    webSocketService.subscribeChats(userId);
                    System.out.println(
                            "Подписка на обновления чатов пользователя: " + userId
                    );
                });

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void handleChatListEvent(String chatJson) {
        try {
            JsonNode event = objectMapper.readTree(chatJson);

            String type = event.path("type").asText();
            Long chatId = event.path("chatId").asLong();

            // Чат удалён у себя или для всех
            if ("CHAT_HIDDEN".equals(type)
                    || "CHAT_DELETED".equals(type)) {

                removeChatFromList(chatId);

                System.out.println(
                        "Чат " + chatId + " удалён из списка. Событие: " + type
                );

                return;
            }

            // Создание группы или изменение её участников
            if ("CHAT_CREATED".equals(type)
                    || "CHAT_MEMBERS_UPDATED".equals(type)
                    || "CHAT_RESTORED".equals(type)) {

                if (!event.hasNonNull("chat")) {
                    return;
                }

                ChatResponse updatedChat = objectMapper.treeToValue(
                        event.get("chat"),
                        ChatResponse.class
                );

                ChatResponse existingChat = chatList.getItems()
                        .stream()
                        .filter(item ->
                                item.getId().equals(updatedChat.getId())
                        )
                        .findFirst()
                        .orElse(null);

                if (existingChat == null) {
                    chatList.getItems().add(updatedChat);
                } else {
                    int index = chatList.getItems().indexOf(existingChat);
                    chatList.getItems().set(index, updatedChat);
                }

                chatList.refresh();

                if ("GROUP".equals(updatedChat.getType())) {
                    loadGroupMembers(updatedChat.getId());
                }

                return;
            }

            // Остальные события должны содержать сообщение
            if (!event.hasNonNull("message")) {
                return;
            }

            MessageResponse message = objectMapper.treeToValue(
                    event.get("message"),
                    MessageResponse.class
            );

            ChatResponse chat = chatList.getItems()
                    .stream()
                    .filter(item -> item.getId().equals(chatId))
                    .findFirst()
                    .orElse(null);

            if (chat == null) {
                // Например, пользователь получил новое сообщение
                // в ранее скрытый чат.
                loadChats();
                return;
            }

            chat.setLastMessage(message.getContent());
            chat.setLastMessageSender(message.getSenderUsername());
            chat.setLastMessageAt(message.getCreatedAt());

            boolean isOwnMessage = SessionManager.getUsername()
                    .equals(message.getSenderUsername());

            boolean isOpenedChat = selectedChat != null
                    && selectedChat.getId().equals(chatId);

            if (!isOwnMessage && !isOpenedChat) {
                chat.setUnreadCount(chat.getUnreadCount() + 1);
            }

            // Перемещаем чат наверх
            ChatResponse previouslySelectedChat = selectedChat;

            int chatIndex = chatList.getItems().indexOf(chat);

            if (chatIndex > 0) {
                chatList.getItems().remove(chat);
                chatList.getItems().add(0, chat);

                if (previouslySelectedChat != null) {
                    chatList.getSelectionModel().select(previouslySelectedChat);
                }
            }

            System.out.println(
                    "Обновлено последнее сообщение в чате: " + chatId
            );

        } catch (Exception e) {
            System.err.println(
                    "Ошибка обновления списка чатов: " + e.getMessage()
            );
        }
    }

    private void connectWebSocket() {

        String token = SessionManager.getToken();

        if (token == null || token.isEmpty()) {
            return;
        }

        webSocketService.setPresenceHandler(presenceJson ->
                Platform.runLater(() -> handlePresenceEvent(presenceJson))
        );

        webSocketService.setReadHandler(readJson ->
                Platform.runLater(() -> handleReadEvent(readJson))
        );

        webSocketService.setChatHandler(chatJson ->
                Platform.runLater(() -> handleChatListEvent(chatJson))
        );

        webSocketService.connect(
                token,

                // Получение сообщения
                messageJson -> Platform.runLater(
                        () -> handleIncomingMessage(messageJson)
                ),

                // Ошибки
                error -> Platform.runLater(() ->
                        System.err.println(
                                "WebSocket error: " + error
                        )
                ),

                // Успешное подключение STOMP
                () -> Platform.runLater(() -> {
                    stompConnected = true;
                    statusLabel.setText("В сети");
                    webSocketService.subscribePresence();
                    System.out.println("WebSocket успешно подключён!");

                    subscribeToUserChats();

                    if (selectedChat != null) {
                        subscribeToChat(selectedChat.getId());
                    }
                })

        ).exceptionally(error -> {

            Platform.runLater(() ->
                    System.err.println(
                            "Ошибка подключения WebSocket: "
                                    + error.getMessage()
                    )
            );

            return null;
        });
    }

    // ==============================
    // ПОДПИСКА НА ЧАТ
    // ==============================

    private void subscribeToChat(Long chatId) {

        if (!stompConnected || chatId == null) {
            return;
        }

        if (chatId.equals(subscribedChatId)) {
            return;
        }

        unsubscribeFromChat();

        webSocketService.subscribe(chatId);

        subscribedChatId = chatId;

        System.out.println(
                "Подписка на чат: " + chatId
        );
    }

    // ==============================
    // ОТПИСКА ОТ ЧАТА
    // ==============================

    private void unsubscribeFromChat() {

        if (subscribedChatId == null) {
            return;
        }

        webSocketService.unsubscribe(subscribedChatId);

        System.out.println(
                "Отписка от чата: " + subscribedChatId
        );

        subscribedChatId = null;
    }

    // ==============================
    // ПОЛУЧЕНИЕ ВХОДЯЩИХ СООБЩЕНИЙ
    // ==============================



    private void handleIncomingMessage(String messageJson) {

        try {
            JsonNode event = objectMapper.readTree(messageJson);

            // Новое вложение
            if ("ATTACHMENT".equals(event.path("type").asText())) {
                handleAttachmentEvent(event);
                return;
            }

            // Редактирование сообщения
            if ("EDIT".equals(event.path("type").asText())) {
                handleEditEvent(event);
                return;
            }

            // Удаление сообщения
            if ("DELETE".equals(event.path("type").asText())) {
                handleDeleteEvent(event);
                return;
            }

            // Обычное сообщение
            MessageResponse message = objectMapper.readValue(
                    messageJson,
                    MessageResponse.class
            );

            if (selectedChat != null
                    && selectedChat.getId().equals(message.getChatId())) {

                addMessageIfAbsent(message);

                // Отмечаем прочитанными только входящие сообщения.
                if (!SessionManager.getUsername().equals(message.getSenderUsername())) {
                    markMessagesAsRead(message.getChatId());
                }
            }

        } catch (Exception e) {

            System.err.println(
                    "Ошибка обработки WebSocket-сообщения: "
                            + e.getMessage()
            );
        }
    }

    private void handleAttachmentEvent(JsonNode event) {

        try {
            Long chatId = event.path("chatId").asLong();
            Long messageId = event.path("messageId").asLong();

            // Проверяем, открыт ли нужный чат
            if (selectedChat == null
                    || !selectedChat.getId().equals(chatId)) {
                return;
            }

            // Преобразуем JSON вложения в Java-объект
            AttachmentResponse attachment = objectMapper.treeToValue(
                    event.get("attachment"),
                    AttachmentResponse.class
            );

            // Ищем сообщение, к которому прикреплён файл
            MessageResponse targetMessage = messageList.getItems()
                    .stream()
                    .filter(message ->
                            message.getId().equals(messageId))
                    .findFirst()
                    .orElse(null);

            // Если сообщения ещё нет в списке,
            // автоматически загружаем историю чата.
            if (targetMessage == null) {
                loadMessages(selectedChat);
                return;
            }

            // Проверяем, не добавлено ли вложение ранее
            boolean alreadyExists = targetMessage.getAttachments()
                    .stream()
                    .anyMatch(item ->
                            item.getId().equals(attachment.getId())
                    );

            if (!alreadyExists) {
                targetMessage.getAttachments().add(attachment);
            }

            // Обновляем отображение сообщения
            messageList.refresh();

            System.out.println(
                    "Получено новое вложение: "
                            + attachment.getFileName()
            );

        } catch (Exception e) {

            System.err.println(
                    "Ошибка обработки вложения: "
                            + e.getMessage()
            );
        }
    }


    private void handleDeleteEvent(JsonNode event) {

        try {
            Long chatId = event.get("chatId").asLong();
            Long messageId = event.get("messageId").asLong();

            if (selectedChat != null
                    && selectedChat.getId().equals(chatId)) {

                // Удаляем сообщение из открытого списка
                messageList.getItems().removeIf(
                        message -> message.getId().equals(messageId)
                );

                // Удаляем сохранённый статус прочтения
                readMessageIds.remove(messageId);

                messageList.refresh();

                System.out.println(
                        "Сообщение " + messageId
                                + " удалено через WebSocket"
                );
            }

        } catch (Exception e) {

            System.err.println(
                    "Ошибка обработки удаления сообщения: "
                            + e.getMessage()
            );
        }
    }

    private void handleEditEvent(JsonNode event) {

        try {
            Long chatId = event.get("chatId").asLong();

            if (selectedChat == null
                    || !selectedChat.getId().equals(chatId)) {
                return;
            }

            // Получаем обновлённое сообщение
            MessageResponse updatedMessage = objectMapper.readValue(
                    event.get("message").toString(),
                    MessageResponse.class
            );

            Long messageId = updatedMessage.getId();

            // Ищем старое сообщение в списке
            for (int i = 0; i < messageList.getItems().size(); i++) {

                if (messageList.getItems().get(i).getId()
                        .equals(messageId)) {

                    // Заменяем старое сообщение новым
                    messageList.getItems().set(i, updatedMessage);

                    messageList.refresh();

                    System.out.println(
                            "Сообщение " + messageId
                                    + " обновлено через WebSocket"
                    );

                    return;
                }
            }

        } catch (Exception e) {

            System.err.println(
                    "Ошибка обработки редактирования сообщения: "
                            + e.getMessage()
            );
        }
    }

    // ==============================
    // ЗАЩИТА ОТ ДУБЛИРОВАНИЯ
    // ==============================

    private void addMessageIfAbsent(MessageResponse message) {

        boolean alreadyExists = messageList.getItems()
                .stream()
                .anyMatch(existing ->
                        existing.getId().equals(message.getId())
                );

        if (!alreadyExists) {

            messageList.getItems().add(message);

            messageList.scrollTo(
                    messageList.getItems().size() - 1
            );
        }
    }

    // ==============================
    // ОТОБРАЖЕНИЕ ОШИБОК
    // ==============================

    private void showMessageError(String text) {

        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(text);

        alert.showAndWait();
    }
    // ==============================
// ПОЛУЧЕНИЕ УВЕДОМЛЕНИЯ О ПРОЧТЕНИИ
// ==============================

    private void handleReadEvent(String readJson) {

        try {
            JsonNode event = objectMapper.readTree(readJson);

            Long chatId = event.get("chatId").asLong();
            Long messageId = event.get("messageId").asLong();

            if (selectedChat != null
                    && selectedChat.getId().equals(chatId)) {

                readMessageIds.add(messageId);

                // Обновляем отображение галочек
                messageList.refresh();

                System.out.println(
                        "Сообщение " + messageId + " прочитано"
                );
            }

        } catch (Exception e) {
            System.err.println(
                    "Ошибка обработки уведомления о прочтении: "
                            + e.getMessage()
            );
        }
    }
    @FXML
    private void handleSearchUsers() {

        String query = userSearchInput.getText().trim();

        if (query.isEmpty()) {
            userSearchList.getItems().clear();
            return;
        }

        userSearchInput.setDisable(true);

        Task<List<UserResponse>> task = new Task<>() {

            @Override
            protected List<UserResponse> call() throws Exception {
                return userService.searchUsers(query);
            }
        };

        task.setOnSucceeded(event -> {
            userSearchList.setItems(
                    FXCollections.observableArrayList(task.getValue())
            );

            userSearchInput.setDisable(false);
        });

        task.setOnFailed(event -> {
            userSearchInput.setDisable(false);

            showMessageError(
                    "Ошибка поиска: " +
                            task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }
    private void createPrivateChat(UserResponse user) {

        Task<ChatResponse> task = new Task<>() {

            @Override
            protected ChatResponse call() throws Exception {
                return chatService.createPrivateChat(user.getId());
            }
        };

        task.setOnSucceeded(event -> {

            ChatResponse chat = task.getValue();

            userSearchList.getItems().clear();
            userSearchInput.clear();

            // Проверяем, есть ли чат уже в списке
            ChatResponse existingChat = chatList.getItems()
                    .stream()
                    .filter(item -> item.getId().equals(chat.getId()))
                    .findFirst()
                    .orElse(null);

            // Если чат скрыт, временно добавляем его в список,
            // чтобы пользователь мог открыть и написать первым
            if (existingChat == null) {
                chatList.getItems().add(0, chat);
                existingChat = chat;
            }

            // Открываем чат
            chatList.getSelectionModel().select(existingChat);

        });

        task.setOnFailed(event ->
                showMessageError(
                        "Не удалось создать чат: " +
                                task.getException().getMessage()
                )
        );

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void handleReplyMessage(MessageResponse message) {

        selectedReplyMessage = message;

        replyLabel.setText(
                "Ответ " + message.getSenderUsername() +
                        ": " + message.getContent()
        );

        replyBox.setVisible(true);
        replyBox.setManaged(true);

        messageInput.requestFocus();
    }

    @FXML
    private void handleCancelReply() {

        selectedReplyMessage = null;

        replyBox.setVisible(false);
        replyBox.setManaged(false);

        replyLabel.setText("");
    }
// ==============================
// ОТПРАВКА ВЛОЖЕНИЙ
// ==============================

    @FXML
    private void handleAttachFile() {

        if (selectedChat == null) {
            showMessageError("Сначала выберите чат.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Выберите файл для отправки");

        File file = fileChooser.showOpenDialog(
                messageList.getScene().getWindow()
        );

        if (file == null) {
            return;
        }

        Path filePath = file.toPath();
        Long chatId = selectedChat.getId();

        Task<Void> task = new Task<>() {

            @Override
            protected Void call() throws Exception {

                // Создаём сообщение, чтобы получить его ID.
                MessageResponse message = messageService.sendMessage(
                        chatId,
                        "📎 " + file.getName()
                );

                // Загружаем файл к созданному сообщению.
                attachmentService.uploadFile(
                        chatId,
                        message.getId(),
                        filePath
                );

                return null;
            }
        };

        task.setOnSucceeded(event -> {

            if (selectedChat != null
                    && selectedChat.getId().equals(chatId)) {

                loadMessages(selectedChat);
            }

            loadChats(chatId);

            System.out.println("Файл успешно отправлен: " + file.getName());
        });

        task.setOnFailed(event -> {

            showMessageError(
                    "Не удалось отправить файл:\n"
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // ==============================
// СКАЧИВАНИЕ ВЛОЖЕНИЙ
// ==============================

    private void handleDownloadAttachment(
            AttachmentResponse attachment
    ) {

        if (selectedChat == null) {
            return;
        }

        FileChooser fileChooser = new FileChooser();

        fileChooser.setTitle("Сохранить файл");

        fileChooser.setInitialFileName(
                attachment.getFileName()
        );

        File destination = fileChooser.showSaveDialog(
                messageList.getScene().getWindow()
        );

        if (destination == null) {
            return;
        }

        Long chatId = selectedChat.getId();

        Task<Path> task = new Task<>() {

            @Override
            protected Path call() throws Exception {

                return attachmentService.downloadFile(
                        chatId,
                        attachment.getId(),
                        destination.toPath()
                );
            }
        };

        task.setOnSucceeded(event -> {

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Скачивание завершено");
            alert.setHeaderText(null);
            alert.setContentText(
                    "Файл сохранён:\n" + task.getValue()
            );
            alert.showAndWait();
        });

        task.setOnFailed(event -> {

            showMessageError(
                    "Не удалось скачать файл:\n"
                            + task.getException().getMessage()
            );
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }
    @FXML
    private void handleLogout() {
        try {
            // Загружаем экран авторизации
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/auth-view.fxml")
            );

            Parent root = loader.load();

            Scene scene = new Scene(root, 900, 600);

            scene.getStylesheets().addAll(
                    getClass().getResource("/css/common.css").toExternalForm(),
                    getClass().getResource("/css/auth.css").toExternalForm()
            );

// Закрываем подписки WebSocket
            unsubscribeFromChat();
            webSocketService.unsubscribeChats();
            webSocketService.unsubscribePresence();

// Отключаем WebSocket
            webSocketService.disconnect();

            // Удаляем данные авторизации
            SessionManager.clearSession();

            // Переключаем окно на авторизацию
            Stage stage = (Stage) usernameLabel.getScene().getWindow();

            stage.setScene(scene);
            stage.setTitle("ACS Messenger");
            stage.setMinWidth(700);
            stage.setMinHeight(500);

        } catch (Exception e) {
            e.printStackTrace();

            new Alert(
                    Alert.AlertType.ERROR,
                    "Не удалось выполнить выход: " + e.getMessage()
            ).showAndWait();
        }
    }

    private void handlePresenceEvent(String presenceJson) {

        try {
            JsonNode root = objectMapper.readTree(presenceJson);

            long userId = root.path("userId").asLong();
            String username = root.path("username").asText();
            String status = root.path("status").asText("OFFLINE");

            // Обновляем статус текущего пользователя
            if (username.equals(SessionManager.getUsername())) {
                boolean online = "ONLINE".equals(status);

                statusLabel.setText(online ? "В сети" : "Не в сети");

                profileStatusDot.getStyleClass().removeAll(
                        "status-online",
                        "status-offline"
                );

                profileStatusDot.getStyleClass().add(
                        online ? "status-online" : "status-offline"
                );
            }

            // Обновляем статус пользователя в результатах поиска
            for (UserResponse user : userSearchList.getItems()) {

                if (user.getId() != null && user.getId().longValue() == userId) {
                    user.setStatus(status);
                    break;
                }
            }

            // Перерисовываем список
            userSearchList.refresh();

        } catch (Exception e) {
            System.err.println(
                    "Ошибка обработки presence-события: " + e.getMessage()
            );
        }
    }
}
