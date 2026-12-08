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

    static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-08T08:00:00Z");
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
