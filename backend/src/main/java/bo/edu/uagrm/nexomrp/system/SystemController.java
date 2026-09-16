package bo.edu.uagrm.nexomrp.system;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    @GetMapping("/info")
    Map<String, Object> info() {
        return Map.of(
                "name", "NexoMRP",
                "status", "UP",
                "timestamp", Instant.now(),
                "architecture", "modular-monolith");
    }
}
