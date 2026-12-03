package ma.emsi.smartlogistics.simulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Remplace les boîtiers GPS embarqués pour la démonstration (aucune donnée GPS réelle n'est disponible). */
@SpringBootApplication
@EnableScheduling
public class VehicleSimulatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(VehicleSimulatorApplication.class, args);
    }
}
