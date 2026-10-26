package ma.smartcampus.service;

import java.util.List;
import ma.smartcampus.dto.RoomResponse;
import ma.smartcampus.exception.InvalidRequestException;
import ma.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;

@Service
public class RoomService {
    private final RoomRepository rooms;
    public RoomService(RoomRepository rooms) { this.rooms = rooms; }

    public List<RoomResponse> catalogue(String name, Integer minCapacity) {
        if (minCapacity != null && minCapacity < 1) {
            throw new InvalidRequestException("minCapacity doit être un entier positif");
        }
        String cleaned = (name == null || name.isBlank()) ? null : name.trim();
        return rooms.search(cleaned, minCapacity).stream().map(RoomResponse::from).toList();
    }
}