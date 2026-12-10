package com.kairiz.parking;

import java.time.Duration;
import java.util.NoSuchElementException;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import static org.junit.jupiter.api.Assertions.*;

class ParkingBillingBoundaryTest {
    // Explicit expected rupee amounts: do not reproduce the production rounding formula here.
    static Stream<Arguments> billingCases() {
        return Stream.of(
                Arguments.of("backward more than an hour", "-PT2H", 40L, 0L),
                Arguments.of("backward one hour", "-PT1H", 40L, 0L),
                Arguments.of("backward one minute", "-PT1M", 40L, 0L),
                Arguments.of("backward one nanosecond", "-PT0.000000001S", 40L, 0L),
                Arguments.of("immediate checkout", "PT0S", 40L, 0L),
                Arguments.of("one nanosecond", "PT0.000000001S", 40L, 0L),
                Arguments.of("one second", "PT1S", 40L, 0L),
                Arguments.of("one minute", "PT1M", 40L, 1L),
                Arguments.of("59 minutes", "PT59M", 40L, 59L),
                Arguments.of("one nanosecond before one hour", "PT59M59.999999999S", 40L, 59L),
                Arguments.of("exactly one hour", "PT1H", 40L, 60L),
                Arguments.of("one hour plus one nanosecond", "PT1H0.000000001S", 80L, 60L),
                Arguments.of("one hour plus half a second", "PT1H0.5S", 80L, 60L),
                Arguments.of("one hour plus one second", "PT1H1S", 80L, 60L),
                Arguments.of("61 minutes", "PT61M", 80L, 61L),
                Arguments.of("one nanosecond before two hours", "PT1H59M59.999999999S", 80L, 119L),
                Arguments.of("exactly two hours", "PT2H", 80L, 120L),
                Arguments.of("two hours plus one nanosecond", "PT2H0.000000001S", 120L, 120L),
                Arguments.of("exactly 24 hours", "PT24H", 960L, 1440L),
                Arguments.of("24 hours plus one nanosecond", "PT24H0.000000001S", 1000L, 1440L),
                Arguments.of("49 hours plus one minute", "PT49H1M", 2000L, 2941L));
    }

    @ParameterizedTest(name = "{0}: {2} rupees")
    @MethodSource("billingCases")
    void PL002_chargesEveryStartedHourWithOneHourMinimum(
            String scenario, String elapsed, long expectedFee, long expectedMinutes) {
        var clock = new ParkingServiceTest.MutableClock();
        var service = new ParkingService(3, clock);
        var ticket = service.park("CAR1");
        var other = service.park("CAR2");
        var duration = Duration.parse(elapsed);
        clock.advance(duration);

        var receipt = service.exit(ticket.id());

        assertAll(scenario,
                () -> assertEquals(expectedFee, receipt.fee()),
                () -> assertEquals(expectedMinutes, receipt.parkedMinutes()),
                () -> assertEquals(ticket.id(), receipt.ticketId()),
                () -> assertEquals(ticket.plate(), receipt.plate()),
                () -> assertEquals(ticket.slot(), receipt.slot()),
                () -> assertEquals(ticket.enteredAt(), receipt.enteredAt()),
                () -> assertEquals(ticket.enteredAt().plus(duration), receipt.exitedAt()),
                () -> assertEquals(java.util.List.of(other), service.snapshot().tickets()),
                () -> assertEquals(1, service.snapshot().occupied()),
                () -> assertThrows(NoSuchElementException.class, () -> service.exit(ticket.id())),
                () -> assertEquals(ticket.slot(), service.park("CAR3").slot()));
    }
}
