package com.kairiz.parking;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/parking")
public class ParkingController {
    private final ParkingService service;

    public ParkingController(ParkingService service) { this.service = service; }

    @GetMapping
    public ParkingService.Snapshot snapshot() { return service.snapshot(); }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public ParkingService.Ticket park(@RequestBody EntryRequest request) {
        return service.park(request.plate());
    }

    @DeleteMapping("/entries/{ticketId}")
    public ParkingService.Receipt exit(@PathVariable String ticketId) { return service.exit(ticketId); }

    public record EntryRequest(String plate) {}
}
