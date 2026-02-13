package com.booking.service;

import com.booking.model.Room;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface RoomService {

    void addRoom(Room room);

    List<Room> listAllRooms();

    List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut);

    List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut, BigDecimal maxPrice);

    List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut,
                                   BigDecimal minPrice, BigDecimal maxPrice);
}
