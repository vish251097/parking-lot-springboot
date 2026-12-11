package com.kairiz.parking;

import java.time.*;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ParkingServiceTest {
    private final MutableClock clock = new MutableClock();
    private final ParkingService service = new ParkingService(3, clock);

    @Test void parksVehicleAndAllocatesFirstSlot() {
        var ticket = service.park("TN01AB1234");
        assertEquals(1, ticket.slot());
        assertEquals(1, service.snapshot().occupied());
    }

    @Test void rejectsBlankPlate() { assertThrows(IllegalArgumentException.class, () -> service.park(" ")); }

    @Test void rejectsExactDuplicate() {
        service.park("TN01AB1234");
        assertThrows(IllegalStateException.class, () -> service.park("TN01AB1234"));
    }

    @Test void rejectsEntryWhenFull() {
        service.park("CAR1"); service.park("CAR2"); service.park("CAR3");
        assertThrows(IllegalStateException.class, () -> service.park("CAR4"));
    }

    @Test void exitReleasesSlotAndChargesMinimumHour() {
        var receipt = service.exit(service.park("CAR1").id());
        assertEquals(40, receipt.fee());
        assertEquals(0, service.snapshot().occupied());
        assertEquals(1, service.park("CAR2").slot());
    }

    @Test void missingTicketReturnsNotFound() {
        assertThrows(NoSuchElementException.class, () -> service.exit("not-a-ticket"));
    }

    // Intentional failing regression tests: keep these assertions unchanged during defect fixing.
    @Test void PL001_rejectsDuplicateIgnoringLetterCase() {
        service.park("TN01AB1234");
        assertThrows(IllegalStateException.class, () -> service.park("tn01ab1234"));
    }

    @Test void PL002_billsEveryStartedHour() {
        var ticket = service.park("CAR1");
        clock.advance(Duration.ofMinutes(61));
        assertEquals(80, service.exit(ticket.id()).fee());
    }

    @Test void PL003_reportsAllFreeSlots() {
        assertEquals(3, service.snapshot().available());
    }

    @Test void occupancyPercentageReportsThreeOfEightSlots() {
        var eightSlotService = new ParkingService(8, clock);
        eightSlotService.park("CAR1");
        eightSlotService.park("CAR2");
        eightSlotService.park("CAR3");
        var snapshot = eightSlotService.snapshot();
        assertEquals(8, snapshot.capacity());
        assertEquals(3, snapshot.occupied());
        assertEquals(5, snapshot.available());
        assertEquals(37.5, snapshot.occupancyPercentage());
    }

    @Test void occupancyPercentageRoundsAndTracksCheckoutAndRefill() {
        assertEquals(0.0, service.snapshot().occupancyPercentage());
        service.park("CAR1");
        var retained = service.snapshot();
        assertEquals(33.3, retained.occupancyPercentage());
        var middle = service.park("CAR2");
        assertEquals(66.7, service.snapshot().occupancyPercentage());
        assertEquals(33.3, retained.occupancyPercentage());
        assertEquals(1, retained.occupied());
        assertEquals(2, retained.available());
        service.park("CAR3");
        assertEquals(100.0, service.snapshot().occupancyPercentage());
        service.exit(middle.id());
        var afterCheckout = service.snapshot();
        assertEquals(2, afterCheckout.occupied());
        assertEquals(1, afterCheckout.available());
        assertEquals(66.7, afterCheckout.occupancyPercentage());
        assertEquals(2, service.park("CAR4").slot());
        var afterRefill = service.snapshot();
        assertEquals(3, afterRefill.occupied());
        assertEquals(0, afterRefill.available());
        assertEquals(100.0, afterRefill.occupancyPercentage());
    }

    @Test void fullnessTracksEmptyPartialFullCheckoutAndRefillSnapshots() {
        var empty = service.snapshot();
        assertFalse(empty.isFull());
        assertEquals(0, empty.occupied());
        assertEquals(3, empty.available());
        service.park("CAR1");
        var partial = service.snapshot();
        assertFalse(partial.isFull());
        assertEquals(1, partial.occupied());
        assertEquals(2, partial.available());
        var middle = service.park("CAR2");
        assertFalse(service.snapshot().isFull());
        service.park("CAR3");
        var full = service.snapshot();
        assertTrue(full.isFull());
        assertEquals(3, full.occupied());
        assertEquals(0, full.available());
        assertThrows(IllegalStateException.class, () -> service.park("CAR4"));
        assertEquals(full, service.snapshot());
        assertTrue(service.snapshot().isFull());
        service.exit(middle.id());
        var afterCheckout = service.snapshot();
        assertFalse(afterCheckout.isFull());
        assertEquals(2, afterCheckout.occupied());
        assertEquals(1, afterCheckout.available());
        assertTrue(full.isFull());
        assertEquals(3, full.occupied());
        assertEquals(0, full.available());
        assertEquals(2, service.park("CAR4").slot());
        var afterRefill = service.snapshot();
        assertTrue(afterRefill.isFull());
        assertEquals(3, afterRefill.occupied());
        assertEquals(0, afterRefill.available());
        assertFalse(afterCheckout.isFull());
        assertEquals(2, afterCheckout.occupied());
        assertEquals(1, afterCheckout.available());
        assertFalse(partial.isFull());
        assertEquals(1, partial.occupied());
        assertEquals(2, partial.available());
        assertFalse(empty.isFull());
    }

    static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-08T08:00:00Z");
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
