package com.booking.model;

import java.math.BigDecimal;

public record Room(String id, String name, City city, BigDecimal pricePerNight, int capacity) {

    public Room {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Room id must not be blank");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Room name must not be blank");
        if (city == null) throw new IllegalArgumentException("City must not be null");
        if (pricePerNight == null || pricePerNight.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Price per night must be positive");
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be positive");
    }
}
