package com.booking.repository;

import com.booking.model.Booking;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryBookingRepository implements BookingRepository {

    private final Map<String, Booking> bookings = new ConcurrentHashMap<>();

    @Override
    public void save(Booking booking) {
        bookings.put(booking.getId(), booking);
    }

    @Override
    public Optional<Booking> findById(String id) {
        return Optional.ofNullable(bookings.get(id));
    }

    @Override
    public List<Booking> findByUserId(String userId) {
        return bookings.values().stream()
                .filter(b -> b.getUser().id().equals(userId))
                .toList();
    }

    @Override
    public boolean hasOverlappingBooking(String roomId, LocalDate checkIn, LocalDate checkOut) {
        return bookings.values().stream()
                .filter(b -> b.getRoom().id().equals(roomId) && !b.isCancelled())
                .anyMatch(b -> b.overlapsWith(checkIn, checkOut));
    }
}
