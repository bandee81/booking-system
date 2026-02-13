package com.booking.model;

public record User(String id, String name) {

    public User {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("User id must not be blank");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("User name must not be blank");
    }
}
