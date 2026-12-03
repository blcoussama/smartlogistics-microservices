package ma.emsi.smartlogistics.fleet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Microservice de la flotte : véhicules, chauffeurs, disponibilités (mises à jour par les événements d'expédition). */
@SpringBootApplication
public class FleetServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(FleetServiceApplication.class, args);
    }
}
