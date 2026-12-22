
package com.messenger.client.service;

public class SessionManager {

    private static String token;
    private static String username;

    public static void saveSession(String jwt, String user) {
        token = jwt;
        username = user;
    }

    public static String getToken() {
        return token;
    }

    public static String getUsername() {
        return username;
    }

    public static boolean isAuthenticated() {
        return token != null && !token.isBlank();
    }

    public static void clearSession() {
        token = null;
        username = null;
    }
}
