
package com.messenger.client.controller;

import com.messenger.client.model.AttachmentResponse;
import com.messenger.client.model.MessageResponse;
import com.messenger.client.service.SessionManager;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.Objects;

public class MessageCell extends ListCell<MessageResponse> {

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm");

    private final Consumer<MessageResponse> editHandler;
    private final Consumer<MessageResponse> deleteHandler;
    private final Consumer<MessageResponse> replyHandler;
    private final Predicate<MessageResponse> readChecker;
    private final Consumer<AttachmentResponse> downloadHandler;

    public MessageCell(
            Consumer<MessageResponse> editHandler,
            Consumer<MessageResponse> deleteHandler,
            Consumer<MessageResponse> replyHandler,
            Predicate<MessageResponse> readChecker,
            Consumer<AttachmentResponse> downloadHandler
    ) {
        this.editHandler = editHandler;
        this.deleteHandler = deleteHandler;
        this.replyHandler = replyHandler;
        this.readChecker = readChecker;
        this.downloadHandler = downloadHandler;
    }

    @Override
    protected void updateItem(MessageResponse message, boolean empty) {
        super.updateItem(message, empty);

        if (empty || message == null) {
            setGraphic(null);
            setText(null);
            setContextMenu(null);
            return;
        }

        boolean ownMessage = Objects.equals(
                message.getSenderUsername(),
                SessionManager.getUsername()
        );

        // Имя отправителя
        Label usernameLabel = new Label(
                ownMessage ? "Вы" : message.getSenderUsername()
        );
        usernameLabel.getStyleClass().add("message-username");

        VBox bubble = new VBox(7);
        bubble.getStyleClass().add(
                ownMessage
                        ? "own-message-bubble"
                        : "other-message-bubble"
        );

        bubble.getChildren().add(usernameLabel);

        // Ответ на сообщение
        if (message.getReplyToMessageId() != null) {

            Label replyAuthor = new Label(
                    message.getReplyToSenderUsername() != null
                            ? message.getReplyToSenderUsername()
                            : "Сообщение"
            );

            replyAuthor.getStyleClass().add("reply-author");

            Label replyContent = new Label(
                    message.getReplyToContent() != null
                            ? message.getReplyToContent()
                            : "Исходное сообщение недоступно"
            );

            replyContent.setWrapText(true);
            replyContent.setMaxWidth(350);
            replyContent.getStyleClass().add("reply-content");

            VBox replyBox = new VBox(3, replyAuthor, replyContent);
            replyBox.getStyleClass().add("reply-preview");

            bubble.getChildren().add(replyBox);
        }

        // Текст сообщения
        String content = message.getContent();

        if (content != null && !content.isBlank()) {

            Label contentLabel = new Label(content);
            contentLabel.getStyleClass().add("message-text");
            contentLabel.setWrapText(true);
            contentLabel.setMaxWidth(400);

            bubble.getChildren().add(contentLabel);
        }

        // Вложения
        if (message.getAttachments() != null) {

            for (AttachmentResponse attachment : message.getAttachments()) {

                bubble.getChildren().add(
                        createAttachmentCard(attachment)
                );
            }
        }

        // Время и статус прочтения
        String time = message.getCreatedAt() != null
                ? message.getCreatedAt().format(TIME_FORMATTER)
                : "";

        Label timeLabel = new Label(time);
        timeLabel.getStyleClass().add("message-time");

        HBox timeBox = new HBox(5);
        timeBox.setAlignment(Pos.CENTER_RIGHT);
        timeBox.getStyleClass().add("message-meta");
        timeBox.getChildren().add(timeLabel);

        if (ownMessage) {

            boolean isRead = readChecker.test(message);

            Label readLabel = new Label(isRead ? "✓✓" : "✓");
            readLabel.getStyleClass().add(
                    isRead ? "message-read" : "message-sent"
            );

            timeBox.getChildren().add(readLabel);
        }

        bubble.getChildren().add(timeBox);

        bubble.setMaxWidth(450);

        // Расположение сообщения
        HBox container = new HBox(bubble);

        container.setAlignment(
                ownMessage
                        ? Pos.CENTER_RIGHT
                        : Pos.CENTER_LEFT
        );

        container.setMaxWidth(Double.MAX_VALUE);

        setGraphic(container);
        setText(null);
        setStyle("-fx-background-color: transparent;");

        createContextMenu(message, ownMessage);
    }

