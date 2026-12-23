
package com.messenger.client.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.messenger.client.model.AuthResponse;
import com.messenger.client.model.LoginRequest;

import java.net.http.HttpResponse;

public class AuthService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public AuthResponse login(String username, String password)
            throws Exception {

        LoginRequest loginRequest =
                new LoginRequest(username, password);

        String json = objectMapper.writeValueAsString(loginRequest);

        HttpResponse<String> response = ApiClient.post(
                "/api/auth/login",
                json
        );

        if (response.statusCode() == 200) {
            return objectMapper.readValue(
                    response.body(),
                    AuthResponse.class
            );
        }

        if (response.statusCode() == 401) {
            throw new Exception("Неверный логин или пароль");
        }

        throw new Exception(
                getErrorMessage(response, "Ошибка входа.")
        );
    }

    public void register(
            String username,
            String email,
            String password
    ) throws Exception {

        ObjectNode request = objectMapper.createObjectNode();

        request.put("username", username);
        request.put("email", email);
        request.put("password", password);

        HttpResponse<String> response = ApiClient.post(
                "/api/auth/register",
                objectMapper.writeValueAsString(request)
        );

        int status = response.statusCode();

        if (status == 200 || status == 201) {
            return;
        }

        if (status == 409) {
            throw new Exception(
                    getErrorMessage(
                            response,
                            "Пользователь с таким именем или email уже существует."
                    )
            );
        }

        throw new Exception(
                getErrorMessage(response, "Ошибка регистрации.")
        );
    }

    private String getErrorMessage(
            HttpResponse<String> response,
            String fallback
    ) {
        try {
            JsonNode root = objectMapper.readTree(response.body());

            JsonNode message = root.get("message");

            if (message != null
                    && !message.isNull()
                    && !message.asText().isBlank()) {
                return message.asText();
            }

        } catch (Exception ignored) {
            // Если ответ не является JSON, используем запасное сообщение.
        }

        return fallback;
    }
}
