
package com.messenger.client.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

public class WebSocketService {

    private static final String WS_URL = "wss://messenger-server-82cm.onrender.com/ws";
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile WebSocket webSocket;
    private volatile boolean stompConnected = false;

    private final StringBuilder frameBuffer = new StringBuilder();

    private Consumer<String> messageHandler;
    private Consumer<String> readHandler;
    private Consumer<String> chatHandler;
    private Consumer<String> presenceHandler;
    private Consumer<String> errorHandler;

    private Runnable connectedHandler;

    public WebSocketService() {
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    // Подключение
    public CompletableFuture<Void> connect(
            String token,
            Consumer<String> onMessage,
            Consumer<String> onError,
            Runnable onConnected
    ) {
        this.messageHandler = onMessage;
        this.errorHandler = onError;
        this.connectedHandler = onConnected;

        WebSocket.Listener listener = new WebSocket.Listener() {

            @Override
            public void onOpen(WebSocket webSocket) {

                WebSocketService.this.webSocket = webSocket;

                webSocket.request(1);

                String connectFrame =
                        "CONNECT\n" +
                                "accept-version:1.2\n" +
                                "heart-beat:0,0\n" +
                                "Authorization:Bearer " + token + "\n" +
                                "\n" +
                                "\0";

                webSocket.sendText(connectFrame, true);
            }

            @Override
            public CompletionStage<?> onText(
                    WebSocket webSocket,
                    CharSequence data,
                    boolean last
            ) {
                synchronized (frameBuffer) {
                    frameBuffer.append(data);

                    if (last) {
                        processFrames();
                    }
                }

                webSocket.request(1);

                return CompletableFuture.completedFuture(null);
            }

            @Override
            public CompletionStage<?> onClose(
                    WebSocket webSocket,
                    int statusCode,
                    String reason
            ) {
                stompConnected = false;
                WebSocketService.this.webSocket = null;

                reportError("Соединение закрыто: " + reason);

                return CompletableFuture.completedFuture(null);
            }

            @Override
            public void onError(
                    WebSocket webSocket,
                    Throwable error
            ) {
                stompConnected = false;
                reportError(error.getMessage());
            }
        };

        return httpClient.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(URI.create(WS_URL), listener)
                .thenApply(socket -> null);
    }

    // Установка обработчика уведомлений о прочтении
    public void setReadHandler(Consumer<String> readHandler) {
        this.readHandler = readHandler;
    }

    // Установка обработчика уведомлений о присутствии
    public void setPresenceHandler(Consumer<String> handler) {
        this.presenceHandler = handler;
    }

    // Установка обработчика обновлений списка чатов
    public void setChatHandler(Consumer<String> chatHandler) {
        this.chatHandler = chatHandler;
    }

    // Подписка на изменения статусов пользователей
    public void subscribePresence() {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String frame =
                "SUBSCRIBE\n" +
                        "id:presence-subscription\n" +
                        "destination:/topic/presence\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(frame, true);
    }

    // Отписка от изменений статусов пользователей
    public void unsubscribePresence() {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String frame =
                "UNSUBSCRIBE\n" +
                        "id:presence-subscription\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(frame, true);
    }

    // Обработка STOMP-кадров
    private void processFrames() {

        int frameEnd;

        while ((frameEnd = frameBuffer.indexOf("\0")) != -1) {

            String frame = frameBuffer.substring(0, frameEnd);
            frameBuffer.delete(0, frameEnd + 1);

            frame = frame.trim();

            if (frame.isEmpty()) {
                continue;
            }

            if (frame.startsWith("CONNECTED")) {

                stompConnected = true;

                if (connectedHandler != null) {
                    connectedHandler.run();
                }

            } else if (frame.startsWith("MESSAGE")) {

                int bodyStart = frame.indexOf("\n\n");

                if (bodyStart == -1) {
                    continue;
                }

                String headers = frame.substring(0, bodyStart);
                String body = frame.substring(bodyStart + 2);

                // Получаем destination из заголовков STOMP
                String destination = null;

                for (String header : headers.split("\n")) {

                    header = header.trim();

                    if (header.startsWith("destination:")) {
                        destination = header
                                .substring("destination:".length())
                                .trim();

                        break;
                    }
                }

                // Уведомления о статусах пользователей
                if ("/topic/presence".equals(destination)) {

                    if (presenceHandler != null) {
                        presenceHandler.accept(body);
                    }

                    // Уведомления об изменениях списка чатов
                } else if (destination != null
                        && destination.startsWith("/topic/users/")
                        && destination.endsWith("/chats")) {
                    if (chatHandler != null) {
                        chatHandler.accept(body);
                    }

                    // Уведомления о прочтении сообщений
                } else if (destination != null
                        && destination.startsWith("/topic/chats/")
                        && destination.endsWith("/read")) {

                    if (readHandler != null) {
                        readHandler.accept(body);
                    }

                    // Обычные сообщения чата
                } else {

                    if (messageHandler != null) {
                        messageHandler.accept(body);
                    }
                }

            } else if (frame.startsWith("ERROR")) {

                reportError(frame);
            }
        }
    }

    // Передача ошибки обработчику
    private void reportError(String error) {

        if (errorHandler != null) {
            errorHandler.accept(error);
        }
    }

    // Подписка на обычные сообщения
    public void subscribe(Long chatId) {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String subscribeFrame =
                "SUBSCRIBE\n" +
                        "id:chat-" + chatId + "\n" +
                        "destination:/topic/chats/" + chatId + "\n" +
                        "ack:auto\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(subscribeFrame, true);

        subscribeRead(chatId);
    }

    // Подписка на уведомления о прочтении
    public void subscribeRead(Long chatId) {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String subscribeFrame =
                "SUBSCRIBE\n" +
                        "id:chat-read-" + chatId + "\n" +
                        "destination:/topic/chats/" + chatId + "/read\n" +
                        "ack:auto\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(subscribeFrame, true);
    }

    // Отписка от чата
    public void unsubscribe(Long chatId) {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String unsubscribeChat =
                "UNSUBSCRIBE\n" +
                        "id:chat-" + chatId + "\n" +
                        "\n" +
                        "\0";

        String unsubscribeRead =
                "UNSUBSCRIBE\n" +
                        "id:chat-read-" + chatId + "\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(unsubscribeChat, true);
        webSocket.sendText(unsubscribeRead, true);
    }

    // Подписка на обновления списка чатов
    public void subscribeChats(Long userId) {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String subscribeFrame =
                "SUBSCRIBE\n" +
                        "id:user-chats\n" +
                        "destination:/topic/users/" + userId + "/chats\n" +
                        "ack:auto\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(subscribeFrame, true);
    }

    // Отписка от обновлений списка чатов
    public void unsubscribeChats() {

        if (webSocket == null || !stompConnected) {
            return;
        }

        String unsubscribeFrame =
                "UNSUBSCRIBE\n" +
                        "id:user-chats\n" +
                        "\n" +
                        "\0";

        webSocket.sendText(unsubscribeFrame, true);
    }

    // Отправка сообщения
    public CompletableFuture<Void> sendMessage(
            Long chatId,
            String content
    ) {
        return sendMessage(chatId, content, null);
    }

    // Отправка сообщения с ответом
    public CompletableFuture<Void> sendMessage(
            Long chatId,
            String content,
            Long replyToMessageId
    ) {

        if (webSocket == null || !stompConnected) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("WebSocket не подключён")
            );
        }

