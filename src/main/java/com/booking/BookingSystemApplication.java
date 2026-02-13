package com.booking;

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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;

public class BookingSystemApplication {

    public static void main(String[] args) {
        System.out.println("=== Budapest Accommodation Booking System ===\n");

        runDefaultPricingDemo();
        System.out.println("\n" + "=".repeat(75) + "\n");
        runWeekendPricingDemo();
    }

    private static void runDefaultPricingDemo() {
        System.out.println("--- Demo: Default Pricing (flat rate) ---\n");

        var roomRepo = new InMemoryRoomRepository();
        var bookingRepo = new InMemoryBookingRepository();
        RoomService roomService = new RoomServiceImpl(roomRepo, bookingRepo);
        BookingService bookingService = new BookingServiceImpl(
                roomRepo, bookingRepo, new DefaultPricingStrategy(), Clock.systemDefaultZone());

        // Budapest properties
        roomService.addRoom(new Room("R1", "Danube View Suite", City.BUDAPEST, new BigDecimal("120.00"), 2));
        roomService.addRoom(new Room("R2", "Buda Castle Room", City.BUDAPEST, new BigDecimal("85.00"), 2));
        roomService.addRoom(new Room("R3", "Parliament Apartment", City.BUDAPEST, new BigDecimal("200.00"), 4));
        roomService.addRoom(new Room("R4", "Thermal Bath Studio", City.BUDAPEST, new BigDecimal("65.00"), 1));
        roomService.addRoom(new Room("R5", "Ruin Bar Loft", City.BUDAPEST, new BigDecimal("95.00"), 3));

        var alice = new User("U1", "Alice");
        var bob = new User("U2", "Bob");

        // 1. List all rooms
        System.out.println("All rooms:");
        roomService.listAllRooms().forEach(r ->
                System.out.printf("  %s: %s - $%s/night (capacity: %d)%n",
                        r.id(), r.name(), r.pricePerNight(), r.capacity()));

        // 2. Available rooms filtered by price and date
        LocalDate jul1 = LocalDate.of(2026, 7, 1);
        LocalDate jul5 = LocalDate.of(2026, 7, 5);
        System.out.printf("%nAvailable rooms %s to %s under $100/night:%n", jul1, jul5);
        roomService.findAvailableRooms(jul1, jul5, new BigDecimal("100.00")).forEach(r ->
                System.out.printf("  %s: %s - $%s/night%n", r.id(), r.name(), r.pricePerNight()));

        // 3. Alice books two rooms
        System.out.println("\nAlice books:");
        var a1 = bookingService.bookRoom(alice, "R2", jul1, jul5, 2);
        System.out.printf("  %s (%s to %s, %d guests) - $%s%n", a1.getRoom().name(), a1.getCheckIn(), a1.getCheckOut(), a1.getNumberOfGuests(), a1.getTotalPrice());

        var a2 = bookingService.bookRoom(alice, "R4",
                LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 15), 1);
        System.out.printf("  %s (%s to %s, %d guest) - $%s%n", a2.getRoom().name(), a2.getCheckIn(), a2.getCheckOut(), a2.getNumberOfGuests(), a2.getTotalPrice());

        // 4. Bob books a room — same dates as Alice's R2 but different room
        System.out.println("\nBob books:");
        var b1 = bookingService.bookRoom(bob, "R1", jul1, jul5, 2);
        System.out.printf("  %s (%s to %s, %d guests) - $%s%n", b1.getRoom().name(), b1.getCheckIn(), b1.getCheckOut(), b1.getNumberOfGuests(), b1.getTotalPrice());

        // 5. R2 no longer available for overlapping dates
        System.out.printf("%nAvailable rooms %s to %s (after bookings):%n", jul1, jul5);
        roomService.findAvailableRooms(jul1, jul5).forEach(r ->
                System.out.printf("  %s: %s%n", r.id(), r.name()));

        // 6. Alice cancels her first booking
        System.out.println("\nAlice cancels Buda Castle Room booking.");
        bookingService.cancelBooking(a1.getId());

        // 7. Print Alice's history (sorted by check-in)
        System.out.println();
        bookingService.printBookingHistory(alice.id());

        // 8. Print Bob's history — shows user isolation
        System.out.println();
        bookingService.printBookingHistory(bob.id());

        // 9. Sorted history by price descending
        System.out.println("\nAlice's bookings sorted by price (desc):");
        bookingService.getBookingHistory(alice.id(),
                        Comparator.comparing(Booking::getTotalPrice).reversed())
                .forEach(b -> System.out.printf("  %s - $%s%n", b.getRoom().name(), b.getTotalPrice()));

        // 10. Filter by price range
        System.out.println("\nAlice's bookings with total $200-$400:");
        bookingService.getBookingHistoryByPrice(alice.id(), new BigDecimal("200"), new BigDecimal("400"))
                .forEach(b -> System.out.printf("  %s - $%s%n", b.getRoom().name(), b.getTotalPrice()));
    }

    private static void runWeekendPricingDemo() {
        System.out.println("--- Demo: Weekend Premium Pricing (25% Fri/Sat) ---\n");

        var roomRepo = new InMemoryRoomRepository();
        var bookingRepo = new InMemoryBookingRepository();
        RoomService roomService = new RoomServiceImpl(roomRepo, bookingRepo);
        BookingService bookingService = new BookingServiceImpl(
                roomRepo, bookingRepo, new WeekendPremiumPricingStrategy(), Clock.systemDefaultZone());

        roomService.addRoom(new Room("R1", "Danube View Suite", City.BUDAPEST, new BigDecimal("120.00"), 2));

        var user = new User("U1", "Charlie");

        // Book Mon-Sun (2026-07-06 is Monday, 2026-07-12 is Sunday)
        // 5 weekday nights (Mon-Fri) + 1 weekend night (Fri) = wait let me recalculate
        // Nights: Mon(6), Tue(7), Wed(8), Thu(9), Fri(10), Sat(11) = 6 nights
        // Fri + Sat are weekend premium: 2 * 120 * 1.25 = 300
        // Mon-Thu: 4 * 120 = 480
        // Total: 780
        LocalDate mon = LocalDate.of(2026, 7, 6);  // Monday
        LocalDate sun = LocalDate.of(2026, 7, 12); // Sunday
        var b = bookingService.bookRoom(user, "R1", mon, sun, 2);
        System.out.printf("  %s booked %s to %s%n", user.name(), mon, sun);
        System.out.printf("  6 nights (4 weekday + 2 weekend): $%s%n", b.getTotalPrice());
        System.out.printf("  (vs flat rate: $%s)%n", new BigDecimal("120.00").multiply(BigDecimal.valueOf(6)));
    }
}
