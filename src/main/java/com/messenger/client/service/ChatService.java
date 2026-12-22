
package com.messenger.client.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.messenger.client.model.ChatResponse;
import java.util.Map;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import com.messenger.client.model.ChatMemberResponse;

public class ChatService {

    private final ObjectMapper objectMapper;

    public ChatService() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    public List<ChatResponse> getChats() throws Exception {

        HttpResponse<String> response =
                ApiClient.get("/api/chats");

        if (response.statusCode() == 200) {

            ChatResponse[] chats = objectMapper.readValue(
                    response.body(),
                    ChatResponse[].class
            );

            return Arrays.asList(chats);
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось получить чаты. Код: " +
                        response.statusCode()
        );
    }

    public ChatResponse createPrivateChat(Long secondUserId) throws Exception {

        String json = objectMapper.writeValueAsString(
                Map.of("secondUserId", secondUserId)
        );

        HttpResponse<String> response = ApiClient.postAuthenticated(
                "/api/chats/private",
                json
        );

        if (response.statusCode() == 201 || response.statusCode() == 200) {
            return objectMapper.readValue(
                    response.body(),
                    ChatResponse.class
            );
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось создать личный чат. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }

    public void hideChat(Long chatId) throws Exception {

        HttpResponse<String> response =
                ApiClient.deleteAuthenticated(
                        "/api/chats/" + chatId + "/hide"
                );

        if (response.statusCode() == 204) {
            return;
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось удалить чат у себя. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }

    public void deleteChatForEveryone(Long chatId) throws Exception {

        HttpResponse<String> response =
                ApiClient.deleteAuthenticated(
                        "/api/chats/" + chatId + "/delete-for-everyone"
                );

        if (response.statusCode() == 204) {
            return;
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось удалить чат для всех. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );


    }

    public ChatResponse createGroupChat(
            String name,
            List<Long> memberIds
    ) throws Exception {

        Map<String, Object> requestBody = Map.of(
                "name", name,
                "memberIds", memberIds
        );

        String json = objectMapper.writeValueAsString(requestBody);

        HttpResponse<String> response = ApiClient.postAuthenticated(
                "/api/chats/group",
                json
        );

        if (response.statusCode() == 201 || response.statusCode() == 200) {
            return objectMapper.readValue(
                    response.body(),
                    ChatResponse.class
            );
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось создать группу. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }

    public void addMembersToGroup(
            Long chatId,
            List<Long> memberIds
    ) throws Exception {

        String json = objectMapper.writeValueAsString(memberIds);

        HttpResponse<String> response = ApiClient.postAuthenticated(
                "/api/chats/" + chatId + "/members",
                json
        );

        if (response.statusCode() == 200
                || response.statusCode() == 204) {
            return;
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Ошибка добавления участников. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }


    public List<ChatMemberResponse> getChatMembers(Long chatId)
            throws Exception {

        HttpResponse<String> response = ApiClient.get(
                "/api/chats/" + chatId + "/members"
        );

        if (response.statusCode() == 200) {
            ChatMemberResponse[] members = objectMapper.readValue(
                    response.body(),
                    ChatMemberResponse[].class
            );

            return Arrays.asList(members);
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось получить участников группы. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }


}
