package com.booking.model;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@ToString
@EqualsAndHashCode
@Builder(toBuilder = true)
public final class Booking {

    @Builder.Default
    private final String id = UUID.randomUUID().toString();

    @NonNull
    private final User user;

    @NonNull
    private final Room room;

    @NonNull
    private final LocalDate checkIn;

    @NonNull
    private final LocalDate checkOut;

    private final int numberOfGuests;
    private final BigDecimal totalPrice;

    @Builder.Default
    private final LocalDateTime createdAt = LocalDateTime.now();

    private final boolean cancelled;

    Booking(String id, @NonNull User user, @NonNull Room room,
            @NonNull LocalDate checkIn, @NonNull LocalDate checkOut,
            int numberOfGuests, BigDecimal totalPrice, LocalDateTime createdAt,
            boolean cancelled) {
        if (!checkOut.isAfter(checkIn))
            throw new IllegalArgumentException("Check-out must be after check-in (minimum stay is 1 day)");
        if (numberOfGuests <= 0)
            throw new IllegalArgumentException("Number of guests must be positive");

        this.id = id != null ? id : UUID.randomUUID().toString();
        this.user = user;
        this.room = room;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.numberOfGuests = numberOfGuests;
        this.totalPrice = totalPrice;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
        this.cancelled = cancelled;
    }

    public long getNumberOfNights() {
        return checkIn.until(checkOut).getDays();
    }

    public Booking withCancelled() {
        return toBuilder().cancelled(true).build();
    }

    public boolean overlapsWith(LocalDate from, LocalDate to) {
        return checkIn.isBefore(to) && checkOut.isAfter(from);
    }
}
