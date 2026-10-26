package ma.smartcampus.dto;

import ma.smartcampus.entities.Room;

public record RoomResponse(Long id, String name, int capacity, String location, boolean active) {
    public static RoomResponse from(Room r) {
        return new RoomResponse(r.getId(), r.getName(), r.getCapacity(), r.getLocation(), r.isActive());
    }
}