package com.kairiz.parking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ParkingApiRegressionTest {
    private final ParkingServiceTest.MutableClock clock = new ParkingServiceTest.MutableClock();
    private final ParkingService service = new ParkingService(3, clock);
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private MockMvc mvc;

    @BeforeEach void setUp() {
        // Exercise the real controller, service and error handler with a deterministic clock.
        mvc = MockMvcBuilders.standaloneSetup(new ParkingController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @ParameterizedTest(name = "HTTP {0}: {2} rupees")
    @MethodSource("com.kairiz.parking.ParkingBillingBoundaryTest#billingCases")
    void PL002_checkoutReturnsCorrectFeeAndReceipt(
            String scenario, String elapsed, long expectedFee, long expectedMinutes) throws Exception {
        var ticketId = enter("CAR1");
        var enteredAt = clock.instant();
        clock.advance(Duration.parse(elapsed));
        mvc.perform(delete("/api/parking/entries/{id}", ticketId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(ticketId))
                .andExpect(jsonPath("$.plate").value("CAR1"))
                .andExpect(jsonPath("$.slot").value(1))
                .andExpect(jsonPath("$.enteredAt").value(enteredAt.toString()))
                .andExpect(jsonPath("$.exitedAt").value(clock.instant().toString()))
                .andExpect(jsonPath("$.parkedMinutes").value(expectedMinutes))
                .andExpect(jsonPath("$.fee").value(expectedFee));
        assertEquals(0, service.snapshot().occupied());
        mvc.perform(delete("/api/parking/entries/{id}", ticketId))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest
    @CsvSource({"TN01AB1234,tn01ab1234", "tn01ab1234,TN01AB1234",
            "Tn01Ab1234,tN01aB1234", "TN01AB1234,TN01AB1234"})
    void PL001_duplicateReturnsConflictAndPreservesOriginalTicket(String original, String duplicate)
            throws Exception {
        var id = enter(original);
        var before = service.snapshot();
        mvc.perform(post("/api/parking/entries").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("plate", " " + duplicate + " "))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").isNotEmpty());
        assertEquals(before, service.snapshot());
        mvc.perform(delete("/api/parking/entries/{id}", id)).andExpect(status().isOk());
        enter(duplicate);
    }

    @Test void PL003_snapshotTracksCapacityThroughFullLotCheckoutAndRefill() throws Exception {
        assertSnapshot(0);
        var first = enter("CAR1");
        assertSnapshot(1);
        var middle = enter("CAR2");
        assertSnapshot(2);
        var last = enter("CAR3");
        assertSnapshot(3);
        var full = service.snapshot();
        mvc.perform(post("/api/parking/entries").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"OVERFLOW\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").isNotEmpty());
        assertEquals(full, service.snapshot());
        assertSnapshot(3);
        mvc.perform(delete("/api/parking/entries/{id}", middle)).andExpect(status().isOk());
        assertSnapshot(2);
        var replacement = enter("CAR4");
        assertEquals(2, service.snapshot().tickets().stream()
                .filter(ticket -> ticket.id().equals(replacement)).findFirst().orElseThrow().slot());
        assertSnapshot(3);
        mvc.perform(delete("/api/parking/entries/{id}", first)).andExpect(status().isOk());
        assertSnapshot(2);
        mvc.perform(delete("/api/parking/entries/{id}", last)).andExpect(status().isOk());
        assertSnapshot(1);
        mvc.perform(delete("/api/parking/entries/{id}", replacement)).andExpect(status().isOk());
        assertSnapshot(0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"plate\":null}", "{\"plate\":\"\"}",
            "{\"plate\":\" \"}", "{\"plate\":\"A\"}", "{\"plate\":\"@BAD\"}",
            "{\"plate\":\"ABCDEFGHIJKLMNOP\"}", "{"})
    void invalidEntryReturnsBadRequestAndPreservesState(String body) throws Exception {
        var before = service.snapshot();
        mvc.perform(post("/api/parking/entries").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertEquals(before, service.snapshot());
    }

    @Test void unknownTicketReturnsNotFoundAndPreservesState() throws Exception {
        enter("CAR1");
        var before = service.snapshot();
        mvc.perform(delete("/api/parking/entries/missing"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").isNotEmpty());
        assertEquals(before, service.snapshot());
    }

    @Test void snapshotExposesNumericOccupancyPercentageForThreeOfEightSlots() throws Exception {
        var eightSlotService = new ParkingService(8, clock);
        eightSlotService.park("CAR1");
        eightSlotService.park("CAR2");
        eightSlotService.park("CAR3");
        var eightSlotMvc = MockMvcBuilders.standaloneSetup(new ParkingController(eightSlotService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        eightSlotMvc.perform(get("/api/parking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(8))
                .andExpect(jsonPath("$.occupied").value(3))
                .andExpect(jsonPath("$.available").value(5))
                .andExpect(jsonPath("$.hourlyRate").value(40))
                .andExpect(jsonPath("$.tickets.length()").value(3))
                .andExpect(jsonPath("$.occupancyPercentage").isNumber())
                .andExpect(jsonPath("$.occupancyPercentage").value(37.5));
    }

    private String enter(String plate) throws Exception {
        var result = mvc.perform(post("/api/parking/entries").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("plate", plate))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.plate").value(plate)).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private void assertSnapshot(int occupied) throws Exception {
        var result = mvc.perform(get("/api/parking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(3))
                .andExpect(jsonPath("$.occupied").value(occupied))
                .andExpect(jsonPath("$.available").value(3 - occupied))
                .andExpect(jsonPath("$.occupancyPercentage").isNumber())
                .andExpect(jsonPath("$.occupancyPercentage").value(switch (occupied) {
                    case 0 -> 0.0;
                    case 1 -> 33.3;
                    case 2 -> 66.7;
                    case 3 -> 100.0;
                    default -> throw new IllegalArgumentException("Unexpected occupied count: " + occupied);
                }))
                .andExpect(jsonPath("$.hourlyRate").value(40))
                .andExpect(jsonPath("$.tickets.length()").value(occupied)).andReturn();
        var snapshot = json.readTree(result.getResponse().getContentAsString());
        assertEquals(true, snapshot.path("isFull").isBoolean());
        assertEquals(occupied == 3, snapshot.path("isFull").booleanValue());
        assertEquals(false, snapshot.has("full"));
    }
}
