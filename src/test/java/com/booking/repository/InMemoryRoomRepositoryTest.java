package com.booking.repository;

import com.booking.model.City;
import com.booking.model.Room;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryRoomRepositoryTest {

    private InMemoryRoomRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRoomRepository();
    }

    @Test
    void savesAndFindsRoomById() {
        var room = new Room("R1", "Test Room", City.BUDAPEST, new BigDecimal("100.00"), 2);
        repository.save(room);

        var found = repository.findById("R1");
        assertTrue(found.isPresent());
        assertEquals("Test Room", found.get().name());
    }

    @Test
    void returnsEmptyForNonExistentId() {
        assertTrue(repository.findById("NONEXISTENT").isEmpty());
    }

    @Test
    void findAllReturnsAllSavedRooms() {
        repository.save(new Room("R1", "Room A", City.BUDAPEST, new BigDecimal("100.00"), 2));
        repository.save(new Room("R2", "Room B", City.BUDAPEST, new BigDecimal("150.00"), 3));

        var all = repository.findAll();
        assertEquals(2, all.size());
    }

    @Test
    void findAllReturnsEmptyWhenNoRooms() {
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void saveOverwritesExistingRoom() {
        repository.save(new Room("R1", "Old Name", City.BUDAPEST, new BigDecimal("100.00"), 2));
        repository.save(new Room("R1", "New Name", City.BUDAPEST, new BigDecimal("200.00"), 4));

        var all = repository.findAll();
        assertEquals(1, all.size());
        assertEquals("New Name", all.get(0).name());
    }

    @Test
    void findAllReturnsDefensiveCopy() {
        repository.save(new Room("R1", "Room A", City.BUDAPEST, new BigDecimal("100.00"), 2));

        var first = repository.findAll();
        repository.save(new Room("R2", "Room B", City.BUDAPEST, new BigDecimal("150.00"), 3));
        var second = repository.findAll();

        assertEquals(1, first.size());
        assertEquals(2, second.size());
    }
}
