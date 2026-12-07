package it.pqcx1.demo;

import it.pqcx1.spring.EnablePQCX;
import it.pqcx1.spring.PqcxKeys;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnablePQCX
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    /** Chiavi ML-KEM del server: generate al primo avvio e poi riutilizzate. */
    @Bean
    PqcxKeys pqcxKeys(@Value("${pqcx.keys-dir:keys}") Path dir) {
        return PqcxKeys.loadOrCreate(dir);
    }
}
