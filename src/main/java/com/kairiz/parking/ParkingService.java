package com.kairiz.parking;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ParkingService {
    public static final long HOURLY_RATE = 40;
    private final int capacity;
    private final Clock clock;
    private final LinkedHashMap<String, Ticket> tickets = new LinkedHashMap<>();

    @Autowired
    public ParkingService(@Value("${parking.capacity:8}") int capacity) {
        this(capacity, Clock.systemUTC());
    }

    ParkingService(int capacity, Clock clock) {
        if (capacity < 1) throw new IllegalArgumentException("Capacity must be positive.");
        this.capacity = capacity;
        this.clock = clock;
    }

    public synchronized Ticket park(String plate) {
        if (plate == null || !plate.trim().matches("[A-Za-z0-9][A-Za-z0-9 -]{1,14}")) {
            throw new IllegalArgumentException("Enter a number plate of 2 to 15 letters, digits, spaces or hyphens.");
        }
        String normalized = plate.trim();
        if (tickets.values().stream().anyMatch(ticket -> ticket.plate().equalsIgnoreCase(normalized))) {
            throw new IllegalStateException("This vehicle is already parked.");
        }
        if (tickets.size() >= capacity) throw new IllegalStateException("The parking lot is full.");
        int slot = 1;
        while (slotInUse(slot)) slot++;
        Ticket ticket = new Ticket(UUID.randomUUID().toString(), normalized, slot, clock.instant());
        tickets.put(ticket.id(), ticket);
        return ticket;
    }

    private boolean slotInUse(int slot) {
        return tickets.values().stream().anyMatch(ticket -> ticket.slot() == slot);
    }

    public synchronized Receipt exit(String ticketId) {
        Ticket ticket = tickets.get(ticketId);
        if (ticket == null) throw new NoSuchElementException("Parking ticket was not found.");
        Instant exitedAt = clock.instant();
        Duration duration = Duration.between(ticket.enteredAt(), exitedAt);
        long billedHours = 1;
        if (!duration.isNegative() && !duration.isZero()) {
            long seconds = duration.getSeconds();
            billedHours = seconds / 3600;
            if (seconds % 3600 != 0 || duration.getNano() != 0) {
                billedHours++;
            }
        }
        Receipt receipt = new Receipt(ticket.id(), ticket.plate(), ticket.slot(), ticket.enteredAt(),
                exitedAt, Math.max(0, duration.toMinutes()), billedHours * HOURLY_RATE);
        tickets.remove(ticketId);
        return receipt;
    }

    public synchronized Snapshot snapshot() {
        int available = capacity - tickets.size();
        return new Snapshot(capacity, tickets.size(), available, HOURLY_RATE, List.copyOf(tickets.values()));
    }

    public record Ticket(String id, String plate, int slot, Instant enteredAt) {}
    public record Receipt(String ticketId, String plate, int slot, Instant enteredAt,
                          Instant exitedAt, long parkedMinutes, long fee) {}
    public record Snapshot(int capacity, int occupied, int available, long hourlyRate, List<Ticket> tickets) {
        @JsonProperty("isFull")
        public boolean isFull() {
            return occupied == capacity;
        }

        @JsonProperty("occupancyPercentage")
        public double occupancyPercentage() {
            return Math.round(occupied * 1000.0 / capacity) / 10.0;
        }
    }
}
