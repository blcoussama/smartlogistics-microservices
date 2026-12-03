package ma.emsi.smartlogistics.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Facturation : moteur de tarification exposé en gRPC (port 9090) et factures émises à la livraison (Kafka). */
@SpringBootApplication
public class BillingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }
}
