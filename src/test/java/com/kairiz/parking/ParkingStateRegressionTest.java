package com.kairiz.parking;

import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class ParkingStateRegressionTest {
    private final ParkingService service = new ParkingService(3, new ParkingServiceTest.MutableClock());

    @ParameterizedTest
    @CsvSource({"TN01AB1234,tn01ab1234", "tn01ab1234,TN01AB1234",
            "Tn01Ab1234,tN01aB1234", "TN01AB1234,TN01AB1234",
            "TN-01 AB,Tn-01 aB"})
    void PL001_rejectsDuplicateWithoutChangingTickets(String original, String duplicate) {
        var first = service.park("  " + original + "  ");
        var before = service.snapshot();
        assertThrows(IllegalStateException.class, () -> service.park("  " + duplicate + "  "));
        assertEquals(before, service.snapshot());
        assertEquals(1, first.slot());
        assertEquals(2, service.park("OTHER").slot());
    }

    @Test void PL001_allowsSameVehicleAfterCheckout() {
        var first = service.park("TN01AB1234");
        service.exit(first.id());
        var next = service.park("tn01ab1234");
        assertNotEquals(first.id(), next.id());
        assertEquals(first.slot(), next.slot());
        assertEquals(List.of(next), service.snapshot().tickets());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "A", "@BAD", "ABCDEFGHIJKLMNOP", "CAR/1"})
    void rejectsInvalidPlateWithoutChangingState(String plate) {
        var before = service.snapshot();
        assertThrows(IllegalArgumentException.class, () -> service.park(plate));
        assertEquals(before, service.snapshot());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 8})
    void PL003_availabilityTracksEveryEntryExitAndRefill(int capacity) {
        var lot = new ParkingService(capacity, new ParkingServiceTest.MutableClock());
        var tickets = new java.util.ArrayList<ParkingService.Ticket>();
        assertCounts(lot, capacity, 0);
        for (int i = 0; i < capacity; i++) {
            var ticket = lot.park("CAR" + i);
            tickets.add(ticket);
            assertEquals(i + 1, ticket.slot());
            assertCounts(lot, capacity, i + 1);
        }
        var full = lot.snapshot();
        assertThrows(IllegalStateException.class, () -> lot.park("OVERFLOW"));
        assertEquals(full, lot.snapshot());
        // Release in reverse order to check intermediate occupancy and availability.
        for (int i = capacity - 1; i >= 0; i--) {
            lot.exit(tickets.get(i).id());
            assertCounts(lot, capacity, i);
        }
        assertEquals(1, lot.park("REFILL").slot());
        assertCounts(lot, capacity, 1);
    }

    @Test void PL003_reusesLowestFreeSlotWithoutMovingOtherVehicles() {
        var first = service.park("CAR1");
        var middle = service.park("CAR2");
        var last = service.park("CAR3");
        service.exit(middle.id());
        assertCounts(service, 3, 2);
        var replacement = service.park("CAR4");
        assertEquals(middle.slot(), replacement.slot());
        assertEquals(List.of(first, last, replacement), service.snapshot().tickets());
        assertCounts(service, 3, 3);
    }

    @Test void missingAndRepeatedCheckoutPreserveState() {
        var ticket = service.park("CAR1");
        var before = service.snapshot();
        assertThrows(NoSuchElementException.class, () -> service.exit("missing"));
        assertEquals(before, service.snapshot());
        service.exit(ticket.id());
        var after = service.snapshot();
        assertThrows(NoSuchElementException.class, () -> service.exit(ticket.id()));
        assertEquals(after, service.snapshot());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonpositiveCapacity(int capacity) {
        assertThrows(IllegalArgumentException.class,
                () -> new ParkingService(capacity, new ParkingServiceTest.MutableClock()));
    }

    private static void assertCounts(ParkingService lot, int capacity, int occupied) {
        var snapshot = lot.snapshot();
        assertAll(
                () -> assertEquals(capacity, snapshot.capacity()),
                () -> assertEquals(occupied, snapshot.occupied()),
                () -> assertEquals(capacity - occupied, snapshot.available()),
                () -> assertEquals(occupied, snapshot.tickets().size()),
                () -> assertEquals(40L, snapshot.hourlyRate()));
    }
}
