
package com.messenger.client.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.messenger.client.model.UserResponse;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public class UserService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<UserResponse> searchUsers(String query) throws Exception {

        String encodedQuery = URLEncoder.encode(
                query,
                StandardCharsets.UTF_8
        );

        HttpResponse<String> response = ApiClient.get(
                "/api/users/search?query=" + encodedQuery
        );

        if (response.statusCode() == 200) {
            UserResponse[] users = objectMapper.readValue(
                    response.body(),
                    UserResponse[].class
            );

            return Arrays.asList(users);
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Ошибка поиска пользователей. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }

    public Long getCurrentUserId() throws Exception {

        HttpResponse<String> response = ApiClient.get("/api/users/me");

        if (response.statusCode() == 200) {
            UserResponse user = objectMapper.readValue(
                    response.body(),
                    UserResponse.class
            );

            return user.getId();
        }

        if (response.statusCode() == 401) {
            throw new Exception("Сессия истекла. Войдите снова.");
        }

        throw new Exception(
                "Не удалось получить текущего пользователя. Код: "
                        + response.statusCode()
                        + ", ответ: " + response.body()
        );
    }
}
