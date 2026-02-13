package com.booking.service;

import com.booking.model.Room;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DefaultPricingStrategy implements PricingStrategy {

    @Override
    public BigDecimal calculateTotalPrice(Room room, LocalDate checkIn, LocalDate checkOut) {
        var nights = checkIn.until(checkOut).getDays();
        return room.pricePerNight().multiply(BigDecimal.valueOf(nights));
    }
}
