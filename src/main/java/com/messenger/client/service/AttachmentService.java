
package com.messenger.client.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.messenger.client.model.AttachmentResponse;

import java.net.http.HttpResponse;
import java.nio.file.Path;

public class AttachmentService {

    private final ObjectMapper objectMapper;

    public AttachmentService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    // Загрузка вложения к сообщению
    public AttachmentResponse uploadFile(
            Long chatId,
            Long messageId,
            Path file
    ) throws Exception {

        String endpoint = "/api/chats/" + chatId
                + "/messages/" + messageId + "/attachments";

        HttpResponse<String> response =
                ApiClient.uploadFile(endpoint, file);

        if (response.statusCode() != 200
                && response.statusCode() != 201) {
            throw new RuntimeException(
                    "Ошибка загрузки файла: " + response.statusCode()
                            + "\n" + response.body()
            );
        }

        return objectMapper.readValue(
                response.body(),
                AttachmentResponse.class
        );
    }

    // Скачивание вложения
    public Path downloadFile(
            Long chatId,
            Long attachmentId,
            Path destination
    ) throws Exception {

        String endpoint = "/api/chats/" + chatId
                + "/attachments/" + attachmentId;

        return ApiClient.downloadFile(endpoint, destination);
    }
}
