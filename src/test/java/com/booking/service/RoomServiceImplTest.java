package com.booking.service;

import com.booking.model.City;
import com.booking.model.Room;
import com.booking.repository.InMemoryBookingRepository;
import com.booking.repository.InMemoryRoomRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class RoomServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Budapest");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            LocalDate.of(2026, 1, 15).atStartOfDay(ZONE).toInstant(), ZONE);

    private RoomServiceImpl roomService;
    private BookingServiceImpl bookingService;

    @BeforeEach
    void setUp() {
        var roomRepo = new InMemoryRoomRepository();
        var bookingRepo = new InMemoryBookingRepository();
        roomService = new RoomServiceImpl(roomRepo, bookingRepo);
        bookingService = new BookingServiceImpl(roomRepo, bookingRepo, new DefaultPricingStrategy(), FIXED_CLOCK);
    }

    @Nested
    class AddRoom {

        @Test
        void addsBudapestRoom() {
            var room = new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("100.00"), 2);
            roomService.addRoom(room);

            assertEquals(1, roomService.listAllRooms().size());
            assertEquals("Test Room", roomService.listAllRooms().get(0).name());
        }

        @Test
        void rejectsNonBudapestRoom() {
            var room = new Room("R1", "Vienna Room", City.VIENNA, new BigDecimal("100.00"), 2);
            assertThrows(IllegalArgumentException.class, () -> roomService.addRoom(room));
            assertTrue(roomService.listAllRooms().isEmpty());
        }

        @Test
        void rejectsPragueRoom() {
            var room = new Room("R1", "Prague Room", City.PRAGUE, new BigDecimal("100.00"), 2);
            assertThrows(IllegalArgumentException.class, () -> roomService.addRoom(room));
        }
    }

    @Nested
    class ListAllRooms {

        @Test
        void returnsEmptyWhenNoRoomsAdded() {
            assertTrue(roomService.listAllRooms().isEmpty());
        }

        @Test
        void returnsAllAddedRooms() {
            roomService.addRoom(new Room("R1", "Room A", City.BUDAPEST, new BigDecimal("100.00"), 2));
            roomService.addRoom(new Room("R2", "Room B", City.BUDAPEST, new BigDecimal("150.00"), 3));
            roomService.addRoom(new Room("R3", "Room C", City.BUDAPEST, new BigDecimal("200.00"), 4));

            assertEquals(3, roomService.listAllRooms().size());
        }
    }

    @Nested
    class FindAvailableRooms {

        @BeforeEach
        void addRooms() {
            roomService.addRoom(new Room("R1", "Cheap Room", City.BUDAPEST, new BigDecimal("50.00"), 1));
            roomService.addRoom(new Room("R2", "Mid Room", City.BUDAPEST, new BigDecimal("100.00"), 2));
            roomService.addRoom(new Room("R3", "Expensive Room", City.BUDAPEST, new BigDecimal("200.00"), 4));
        }

        @Test
        void returnsAllRoomsWhenNoneBooked() {
            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
            assertEquals(3, available.size());
        }

        @Test
        void excludesBookedRooms() {
            var user = new com.booking.model.User("U1", "Alice");
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
            assertEquals(2, available.size());
            assertTrue(available.stream().noneMatch(r -> r.id().equals("R1")));
        }

        @Test
        void filtersByMaxPrice() {
            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5),
                    new BigDecimal("100.00"));
            assertEquals(2, available.size());
            assertTrue(available.stream().allMatch(r -> r.pricePerNight().compareTo(new BigDecimal("100.00")) <= 0));
        }

        @Test
        void filtersByPriceRange() {
            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5),
                    new BigDecimal("60.00"), new BigDecimal("150.00"));
            assertEquals(1, available.size());
            assertEquals("R2", available.get(0).id());
        }

        @Test
        void returnsEmptyWhenAllRoomsBooked() {
            var user = new com.booking.model.User("U1", "Alice");
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(user, "R3",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
            assertTrue(available.isEmpty());
        }

        @Test
        void returnsEmptyWhenNoPriceMatch() {
            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5),
                    new BigDecimal("300.00"), new BigDecimal("500.00"));
            assertTrue(available.isEmpty());
        }

        @Test
        void combinesPriceAndAvailabilityFilters() {
            var user = new com.booking.model.User("U1", "Alice");
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var available = roomService.findAvailableRooms(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5),
                    new BigDecimal("100.00"));
            assertEquals(1, available.size());
            assertEquals("R2", available.get(0).id());
        }
    }
}
