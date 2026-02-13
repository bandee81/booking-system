package com.booking.service;

import com.booking.exception.BookingNotFoundException;
import com.booking.exception.RoomNotAvailableException;
import com.booking.exception.RoomNotFoundException;
import com.booking.model.Booking;
import com.booking.model.User;
import com.booking.repository.BookingRepository;
import com.booking.repository.RoomRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class BookingServiceImpl implements BookingService {

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final PricingStrategy pricingStrategy;
    private final Clock clock;

    public BookingServiceImpl(RoomRepository roomRepository, BookingRepository bookingRepository,
                              PricingStrategy pricingStrategy, Clock clock) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.pricingStrategy = pricingStrategy;
        this.clock = clock;
    }

    @Override
    public synchronized Booking bookRoom(User user, String roomId, LocalDate checkIn, LocalDate checkOut,
                                         int numberOfGuests) {
        var today = LocalDate.now(clock);
        if (checkIn.isBefore(today)) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }

        var room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (numberOfGuests > room.capacity()) {
            throw new IllegalArgumentException(
                    "Number of guests (%d) exceeds room capacity (%d)".formatted(numberOfGuests, room.capacity()));
        }

        if (bookingRepository.hasOverlappingBooking(roomId, checkIn, checkOut)) {
            throw new RoomNotAvailableException(roomId);
        }

        var totalPrice = pricingStrategy.calculateTotalPrice(room, checkIn, checkOut);

        var booking = Booking.builder()
                .user(user)
                .room(room)
                .checkIn(checkIn)
                .checkOut(checkOut)
                .numberOfGuests(numberOfGuests)
                .totalPrice(totalPrice)
                .createdAt(LocalDateTime.now(clock))
                .build();

        bookingRepository.save(booking);
        return booking;
    }

    @Override
    public synchronized void cancelBooking(String bookingId) {
        var booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException(bookingId));

        var cancelled = booking.withCancelled();
        bookingRepository.save(cancelled);
    }

    @Override
    public List<Booking> getBookingHistory(String userId) {
        return bookingRepository.findByUserId(userId);
    }

    @Override
    public List<Booking> getBookingHistory(String userId, Comparator<Booking> sortBy) {
        return bookingRepository.findByUserId(userId).stream()
                .sorted(sortBy)
                .toList();
    }

    @Override
    public List<Booking> getBookingHistoryByDate(String userId, LocalDate date) {
        return bookingRepository.findByUserId(userId).stream()
                .filter(b -> !b.getCheckIn().isAfter(date) && !b.getCheckOut().isBefore(date))
                .toList();
    }

    @Override
    public List<Booking> getBookingHistoryByPeriod(String userId, LocalDate from, LocalDate to) {
        return bookingRepository.findByUserId(userId).stream()
                .filter(b -> b.overlapsWith(from, to))
                .toList();
    }

    @Override
    public List<Booking> getBookingHistoryByPrice(String userId, BigDecimal minPrice, BigDecimal maxPrice) {
        return bookingRepository.findByUserId(userId).stream()
                .filter(b -> b.getTotalPrice().compareTo(minPrice) >= 0
                          && b.getTotalPrice().compareTo(maxPrice) <= 0)
                .toList();
    }

    @Override
    public void printBookingHistory(String userId) {
        var history = bookingRepository.findByUserId(userId).stream()
                .sorted(Comparator.comparing(Booking::getCheckIn))
                .toList();

        if (history.isEmpty()) {
            System.out.println("No bookings found for user: " + userId);
            return;
        }

        System.out.println("=== Booking History ===");
        System.out.printf("%-12s %-12s %-15s %-12s %-12s %-8s %-8s %-10s %-10s%n",
                "Booking ID", "Booked On", "Room", "Check-in", "Check-out", "Nights", "Guests", "Price", "Status");
        System.out.println("-".repeat(99));

        for (var b : history) {
            System.out.printf("%-12s %-12s %-15s %-12s %-12s %-8d %-8d %-10s %-10s%n",
                    b.getId().substring(0, 8) + "..",
                    b.getCreatedAt().toLocalDate(),
                    b.getRoom().name(),
                    b.getCheckIn(),
                    b.getCheckOut(),
                    b.getNumberOfNights(),
                    b.getNumberOfGuests(),
                    b.getTotalPrice(),
                    b.isCancelled() ? "CANCELLED" : "ACTIVE");
        }
        System.out.println("=".repeat(99));
    }
}
