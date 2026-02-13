package com.booking.service;

import com.booking.model.Room;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface PricingStrategy {

    BigDecimal calculateTotalPrice(Room room, LocalDate checkIn, LocalDate checkOut);
}
