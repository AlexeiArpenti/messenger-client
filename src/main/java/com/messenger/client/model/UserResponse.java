package com.messenger.client.model;

public class UserResponse {

    private Long id;
    private String username;
    private String email;
    private String status;

    public UserResponse() {
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return username + " (" + status + ")";
    }
}