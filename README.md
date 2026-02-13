# Budapest Accommodation Booking System

A simple accommodation booking system for Budapest properties, implemented in plain Java 17.

## Requirements

- **Java 17** (Temurin or any compatible JDK)
- **Gradle** (wrapper included, no installation needed)

## Build & Run

```bash
# Run all tests
./gradlew test

# Run tests with coverage report
./gradlew test jacocoTestReport
# Report: build/reports/jacoco/test/html/index.html

# Run the demo application
./gradlew run
```

On Windows use `.\gradlew.bat` instead of `./gradlew`.

## Architecture

### Package Structure

```
com.booking/
├── model/          Domain models
├── repository/     Data access layer (in-memory)
├── service/        Business logic
├── exception/      Custom exceptions
└── BookingSystemApplication.java
```

### Layers

**Model** - Immutable domain objects:
- `Room` - Java record with id, name, city, price per night, capacity
- `User` - Java record with id, name
- `Booking` - Immutable class with Lombok builder, tracks check-in/out dates, guest count, price, creation timestamp, cancellation status
- `City` - Enum (`BUDAPEST`, `VIENNA`, `PRAGUE`)

**Repository** - Data access interfaces with in-memory implementations:
- `RoomRepository` / `InMemoryRoomRepository` - CRUD for rooms
- `BookingRepository` / `InMemoryBookingRepository` - CRUD for bookings, overlap detection, user-based queries

Both use `ConcurrentHashMap` for thread safety and return defensive copies from `findAll()`.

**Service** - Business logic interfaces with implementations:
- `RoomService` / `RoomServiceImpl` - Room management, availability search with price/date filters, Budapest-only validation
- `BookingService` / `BookingServiceImpl` - Booking/cancellation, history retrieval, filtering (by date, period, price), console printing
- `PricingStrategy` - Strategy interface for price calculation
  - `DefaultPricingStrategy` - Flat rate (nights x price per night)
  - `WeekendPremiumPricingStrategy` - 25% surcharge on Friday/Saturday nights

**Exception** - Custom runtime exceptions:
- `RoomNotFoundException`, `RoomNotAvailableException`, `BookingNotFoundException`

### Design Decisions

- **No frameworks** - Plain Java 17 as required by the specification
- **Immutability** - `Room` and `User` are records; `Booking` is a final class where cancellation returns a new instance via `withCancelled()`
- **Repository pattern** - Services depend on interfaces, not implementations
- **Strategy pattern** - Pluggable pricing via `PricingStrategy`
- **Clock injection** - `BookingServiceImpl` accepts `java.time.Clock` for testable date validation
- **Thread safety** - `ConcurrentHashMap` in repositories; `synchronized` on service methods with check-then-act semantics (`bookRoom`, `cancelBooking`)
- **Budapest only** - `RoomServiceImpl.addRoom()` rejects rooms with `city != BUDAPEST`
- **Minimum stay** - 1 day enforced by `checkOut.isAfter(checkIn)` in `Booking` constructor

## User Stories

1. **List available rooms** - Filter by price range and date/time period
2. **Booking and cancellation** - Book a free room, cancel an existing reservation
3. **Booking history** - Retrieve history with date, period of time, price attributes
4. **Booking history printing** - Print formatted history to console
5. **Booking history filters** - Filter by date, period of time, price

## Tools & Libraries

| Tool | Purpose |
|---|---|
| Java 17 | Language (records, `var`, sealed types support) |
| Gradle 8.x | Build tool (wrapper included) |
| Lombok 1.18.36 | `@Getter`, `@Builder`, `@NonNull`, `@EqualsAndHashCode`, `@ToString` |
| JUnit 5.11.4 | Testing (`@Nested`, `@ParameterizedTest`, `@MethodSource`) |
| JaCoCo | Code coverage reporting |

## Test Structure

```
src/test/java/com/booking/
├── BookingSystemApplicationTests.java    Integration tests (56 tests)
├── repository/
│   ├── InMemoryRoomRepositoryTest.java   Repository unit tests (6 tests)
│   └── InMemoryBookingRepositoryTest.java                    (11 tests)
└── service/
    ├── RoomServiceImplTest.java          Service unit tests (12 tests)
    └── BookingServiceImplTest.java                          (31 tests)
```

**117 tests total** covering:
- Room listing and availability filtering
- Booking creation with validation (dates, capacity, overlap)
- Cancellation with immutability guarantees
- Booking history retrieval, sorting, and filtering
- Console output formatting
- Parameterized overlap detection (9 boundary cases)
- Weekend premium pricing
- Model validation (records and builder)
- Guest capacity enforcement
- Repository CRUD operations and defensive copies
