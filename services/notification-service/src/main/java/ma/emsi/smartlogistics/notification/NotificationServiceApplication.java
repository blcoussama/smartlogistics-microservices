package ma.emsi.smartlogistics.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notifications : consommateurs Spring Cloud Stream écrits comme de simples fonctions ({@code Consumer}) et branchés
 * par configuration sur RabbitMQ (commandes de notification) et sur Kafka (alertes de retard).
 */
@SpringBootApplication
public class NotificationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