    // =====================================
    // КАРТОЧКА ВЛОЖЕНИЯ
    // =====================================

    private VBox createAttachmentCard(
            AttachmentResponse attachment
    ) {

        VBox attachmentBox = new VBox(8);
        attachmentBox.getStyleClass().add("attachment-card");

        String fileName = attachment.getFileName() != null
                ? attachment.getFileName()
                : "Файл";

        // Иконка файла
        Label iconLabel = new Label(getFileIcon(fileName));
        iconLabel.getStyleClass().add("attachment-icon");

        // Название файла
        Label fileNameLabel = new Label(fileName);
        fileNameLabel.setWrapText(true);
        fileNameLabel.setMaxWidth(260);
        fileNameLabel.getStyleClass().add("attachment-name");

        // Размер файла
        Label fileSizeLabel = new Label(
                attachment.getFormattedSize()
        );
        fileSizeLabel.getStyleClass().add("attachment-size");

        VBox fileInfo = new VBox(4);
        fileInfo.getChildren().addAll(
                fileNameLabel,
                fileSizeLabel
        );

        // Верхняя часть карточки
        HBox fileHeader = new HBox(10);
        fileHeader.setAlignment(Pos.CENTER_LEFT);
        fileHeader.getChildren().addAll(
                iconLabel,
                fileInfo
        );

        // Кнопка скачивания
        Button downloadButton = new Button("↓  Скачать");
        downloadButton.getStyleClass().add(
                "attachment-download-button"
        );

        downloadButton.setOnAction(event ->
                downloadHandler.accept(attachment)
        );

        attachmentBox.getChildren().addAll(
                fileHeader,
                downloadButton
        );

        attachmentBox.setMaxWidth(380);

        return attachmentBox;
    }

    // Иконка в зависимости от расширения
    private String getFileIcon(String fileName) {

        String name = fileName.toLowerCase(Locale.ROOT);

        if (name.endsWith(".pdf")) {
            return "📕";
        }

        if (name.endsWith(".doc") || name.endsWith(".docx")) {
            return "📘";
        }

        if (name.endsWith(".xls") || name.endsWith(".xlsx")) {
            return "📗";
        }

        if (name.endsWith(".ppt") || name.endsWith(".pptx")) {
            return "📙";
        }

        if (name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".png") || name.endsWith(".gif")) {
            return "🖼";
        }

        if (name.endsWith(".zip") || name.endsWith(".rar")
                || name.endsWith(".7z")) {
            return "🗜";
        }

        if (name.endsWith(".mp3") || name.endsWith(".wav")) {
            return "🎵";
        }

        if (name.endsWith(".mp4") || name.endsWith(".avi")
                || name.endsWith(".mkv")) {
            return "🎬";
        }

        if (name.endsWith(".txt")) {
            return "📄";
        }

        return "📎";
    }


// =====================================
// КОНТЕКСТНОЕ МЕНЮ СООБЩЕНИЯ
// =====================================

    private void createContextMenu(
            MessageResponse message,
            boolean ownMessage
    ) {
        applyScenePopupStyles();

        MenuItem replyItem = new MenuItem("↩   Ответить");
        replyItem.setOnAction(event ->
                replyHandler.accept(message)
        );

        ContextMenu contextMenu = new ContextMenu(replyItem);
        contextMenu.getStyleClass().add("message-context-menu");

        if (ownMessage) {
            MenuItem editItem = new MenuItem("✎   Редактировать");
            MenuItem deleteItem = new MenuItem("⌫   Удалить");

            deleteItem.getStyleClass().add("danger-menu-item");

            editItem.setOnAction(event ->
                    showEditDialog(message)
            );

            deleteItem.setOnAction(event ->
                    showDeleteConfirmation(message)
            );

            contextMenu.getItems().addAll(
                    new SeparatorMenuItem(),
                    editItem,
                    deleteItem
            );
        }

        setContextMenu(contextMenu);
    }


