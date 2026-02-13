package com.booking.service;

import com.booking.model.Booking;
import com.booking.model.User;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public interface BookingService {

    Booking bookRoom(User user, String roomId, LocalDate checkIn, LocalDate checkOut, int numberOfGuests);

    void cancelBooking(String bookingId);

    List<Booking> getBookingHistory(String userId);

    List<Booking> getBookingHistory(String userId, Comparator<Booking> sortBy);

    List<Booking> getBookingHistoryByDate(String userId, LocalDate date);

    List<Booking> getBookingHistoryByPeriod(String userId, LocalDate from, LocalDate to);

    List<Booking> getBookingHistoryByPrice(String userId, BigDecimal minPrice, BigDecimal maxPrice);

    void printBookingHistory(String userId);
}
