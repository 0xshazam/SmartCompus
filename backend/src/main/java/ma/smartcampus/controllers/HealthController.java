package ma.smartcampus.controllers;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final String release;

    public HealthController(@Value("${app.release}") String release) {
        this.release = release;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "service", "smartcampus",
                "release", release);
    }
}
