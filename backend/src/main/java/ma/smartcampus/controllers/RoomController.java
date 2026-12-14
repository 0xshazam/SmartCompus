package ma.smartcampus.controllers;

import java.time.Instant;
import java.util.List;
import ma.smartcampus.dto.RoomResponse;
import ma.smartcampus.service.RoomService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {
    private final RoomService service;
    public RoomController(RoomService service) { this.service = service; }

    @GetMapping
    public List<RoomResponse> list(@RequestParam(required = false) String name,
                                   @RequestParam(required = false) Integer minCapacity) {
        return service.catalogue(name, minCapacity);
    }

    @GetMapping("/available")
    public List<RoomResponse> available(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endAt,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer minCapacity) {
        return service.available(startAt, endAt, name, minCapacity);
    }
}