        try {

            WebSocketMessageRequest request =
                    new WebSocketMessageRequest(
                            chatId,
                            content,
                            replyToMessageId
                    );

            String json = objectMapper.writeValueAsString(request);

            int contentLength = json.getBytes(
                    StandardCharsets.UTF_8
            ).length;

            String sendFrame =
                    "SEND\n" +
                            "destination:/app/chats.send\n" +
                            "content-type:application/json\n" +
                            "content-length:" + contentLength + "\n" +
                            "\n" +
                            json +
                            "\0";

            return webSocket.sendText(sendFrame, true)
                    .thenApply(socket -> null);

        } catch (Exception e) {

            return CompletableFuture.failedFuture(e);
        }
    }

    // DTO для отправки сообщения
    private record WebSocketMessageRequest(
            Long chatId,
            String content,
            Long replyToMessageId
    ) {}

    // Отключение
    public void disconnect() {

        stompConnected = false;

        if (webSocket != null) {

            WebSocket socket = webSocket;
            webSocket = null;

            String disconnectFrame =
                    "DISCONNECT\n" +
                            "\n" +
                            "\0";

            socket.sendText(disconnectFrame, true)
                    .thenCompose(ws ->
                            ws.sendClose(
                                    WebSocket.NORMAL_CLOSURE,
                                    "Client disconnected"
                            )
                    );
        }
    }
}
