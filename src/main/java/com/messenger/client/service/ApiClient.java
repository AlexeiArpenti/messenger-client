
package com.messenger.client.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.UUID;

public class ApiClient {

    private static final String BASE_URL = "https://messenger-server-82cm.onrender.com";
    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // POST без авторизации (регистрация и вход)
    public static HttpResponse<String> post(
            String endpoint,
            String json
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // POST с авторизацией (отправка сообщений)
    public static HttpResponse<String> postAuthenticated(
            String endpoint,
            String json
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header("Content-Type", "application/json")
                .header(
                        "Authorization",
                        "Bearer " + SessionManager.getToken()
                )
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // GET с авторизацией
    public static HttpResponse<String> get(
            String endpoint
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header(
                        "Authorization",
                        "Bearer " + SessionManager.getToken()
                )
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // PUT с авторизацией
    public static HttpResponse<String> putAuthenticated(
            String endpoint,
            String json
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header("Content-Type", "application/json")
                .header(
                        "Authorization",
                        "Bearer " + SessionManager.getToken()
                )
                .timeout(Duration.ofSeconds(15))
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // DELETE с авторизацией
    public static HttpResponse<String> deleteAuthenticated(
            String endpoint
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header(
                        "Authorization",
                        "Bearer " + SessionManager.getToken()
                )
                .timeout(Duration.ofSeconds(15))
                .DELETE()
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Загрузка файла на сервер
    public static HttpResponse<String> uploadFile(
            String endpoint,
            Path file
    ) throws Exception {

        if (!Files.exists(file) || !Files.isRegularFile(file)) {
            throw new IOException("Файл не найден.");
        }

        long fileSize = Files.size(file);

        if (fileSize == 0) {
            throw new IOException("Нельзя отправить пустой файл.");
        }

        if (fileSize > MAX_FILE_SIZE) {
            throw new IOException(
                    "Размер файла превышает допустимые 100 МБ."
            );
        }

        String boundary = "----MessengerBoundary" + UUID.randomUUID();

        String originalFileName = file.getFileName().toString();

        // ASCII-имя для совместимости
        String fallbackFileName = originalFileName
                .replaceAll("[^a-zA-Z0-9._-]", "_")
                .replace("\"", "_")
                .replace("\\", "_");

        if (fallbackFileName.isBlank()) {
            fallbackFileName = "file";
        }

        // UTF-8 имя файла
        String encodedFileName = URLEncoder
                .encode(originalFileName, StandardCharsets.UTF_8)
                .replace("+", "%20");

        String contentType = Files.probeContentType(file);

        if (contentType == null) {
            contentType = "application/octet-stream";
        }

        String prefix =
                "--" + boundary + "\r\n" +
                        "Content-Disposition: form-data; name=\"file\"; " +
                        "filename=\"" + fallbackFileName + "\"; " +
                        "filename*=UTF-8''" + encodedFileName + "\r\n" +
                        "Content-Type: " + contentType + "\r\n" +
                        "\r\n";

        String suffix = "\r\n--" + boundary + "--\r\n";

        HttpRequest.BodyPublisher body =
                HttpRequest.BodyPublishers.concat(
                        HttpRequest.BodyPublishers.ofString(prefix),
                        HttpRequest.BodyPublishers.ofFile(file),
                        HttpRequest.BodyPublishers.ofString(suffix)
                );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + endpoint))
                .header(
                        "Authorization",
                        "Bearer " + SessionManager.getToken()
                )
                .header(
                        "Content-Type",
                        "multipart/form-data; boundary=" + boundary
                )
                .timeout(Duration.ofMinutes(5))
                .POST(body)
                .build();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Скачивание файла с сервера
    public static Path downloadFile(
            String endpoint,
            Path destination
    ) throws Exception {

        Path absoluteDestination = destination.toAbsolutePath();

        Path parent = absoluteDestination.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporaryFile = absoluteDestination.resolveSibling(
                absoluteDestination.getFileName()
                        + "." + UUID.randomUUID() + ".tmp"
        );

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + endpoint))
                    .header(
                            "Authorization",
                            "Bearer " + SessionManager.getToken()
                    )
                    .timeout(Duration.ofMinutes(5))
                    .GET()
                    .build();

            HttpResponse<Path> response = CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofFile(temporaryFile)
            );

            if (response.statusCode() != 200) {
                throw new IOException(
                        "Не удалось скачать файл. Код: "
                                + response.statusCode()
                );
            }

            Files.move(
                    temporaryFile,
                    absoluteDestination,
                    StandardCopyOption.REPLACE_EXISTING
            );

            return absoluteDestination;

        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }
}
