package com.booking.service;

import com.booking.model.Room;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;

public class WeekendPremiumPricingStrategy implements PricingStrategy {

    private static final BigDecimal WEEKEND_MULTIPLIER = new BigDecimal("1.25");

    @Override
    public BigDecimal calculateTotalPrice(Room room, LocalDate checkIn, LocalDate checkOut) {
        var total = BigDecimal.ZERO;
        var date = checkIn;

        while (date.isBefore(checkOut)) {
            var day = date.getDayOfWeek();
            if (day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY) {
                total = total.add(room.pricePerNight().multiply(WEEKEND_MULTIPLIER));
            } else {
                total = total.add(room.pricePerNight());
            }
            date = date.plusDays(1);
        }

        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
