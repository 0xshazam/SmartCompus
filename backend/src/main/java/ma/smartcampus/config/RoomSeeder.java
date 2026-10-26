package ma.smartcampus.config;

import ma.smartcampus.entities.Room;
import ma.smartcampus.repository.RoomRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class RoomSeeder implements ApplicationRunner {
    private final RoomRepository rooms;
    public RoomSeeder(RoomRepository rooms) { this.rooms = rooms; }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (rooms.count() > 0) return;   // ne jamais écraser des données existantes
        rooms.save(new Room("Salle A101", 30, "Bâtiment A, 1er étage"));
        rooms.save(new Room("Salle A102", 45, "Bâtiment A, 1er étage"));
        rooms.save(new Room("Amphi 1", 200, "Bâtiment Central"));
        rooms.save(new Room("Labo Info 1", 24, "Bâtiment B, rez-de-chaussée"));
        Room closed = new Room("Salle B201 (travaux)", 20, "Bâtiment B, 2e étage");
        closed.setActive(false);          // doit rester invisible dans le catalogue
        rooms.save(closed);
    }
}