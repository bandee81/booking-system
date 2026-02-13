package com.booking.repository;

import com.booking.model.Booking;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository {

    void save(Booking booking);

    Optional<Booking> findById(String id);

    List<Booking> findByUserId(String userId);

    boolean hasOverlappingBooking(String roomId, LocalDate checkIn, LocalDate checkOut);
}
