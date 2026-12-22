
package com.messenger.client.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.messenger.client.model.MessageResponse;

import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;

public class MessageService {

    private final ObjectMapper objectMapper;

    public MessageService() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    // Получение истории сообщений
    public List<MessageResponse> getMessages(Long chatId) throws Exception {

        HttpResponse<String> response =
                ApiClient.get("/api/chats/" + chatId + "/messages");

        if (response.statusCode() == 200) {
            MessageResponse[] messages =
                    objectMapper.readValue(
                            response.body(),
                            MessageResponse[].class
                    );

            return Arrays.asList(messages);
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось загрузить сообщения. Код: "
                        + response.statusCode()
        );
    }

    // Отметка сообщений как прочитанных
    public void markMessagesAsRead(Long chatId) throws Exception {

        HttpResponse<String> response =
                ApiClient.putAuthenticated(
                        "/api/chats/" + chatId + "/messages/read",
                        ""
                );

        if (response.statusCode() == 204) {
            return;
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось отметить сообщения прочитанными. Код: "
                        + response.statusCode()
                        + ". " + response.body()
        );
    }

    // Отправка сообщения через REST
    public MessageResponse sendMessage(
            Long chatId,
            String content
    ) throws Exception {

        String json = objectMapper.writeValueAsString(
                new SendMessageRequest(content)
        );

        HttpResponse<String> response =
                ApiClient.postAuthenticated(
                        "/api/chats/" + chatId + "/messages",
                        json
                );

        if (response.statusCode() == 200
                || response.statusCode() == 201) {

            return objectMapper.readValue(
                    response.body(),
                    MessageResponse.class
            );
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось отправить сообщение. Код: "
                        + response.statusCode()
                        + ". " + response.body()
        );
    }

    private record SendMessageRequest(String content) {
    }

    // Редактирование сообщения
    public MessageResponse editMessage(
            Long chatId,
            Long messageId,
            String content
    ) throws Exception {

        String json = objectMapper.writeValueAsString(
                new EditMessageRequest(content)
        );

        HttpResponse<String> response =
                ApiClient.putAuthenticated(
                        "/api/chats/" + chatId
                                + "/messages/" + messageId,
                        json
                );

        if (response.statusCode() == 200) {
            return objectMapper.readValue(
                    response.body(),
                    MessageResponse.class
            );
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла.");
        }

        throw new Exception(
                "Ошибка редактирования: "
                        + response.statusCode()
                        + ". " + response.body()
        );
    }

    // Удаление сообщения
    public void deleteMessage(
            Long chatId,
            Long messageId
    ) throws Exception {

        HttpResponse<String> response =
                ApiClient.deleteAuthenticated(
                        "/api/chats/" + chatId
                                + "/messages/" + messageId
                );

        if (response.statusCode() == 204) {
            return;
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла.");
        }

        throw new Exception(
                "Ошибка удаления: "
                        + response.statusCode()
                        + ". " + response.body()
        );
    }

    private record EditMessageRequest(String content) {
    }
}