// =====================================
// ОКНО РЕДАКТИРОВАНИЯ
// =====================================

    private void showEditDialog(MessageResponse message) {
        Dialog<String> dialog = new Dialog<>();

        dialog.setTitle("Редактирование сообщения");
        dialog.setHeaderText("Изменить сообщение");

        applyPopupStyles(dialog);

        Label description = new Label(
                "Внеси необходимые изменения:"
        );

        TextArea textArea = new TextArea(
                message.getContent() != null
                        ? message.getContent()
                        : ""
        );

        textArea.setPromptText("Введите текст сообщения...");
        textArea.setWrapText(true);
        textArea.setPrefRowCount(5);
        textArea.setPrefColumnCount(35);

        VBox content = new VBox(12, description, textArea);
        content.setPrefWidth(390);

        dialog.getDialogPane().setContent(content);

        ButtonType saveButton = new ButtonType(
                "Сохранить",
                ButtonBar.ButtonData.OK_DONE
        );

        ButtonType cancelButton = new ButtonType(
                "Отмена",
                ButtonBar.ButtonData.CANCEL_CLOSE
        );

        dialog.getDialogPane().getButtonTypes().setAll(
                saveButton,
                cancelButton
        );

        dialog.setResultConverter(button ->
                button == saveButton ? textArea.getText() : null
        );

        dialog.setOnShown(event -> textArea.requestFocus());

        Optional<String> result = dialog.showAndWait();

        if (result.isEmpty()) {
            return;
        }

        String newContent = result.get().trim();

        if (newContent.isEmpty()) {
            showError("Сообщение не может быть пустым.");
            return;
        }

        if (newContent.equals(message.getContent())) {
            return;
        }

        MessageResponse updatedMessage = new MessageResponse();

        updatedMessage.setId(message.getId());
        updatedMessage.setChatId(message.getChatId());
        updatedMessage.setSenderId(message.getSenderId());
        updatedMessage.setSenderUsername(
                message.getSenderUsername()
        );
        updatedMessage.setContent(newContent);
        updatedMessage.setCreatedAt(message.getCreatedAt());

        editHandler.accept(updatedMessage);
    }


// =====================================
// ПОДТВЕРЖДЕНИЕ УДАЛЕНИЯ
// =====================================

    private void showDeleteConfirmation(MessageResponse message) {
        Alert confirmation = new Alert(
                Alert.AlertType.CONFIRMATION
        );

        confirmation.setTitle("Удаление сообщения");
        confirmation.setHeaderText("Удалить это сообщение?");
        confirmation.setContentText(
                "После удаления сообщение исчезнет из чата."
        );

        applyPopupStyles(confirmation);

        ButtonType deleteButton = new ButtonType(
                "Удалить",
                ButtonBar.ButtonData.OK_DONE
        );

        ButtonType cancelButton = new ButtonType(
                "Отмена",
                ButtonBar.ButtonData.CANCEL_CLOSE
        );

        confirmation.getButtonTypes().setAll(
                cancelButton,
                deleteButton
        );

        confirmation.setOnShown(event -> {
            Button button = (Button) confirmation
                    .getDialogPane()
                    .lookupButton(deleteButton);

            if (button != null) {
                button.getStyleClass().add("danger-button");
            }
        });

        Optional<ButtonType> result = confirmation.showAndWait();

        if (result.isPresent() && result.get() == deleteButton) {
            deleteHandler.accept(message);
        }
    }


// =====================================
// ОКНО ОШИБКИ
// =====================================

    private void showError(String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("Ошибка");
        alert.setHeaderText("Не удалось выполнить действие");
        alert.setContentText(text);

        applyPopupStyles(alert);

        alert.showAndWait();
    }


// =====================================
// ПОДКЛЮЧЕНИЕ СТИЛЕЙ
// =====================================

    private String getPopupStylesheet() {
        return Objects.requireNonNull(
                getClass().getResource("/css/popup-windows.css"),
                "Не найден файл /css/popup-windows.css"
        ).toExternalForm();
    }

    private void applyScenePopupStyles() {
        if (getScene() == null) {
            return;
        }

        String stylesheet = getPopupStylesheet();

        if (!getScene().getStylesheets().contains(stylesheet)) {
            getScene().getStylesheets().add(stylesheet);
        }
    }

    private void applyPopupStyles(Dialog<?> dialog) {
        String stylesheet = getPopupStylesheet();

        dialog.getDialogPane().getStylesheets().add(stylesheet);
        dialog.getDialogPane().getStyleClass().add("popup-dialog");

        if (getScene() != null && getScene().getWindow() != null) {
            dialog.initOwner(getScene().getWindow());
        }
    }


    private MenuItem createMenuItem(
            String icon,
            String text,
            boolean danger
    ) {
        MenuItem item = new MenuItem(text);

        Label iconLabel = new Label(icon);
        iconLabel.getStyleClass().add(
                danger ? "menu-danger-icon" : "menu-icon"
        );

        item.setGraphic(iconLabel);

        return item;
    }
}


