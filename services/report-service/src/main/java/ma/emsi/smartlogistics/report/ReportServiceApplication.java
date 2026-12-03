package ma.emsi.smartlogistics.report;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Reporting : un modèle de lecture (CQRS) alimenté par les événements Kafka, et un job Spring Batch quotidien qui
 * produit le rapport d'activité (CSV détaillé + indicateurs).
 */
@SpringBootApplication
@EnableScheduling
public class ReportServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReportServiceApplication.class, args);
    }
}
