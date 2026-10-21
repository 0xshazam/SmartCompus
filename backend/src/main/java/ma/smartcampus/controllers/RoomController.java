package ma.smartcampus.controllers;

import java.util.List;
import ma.smartcampus.dto.RoomResponse;
import ma.smartcampus.service.RoomService;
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
}