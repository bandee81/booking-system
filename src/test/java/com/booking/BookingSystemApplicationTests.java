package com.booking;

import com.booking.exception.BookingNotFoundException;
import com.booking.exception.RoomNotAvailableException;
import com.booking.exception.RoomNotFoundException;
import com.booking.model.Booking;
import com.booking.model.City;
import com.booking.model.Room;
import com.booking.model.User;
import com.booking.repository.InMemoryBookingRepository;
import com.booking.repository.InMemoryRoomRepository;
import com.booking.service.BookingService;
import com.booking.service.BookingServiceImpl;
import com.booking.service.DefaultPricingStrategy;
import com.booking.service.RoomService;
import com.booking.service.RoomServiceImpl;
import com.booking.service.WeekendPremiumPricingStrategy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BookingSystemApplicationTests {

    private static final ZoneId ZONE = ZoneId.of("Europe/Budapest");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            LocalDate.of(2026, 1, 15).atStartOfDay(ZONE).toInstant(), ZONE);

    private InMemoryRoomRepository roomRepo;
    private InMemoryBookingRepository bookingRepo;
    private RoomService roomService;
    private BookingService bookingService;
    private User user;

    @BeforeEach
    void setUp() {
        roomRepo = new InMemoryRoomRepository();
        bookingRepo = new InMemoryBookingRepository();
        roomService = new RoomServiceImpl(roomRepo, bookingRepo);
        bookingService = new BookingServiceImpl(roomRepo, bookingRepo, new DefaultPricingStrategy(), FIXED_CLOCK);

        roomService.addRoom(new Room("R1", "Danube View Suite", City.BUDAPEST, new BigDecimal("120.00"), 2));
        roomService.addRoom(new Room("R2", "Buda Castle Room", City.BUDAPEST, new BigDecimal("85.00"), 2));
        roomService.addRoom(new Room("R3", "Parliament Apartment", City.BUDAPEST, new BigDecimal("200.00"), 4));
        roomService.addRoom(new Room("R4", "Thermal Bath Studio", City.BUDAPEST, new BigDecimal("65.00"), 1));

        user = new User("U1", "Alice");
    }

    @Nested
    class ListAvailableRooms {

        @Test
        void listsAllRooms() {
            assertEquals(4, roomService.listAllRooms().size());
        }

        @Test
        void findsAvailableRoomsForDateRange() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);
            bookingService.bookRoom(user, "R1", checkIn, checkOut, 2);

            var available = roomService.findAvailableRooms(checkIn, checkOut);
            assertEquals(3, available.size());
            assertTrue(available.stream().noneMatch(r -> r.id().equals("R1")));
        }

        @Test
        void filtersAvailableRoomsByMaxPrice() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);

            var affordable = roomService.findAvailableRooms(checkIn, checkOut, new BigDecimal("100.00"));
            assertEquals(2, affordable.size());
            assertTrue(affordable.stream().allMatch(r -> r.pricePerNight().compareTo(new BigDecimal("100.00")) <= 0));
        }

        @Test
        void filtersAvailableRoomsByPriceRange() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);

            var inRange = roomService.findAvailableRooms(checkIn, checkOut,
                    new BigDecimal("80.00"), new BigDecimal("150.00"));
            assertEquals(2, inRange.size());
        }

        @Test
        void excludesBookedRoomsFromAvailable() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);
            bookingService.bookRoom(user, "R1", checkIn, checkOut, 1);
            bookingService.bookRoom(user, "R2", checkIn, checkOut, 1);

            var available = roomService.findAvailableRooms(checkIn, checkOut);
            assertEquals(2, available.size());
            assertTrue(available.stream().noneMatch(r -> r.id().equals("R1") || r.id().equals("R2")));
        }

        @Test
        void showsCancelledRoomAsAvailableAgain() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);
            var booking = bookingService.bookRoom(user, "R1", checkIn, checkOut, 2);
            assertEquals(3, roomService.findAvailableRooms(checkIn, checkOut).size());

            bookingService.cancelBooking(booking.getId());
            assertEquals(4, roomService.findAvailableRooms(checkIn, checkOut).size());
        }
    }

    @Nested
    class BookingAndCancellation {

        @Test
        void booksAFreeRoom() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);

            assertNotNull(booking.getId());
            assertEquals("R1", booking.getRoom().id());
            assertEquals(user, booking.getUser());
            assertEquals(2, booking.getNumberOfGuests());
            assertFalse(booking.isCancelled());
            assertEquals(new BigDecimal("480.00"), booking.getTotalPrice());
            assertNotNull(booking.getCreatedAt());
        }

        @Test
        void rejectsBookingForAlreadyBookedPeriod() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            assertThrows(RoomNotAvailableException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2026, 7, 3), LocalDate.of(2026, 7, 8), 1));
        }

        @Test
        void allowsBookingNonOverlappingPeriod() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            var second = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 10), 1);
            assertNotNull(second);
        }

        @Test
        void rejectsBookingForNonExistentRoom() {
            assertThrows(RoomNotFoundException.class, () ->
                    bookingService.bookRoom(user, "NONEXISTENT",
                            LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1));
        }

        @Test
        void cancelsExistingBooking() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);

            bookingService.cancelBooking(booking.getId());

            var cancelled = bookingService.getBookingHistory(user.id()).stream()
                    .filter(b -> b.getId().equals(booking.getId()))
                    .findFirst().orElseThrow();
            assertTrue(cancelled.isCancelled());
        }

        @Test
        void cancelledBookingIsImmutable() {
            var original = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            assertFalse(original.isCancelled());

            bookingService.cancelBooking(original.getId());
            assertFalse(original.isCancelled());
        }

        @Test
        void throwsWhenCancellingNonExistentBooking() {
            assertThrows(BookingNotFoundException.class, () ->
                    bookingService.cancelBooking("non-existent-id"));
        }

        @Test
        void allowsRebookingAfterCancellation() {
            var checkIn = LocalDate.of(2026, 7, 1);
            var checkOut = LocalDate.of(2026, 7, 5);
            var first = bookingService.bookRoom(user, "R1", checkIn, checkOut, 2);
            bookingService.cancelBooking(first.getId());

            var second = bookingService.bookRoom(user, "R1", checkIn, checkOut, 2);
            assertNotNull(second);
            assertFalse(second.isCancelled());
        }
    }

    @Nested
    class GuestCapacityValidation {

        @Test
        void rejectsBookingExceedingRoomCapacity() {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookRoom(user, "R4",
                            LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2));
        }

        @Test
        void allowsBookingAtExactCapacity() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);
            assertEquals(2, booking.getNumberOfGuests());
        }

        @Test
        void rejectsBookingWithZeroGuests() {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 0));
        }
    }

    @Nested
    class PastDateValidation {

        @Test
        void rejectsBookingWithCheckInInThePast() {
            assertThrows(IllegalArgumentException.class, () ->
                    bookingService.bookRoom(user, "R1",
                            LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 5), 1));
        }

        @Test
        void allowsBookingStartingToday() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 20), 1);
            assertNotNull(booking);
        }

        @Test
        void allowsBookingInTheFuture() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), 1);
            assertNotNull(booking);
        }
    }

    @Nested
    class OverlapDetection {

        private static final LocalDate BOOKED_IN = LocalDate.of(2026, 7, 10);
        private static final LocalDate BOOKED_OUT = LocalDate.of(2026, 7, 15);

        @BeforeEach
        void bookRoom() {
            bookingService.bookRoom(user, "R1", BOOKED_IN, BOOKED_OUT, 1);
        }

        static Stream<Arguments> overlappingPeriods() {
            return Stream.of(
                    Arguments.of("fully contained", LocalDate.of(2026, 7, 11), LocalDate.of(2026, 7, 13)),
                    Arguments.of("exact same period", BOOKED_IN, BOOKED_OUT),
                    Arguments.of("starts before, ends during", LocalDate.of(2026, 7, 8), LocalDate.of(2026, 7, 12)),
                    Arguments.of("starts during, ends after", LocalDate.of(2026, 7, 13), LocalDate.of(2026, 7, 18)),
                    Arguments.of("fully enclosing", LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 20))
            );
        }

        static Stream<Arguments> nonOverlappingPeriods() {
            return Stream.of(
                    Arguments.of("ends exactly at check-in", LocalDate.of(2026, 7, 5), BOOKED_IN),
                    Arguments.of("starts exactly at check-out", BOOKED_OUT, LocalDate.of(2026, 7, 20)),
                    Arguments.of("completely before", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)),
                    Arguments.of("completely after", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5))
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("overlappingPeriods")
        void rejectsOverlappingBooking(String description, LocalDate checkIn, LocalDate checkOut) {
            assertThrows(RoomNotAvailableException.class, () ->
                    bookingService.bookRoom(user, "R1", checkIn, checkOut, 1));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("nonOverlappingPeriods")
        void allowsNonOverlappingBooking(String description, LocalDate checkIn, LocalDate checkOut) {
            var booking = bookingService.bookRoom(user, "R1", checkIn, checkOut, 1);
            assertNotNull(booking);
        }
    }

    @Nested
    class BookingHistory {

        @Test
        void returnsBookingHistoryForUser() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 3), 1);

            assertEquals(2, bookingService.getBookingHistory(user.id()).size());
        }

        @Test
        void returnsEmptyHistoryForUnknownUser() {
            assertTrue(bookingService.getBookingHistory("UNKNOWN").isEmpty());
        }

        @Test
        void includesCancelledBookingsInHistory() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.cancelBooking(booking.getId());

            var history = bookingService.getBookingHistory(user.id());
            assertEquals(1, history.size());
            assertTrue(history.get(0).isCancelled());
        }

        @Test
        void calculatesCorrectTotalPrice() {
            var booking = bookingService.bookRoom(user, "R3",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 4), 2);
            assertEquals(new BigDecimal("600.00"), booking.getTotalPrice());
        }

        @Test
        void storesCreatedAtTimestamp() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            assertEquals(LocalDate.of(2026, 1, 15), booking.getCreatedAt().toLocalDate());
        }

        @Test
        void calculatesNumberOfNights() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            assertEquals(4, booking.getNumberOfNights());
        }

        @Test
        void isolatesHistoryBetweenUsers() {
            var bob = new User("U2", "Bob");
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(bob, "R2",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);

            assertEquals(1, bookingService.getBookingHistory(user.id()).size());
            assertEquals(1, bookingService.getBookingHistory(bob.id()).size());
            assertEquals("R1", bookingService.getBookingHistory(user.id()).get(0).getRoom().id());
            assertEquals("R2", bookingService.getBookingHistory(bob.id()).get(0).getRoom().id());
        }

        @Test
        void sortsByComparator() {
            bookingService.bookRoom(user, "R3",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3), 1);
            bookingService.bookRoom(user, "R4",
                    LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 3), 1);
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 3), 1);

            var sorted = bookingService.getBookingHistory(user.id(),
                    Comparator.comparing(Booking::getTotalPrice));

            assertEquals(new BigDecimal("130.00"), sorted.get(0).getTotalPrice());
            assertEquals(new BigDecimal("240.00"), sorted.get(1).getTotalPrice());
            assertEquals(new BigDecimal("400.00"), sorted.get(2).getTotalPrice());
        }
    }

    @Nested
    class BookingHistoryFilters {

        @BeforeEach
        void bookSeveral() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 1);
            bookingService.bookRoom(user, "R2",
                    LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 15), 1);
            bookingService.bookRoom(user, "R4",
                    LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 3), 1);
        }

        @Test
        void filtersByDate() {
            var result = bookingService.getBookingHistoryByDate(user.id(), LocalDate.of(2026, 7, 3));
            assertEquals(1, result.size());
            assertEquals("R1", result.get(0).getRoom().id());
        }

        @Test
        void filtersByDateReturnsEmptyWhenNoMatch() {
            assertTrue(bookingService.getBookingHistoryByDate(user.id(),
                    LocalDate.of(2026, 12, 25)).isEmpty());
        }

        @Test
        void filtersByPeriod() {
            var result = bookingService.getBookingHistoryByPeriod(user.id(),
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 8, 12));
            assertEquals(2, result.size());
        }

        @Test
        void filtersByPriceRange() {
            var result = bookingService.getBookingHistoryByPrice(user.id(),
                    new BigDecimal("100"), new BigDecimal("450"));
            assertEquals(2, result.size());
        }

        @Test
        void filtersByPriceRangeExcludesOutOfRange() {
            assertTrue(bookingService.getBookingHistoryByPrice(user.id(),
                    new BigDecimal("500"), new BigDecimal("1000")).isEmpty());
        }
    }

    @Nested
    class BookingHistoryPrinting {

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
        void printsBookingHistoryWithHeaders() {
            bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2);

            bookingService.printBookingHistory(user.id());

            var output = outputCapture.toString();
            assertTrue(output.contains("=== Booking History ==="));
            assertTrue(output.contains("Booking ID"));
            assertTrue(output.contains("Booked On"));
            assertTrue(output.contains("Nights"));
            assertTrue(output.contains("Guests"));
            assertTrue(output.contains("Danube View Suite"));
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
        void printsEmptyMessageForNoBookings() {
            bookingService.printBookingHistory("NOBODY");

            assertTrue(outputCapture.toString().contains("No bookings found"));
        }
    }

    @Nested
    class WeekendPricing {

        private BookingService weekendBookingService;

        @BeforeEach
        void setUpWeekendPricing() {
            weekendBookingService = new BookingServiceImpl(
                    roomRepo, bookingRepo, new WeekendPremiumPricingStrategy(), FIXED_CLOCK);
        }

        @Test
        void appliesWeekendPremiumForFridayAndSaturday() {
            var booking = weekendBookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 6), LocalDate.of(2026, 7, 12), 2);

            assertEquals(new BigDecimal("780.00"), booking.getTotalPrice());
        }

        @Test
        void chargesFlatRateForWeekdayOnlyStay() {
            var booking = weekendBookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 6), LocalDate.of(2026, 7, 10), 1);

            assertEquals(new BigDecimal("480.00"), booking.getTotalPrice());
        }

        @Test
        void chargesFullPremiumForWeekendOnlyStay() {
            var booking = weekendBookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 10), LocalDate.of(2026, 7, 12), 2);

            assertEquals(new BigDecimal("300.00"), booking.getTotalPrice());
        }

        @Test
        void defaultStrategyIgnoresWeekends() {
            var booking = bookingService.bookRoom(user, "R1",
                    LocalDate.of(2026, 7, 6), LocalDate.of(2026, 7, 12), 1);

            assertEquals(new BigDecimal("720.00"), booking.getTotalPrice());
        }
    }

    @Nested
    class ModelValidation {

        @Test
        void rejectsRoomWithBlankId() {
            assertThrows(IllegalArgumentException.class, () ->
                    new Room("", "Test Room", City.BUDAPEST, new BigDecimal("100"), 2));
        }

        @Test
        void rejectsRoomWithNegativePrice() {
            assertThrows(IllegalArgumentException.class, () ->
                    new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("-10"), 2));
        }

        @Test
        void rejectsRoomWithZeroCapacity() {
            assertThrows(IllegalArgumentException.class, () ->
                    new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("100"), 0));
        }

        @Test
        void rejectsRoomWithNullCity() {
            assertThrows(IllegalArgumentException.class, () ->
                    new Room("R1", "Test Room", null, new BigDecimal("100"), 2));
        }

        @Test
        void rejectsNonBudapestRoom() {
            var room = new Room("R1", "Vienna Room", City.VIENNA, new BigDecimal("100"), 2);
            assertThrows(IllegalArgumentException.class, () -> roomService.addRoom(room));
        }

        @Test
        void rejectsUserWithBlankName() {
            assertThrows(IllegalArgumentException.class, () ->
                    new User("U1", ""));
        }

        @Test
        void rejectsBookingWithCheckOutBeforeCheckIn() {
            var room = new Room("R1", "Test", City.BUDAPEST, new BigDecimal("100"), 2);
            assertThrows(IllegalArgumentException.class, () ->
                    Booking.builder()
                            .user(user)
                            .room(room)
                            .checkIn(LocalDate.of(2026, 7, 5))
                            .checkOut(LocalDate.of(2026, 7, 1))
                            .numberOfGuests(1)
                            .totalPrice(new BigDecimal("400"))
                            .build());
        }

        @Test
        void rejectsBookingWithZeroGuests() {
            var room = new Room("R1", "Test", City.BUDAPEST, new BigDecimal("100"), 2);
            assertThrows(IllegalArgumentException.class, () ->
                    Booking.builder()
                            .user(user)
                            .room(room)
                            .checkIn(LocalDate.of(2026, 7, 1))
                            .checkOut(LocalDate.of(2026, 7, 5))
                            .numberOfGuests(0)
                            .totalPrice(new BigDecimal("400"))
                            .build());
        }
    }
}
