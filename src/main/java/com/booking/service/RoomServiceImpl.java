package com.booking.service;

import com.booking.model.City;
import com.booking.model.Room;
import com.booking.repository.BookingRepository;
import com.booking.repository.RoomRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class RoomServiceImpl implements RoomService {

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;

    public RoomServiceImpl(RoomRepository roomRepository, BookingRepository bookingRepository) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    public void addRoom(Room room) {
        if (room.city() != City.BUDAPEST) {
            throw new IllegalArgumentException("Only Budapest rooms are allowed");
        }
        roomRepository.save(room);
    }

    @Override
    public List<Room> listAllRooms() {
        return roomRepository.findAll();
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut) {
        return roomRepository.findAll().stream()
                .filter(room -> !bookingRepository.hasOverlappingBooking(room.id(), checkIn, checkOut))
                .toList();
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut, BigDecimal maxPrice) {
        return roomRepository.findAll().stream()
                .filter(room -> room.pricePerNight().compareTo(maxPrice) <= 0)
                .filter(room -> !bookingRepository.hasOverlappingBooking(room.id(), checkIn, checkOut))
                .toList();
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut,
                                          BigDecimal minPrice, BigDecimal maxPrice) {
        return roomRepository.findAll().stream()
                .filter(room -> room.pricePerNight().compareTo(minPrice) >= 0
                             && room.pricePerNight().compareTo(maxPrice) <= 0)
                .filter(room -> !bookingRepository.hasOverlappingBooking(room.id(), checkIn, checkOut))
                .toList();
    }
}
