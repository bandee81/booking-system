package com.booking.repository;

import com.booking.model.Booking;
import com.booking.model.City;
import com.booking.model.Room;
import com.booking.model.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryBookingRepositoryTest {

    private InMemoryBookingRepository repository;
    private User alice;
    private User bob;
    private Room room;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBookingRepository();
        alice = new User("U1", "Alice");
        bob = new User("U2", "Bob");
        room = new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("100.00"), 2);
    }

    private Booking createBooking(User user, Room room, LocalDate checkIn, LocalDate checkOut) {
        return Booking.builder()
                .user(user)
                .room(room)
                .checkIn(checkIn)
                .checkOut(checkOut)
                .numberOfGuests(1)
                .totalPrice(new BigDecimal("100.00"))
                .build();
    }

    @Test
    void savesAndFindsByBookingId() {
        var booking = createBooking(alice, room,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
        repository.save(booking);

        var found = repository.findById(booking.getId());
        assertTrue(found.isPresent());
        assertEquals(booking.getId(), found.get().getId());
    }

    @Test
    void returnsEmptyForNonExistentBookingId() {
        assertTrue(repository.findById("NONEXISTENT").isEmpty());
    }

    @Test
    void saveOverwritesExistingBooking() {
        var booking = createBooking(alice, room,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
        repository.save(booking);

        var cancelled = booking.withCancelled();
        repository.save(cancelled);

        var found = repository.findById(booking.getId());
        assertTrue(found.isPresent());
        assertTrue(found.get().isCancelled());
    }

    @Nested
    class FindByUserId {

        @Test
        void returnsBookingsForSpecificUser() {
            repository.save(createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5)));
            repository.save(createBooking(alice, room,
                    LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5)));
            repository.save(createBooking(bob, room,
                    LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 5)));

            var aliceBookings = repository.findByUserId("U1");
            assertEquals(2, aliceBookings.size());
            assertTrue(aliceBookings.stream().allMatch(b -> b.getUser().id().equals("U1")));
        }

        @Test
        void returnsEmptyListForUnknownUser() {
            repository.save(createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5)));

            assertTrue(repository.findByUserId("UNKNOWN").isEmpty());
        }

        @Test
        void includesCancelledBookings() {
            var booking = createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5));
            repository.save(booking);
            repository.save(booking.withCancelled());

            var bookings = repository.findByUserId("U1");
            assertEquals(1, bookings.size());
            assertTrue(bookings.get(0).isCancelled());
        }
    }

    @Nested
    class HasOverlappingBooking {

        @Test
        void detectsOverlappingBooking() {
            repository.save(createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)));

            assertTrue(repository.hasOverlappingBooking("R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 15)));
        }

        @Test
        void allowsNonOverlappingBooking() {
            repository.save(createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5)));

            assertFalse(repository.hasOverlappingBooking("R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 10)));
        }

        @Test
        void ignoresCancelledBookingsForOverlapCheck() {
            var booking = createBooking(alice, room,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
            repository.save(booking);
            repository.save(booking.withCancelled());

            assertFalse(repository.hasOverlappingBooking("R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 15)));
        }

        @Test
        void checksOnlySpecifiedRoom() {
            var otherRoom = new Room("R2", "Other Room", City.BUDAPEST, new BigDecimal("150.00"), 3);
            repository.save(createBooking(alice, otherRoom,
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)));

            assertFalse(repository.hasOverlappingBooking("R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 15)));
        }

        @Test
        void returnsFalseWhenNoBookingsExist() {
            assertFalse(repository.hasOverlappingBooking("R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5)));
        }
    }
}
