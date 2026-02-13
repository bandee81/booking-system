package com.booking.service;

import com.booking.exception.BookingNotFoundException;
import com.booking.exception.RoomNotAvailableException;
import com.booking.exception.RoomNotFoundException;
import com.booking.model.Booking;
import com.booking.model.City;
import com.booking.model.Room;
import com.booking.model.User;
import com.booking.repository.InMemoryBookingRepository;
import com.booking.repository.InMemoryRoomRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Budapest");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            LocalDate.of(2026, 1, 15).atStartOfDay(ZONE).toInstant(), ZONE);

    private InMemoryRoomRepository roomRepo;
    private InMemoryBookingRepository bookingRepo;
    private BookingServiceImpl bookingService;
    private User user;
    private Room room;

    @BeforeEach
    void setUp() {
        roomRepo = new InMemoryRoomRepository();
        bookingRepo = new InMemoryBookingRepository();
        bookingService = new BookingServiceImpl(roomRepo, bookingRepo, new DefaultPricingStrategy(), FIXED_CLOCK);

        room = new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("100.00"), 2);
        roomRepo.save(room);

        user = new User("U1", "Alice");
    }

    @Nested
    class BookRoom {

        @Test
        void createsBookingWithCorrectFields() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);

            assertNotNull(booking.getId());
            assertEquals(user, booking.getUser());
            assertEquals(room, booking.getRoom());
            assertEquals(LocalDate.of(2026, 7, 1), booking.getCheckIn());
            assertEquals(LocalDate.of(2026, 7, 5), booking.getCheckOut());
            assertEquals(2, booking.getNumberOfGuests());
            assertEquals(new BigDecimal("400.00"), booking.getTotalPrice());
            assertFalse(booking.isCancelled());
        }

        @Test
        void setsCreatedAtFromClock() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            assertEquals(LocalDate.of(2026, 1, 15), booking.getCreatedAt().toLocalDate());
        }

        @Test
        void persistsBookingInRepository() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var found = bookingRepo.findById(booking.getId());
            assertTrue(found.isPresent());
            assertEquals(booking.getId(), found.get().getId());
        }

        @Test
        void rejectsCheckInInThePast() {
            var ex = assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 5), 1));
            assertTrue(ex.getMessage().contains("past"));
        }

        @Test
        void allowsCheckInToday() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 20), 1);
            assertNotNull(booking);
        }

        @Test
        void rejectsNonExistentRoom() {
            assertThrows(RoomNotFoundException.class, () ->
                    bookingService.bookRoom(user, "NONEXISTENT",
                            LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1));
        }

        @Test
        void rejectsGuestsExceedingCapacity() {
            var ex = assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 3));
            assertTrue(ex.getMessage().contains("exceeds room capacity"));
        }

        @Test
        void allowsGuestsAtExactCapacity() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);
            assertEquals(2, booking.getNumberOfGuests());
        }

        @Test
        void rejectsOverlappingBooking() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10), 1);

            assertThrows(RoomNotAvailableException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 15), 1));
        }

        @Test
        void allowsNonOverlappingBooking() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var second = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 10), 1);
            assertNotNull(second);
        }

        @Test
        void usesPricingStrategyForTotalPrice() {
            var weekendService = new BookingServiceImpl(
                    roomRepo, bookingRepo, new WeekendPremiumPricingStrategy(), FIXED_CLOCK);

            // 2026-07-10 is Friday, 2026-07-12 is Sunday -> 2 weekend nights
            var booking = weekendService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 10), LocalDate.of(2026, 7, 12), 1);

            assertEquals(new BigDecimal("250.00"), booking.getTotalPrice());
        }
    }

    @Nested
    class CancelBooking {

        @Test
        void cancelsExistingBooking() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            bookingService.cancelBooking(booking.getId());

            var found = bookingRepo.findById(booking.getId());
            assertTrue(found.isPresent());
            assertTrue(found.get().isCancelled());
        }

        @Test
        void preservesOriginalBookingImmutability() {
            var original = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            assertFalse(original.isCancelled());

            bookingService.cancelBooking(original.getId());

            assertFalse(original.isCancelled());
        }

        @Test
        void throwsForNonExistentBooking() {
            assertThrows(BookingNotFoundException.class, () ->
                    bookingService.cancelBooking("non-existent-id"));
        }

        @Test
        void allowsRebookingAfterCancellation() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);
            var first = bookingService.bookRoom(user, "R1", checkIn, checkOut, 1);
            bookingService.cancelBooking(first.getId());

            var second = bookingService.bookRoom(user, "R1", checkIn, checkOut, 1);
            assertNotNull(second);
            assertFalse(second.isCancelled());
        }
    }

    @Nested
    class GetBookingHistory {

        @Test
        void returnsAllBookingsForUser() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var room2 = new Room("R2", "Room 2", City.BUDAPEST, new BigDecimal("150.00"), 3);
            roomRepo.save(room2);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5), 1);

            assertEquals(2, bookingService.getBookingHistory(user.id()).size());
        }

        @Test
        void returnsEmptyForUnknownUser() {
            assertTrue(bookingService.getBookingHistory("UNKNOWN").isEmpty());
        }

        @Test
        void includesCancelledBookings() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.cancelBooking(booking.getId());

            var history = bookingService.getBookingHistory(user.id());
            assertEquals(1, history.size());
            assertTrue(history.get(0).isCancelled());
        }

        @Test
        void isolatesBookingsBetweenUsers() {
            var bob = new User("U2", "Bob");
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var room2 = new Room("R2", "Room 2", City.BUDAPEST, new BigDecimal("150.00"), 3);
            roomRepo.save(room2);
            bookingService.bookRoom(bob, "R2",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            assertEquals(1, bookingService.getBookingHistory(user.id()).size());
            assertEquals(1, bookingService.getBookingHistory(bob.id()).size());
        }

        @Test
        void sortsWithComparator() {
            var room2 = new Room("R2", "Cheap Room", City.BUDAPEST, new BigDecimal("50.00"), 2);
            roomRepo.save(room2);

            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3), 1);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 3), 1);

            var sorted = bookingService.getBookingHistory(user.id(),
                    Comparator.comparing(Booking::getTotalPrice));

            assertEquals(new BigDecimal("100.00"), sorted.get(0).getTotalPrice());
            assertEquals(new BigDecimal("200.00"), sorted.get(1).getTotalPrice());
        }
    }

    @Nested
    class BookingHistoryFilters {

        @BeforeEach
        void bookSeveral() {
            var room2 = new Room("R2", "Room 2", City.BUDAPEST, new BigDecimal("200.00"), 3);
            roomRepo.save(room2);

            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 15), 1);
        }

        @Test
        void filtersByDateInsideBookingPeriod() {
            var result = bookingService.getBookingHistoryByDate(user.id(),
                    LocalDate.of(2026, 7, 3));
            assertEquals(1, result.size());
            assertEquals("R1", result.get(0).getRoom().id());
        }

        @Test
        void filtersByDateOnCheckInDay() {
            var result = bookingService.getBookingHistoryByDate(user.id(),
                    LocalDate.of(2026, 7, 1));
            assertEquals(1, result.size());
        }

        @Test
        void filtersByDateReturnsEmptyForNoMatch() {
            assertTrue(bookingService.getBookingHistoryByDate(user.id(),
                    LocalDate.of(2026, 12, 25)).isEmpty());
        }

        @Test
        void filtersByPeriodReturnsOverlapping() {
            var result = bookingService.getBookingHistoryByPeriod(user.id(),
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 8, 12));
            assertEquals(2, result.size());
        }

        @Test
        void filtersByPeriodExcludesNonOverlapping() {
            var result = bookingService.getBookingHistoryByPeriod(user.id(),
                    LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));
            assertTrue(result.isEmpty());
        }

        @Test
        void filtersByPriceRange() {
            var result = bookingService.getBookingHistoryByPrice(user.id(),
                    new BigDecimal("300"), new BigDecimal("500"));
            assertEquals(1, result.size());
            assertEquals("R1", result.get(0).getRoom().id());
        }

        @Test
        void filtersByPriceRangeReturnsEmptyForNoMatch() {
            assertTrue(bookingService.getBookingHistoryByPrice(user.id(),
                    new BigDecimal("5000"), new BigDecimal("10000")).isEmpty());
        }
    }

    @Nested
    class PrintBookingHistory {

        private final ByteArrayOutputStream outputCapture = new ByteArrayOutputStream();
        private PrintStream originalOut;

        @BeforeEach
        void captureOutput() {
            originalOut = System.out;
            System.setOut(new PrintStream(outputCapture));
        }

        @AfterEach
        void restoreOutput() {
            System.setOut(originalOut);
        }

        @Test
        void printsHeadersAndData() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);

            bookingService.printBookingHistory(user.id());

            var output = outputCapture.toString();
            assertTrue(output.contains("=== Booking History ==="));
            assertTrue(output.contains("Booking ID"));
            assertTrue(output.contains("Booked On"));
            assertTrue(output.contains("Nights"));
            assertTrue(output.contains("Guests"));
            assertTrue(output.contains("Test Room"));
            assertTrue(output.contains("ACTIVE"));
        }

        @Test
        void printsCancelledStatus() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.cancelBooking(booking.getId());

            bookingService.printBookingHistory(user.id());

            assertTrue(outputCapture.toString().contains("CANCELLED"));
        }

        @Test
        void printsNoBookingsMessage() {
            bookingService.printBookingHistory("NOBODY");

            assertTrue(outputCapture.toString().contains("No bookings found"));
        }

        @Test
        void sortsByCheckInDate() {
            var room2 = new Room("R2", "Second Room", City.BUDAPEST, new BigDecimal("150.00"), 3);
            roomRepo.save(room2);

            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 5), 1);
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            bookingService.printBookingHistory(user.id());

            var output = outputCapture.toString();
            var testRoomPos = output.indexOf("Test Room");
            var secondRoomPos = output.indexOf("Second Room");
            assertTrue(testRoomPos < secondRoomPos, "Earlier check-in should appear first");
        }
    }
}
