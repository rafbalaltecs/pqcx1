package it.pqcx1.demo;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controller normale, non cifrato: convive con i {@code @PQCXController}. */
@RestController
public class InfoController {

    @GetMapping("/api/info")
    public Map<String, String> info() {
        return Map.of("servizio", "demo PQC-X1", "cifratura", "HTTQ su /api/pagamenti");
    }
}
