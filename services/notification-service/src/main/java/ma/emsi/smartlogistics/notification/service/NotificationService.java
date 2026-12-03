package ma.emsi.smartlogistics.notification.service;

import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.notification.domain.Notification;
import ma.emsi.smartlogistics.notification.domain.NotificationRepository;
import ma.emsi.smartlogistics.notification.web.NotificationDtos.NotificationResponse;
import ma.emsi.smartlogistics.notification.web.NotificationDtos.NotificationStats;
import ma.emsi.smartlogistics.starter.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;
    private final JavaMailSender mail;
    private final String from;

    public NotificationService(NotificationRepository repository, JavaMailSender mail,
                               @Value("${app.mail.from:SmartLogistics <no-reply@smartlogistics.example.com>}") String from) {
        this.repository = repository;
        this.mail = mail;
        this.from = from;
    }

    /**
     * Traite une demande de notification. Un message invalide lève une exception : le binder le réessaie, puis le range
     * dans la file d'erreurs (DLQ). Un serveur SMTP indisponible est tracé en échec (FAILED) sans bloquer la file.
     * Idempotent sur l'identifiant du message (livraison « au moins une fois »).
     */
    @Transactional
    public void handle(NotificationMessage m) {
        if (m.id() == null || m.recipientEmail() == null || m.recipientEmail().isBlank() || m.subject() == null) {
            throw new IllegalArgumentException("Notification invalide (identifiant, destinataire ou objet manquant) : " + m);
        }
        if (repository.existsByMessageId(m.id())) {
            log.info("Notification {} déjà traitée : ignorée", m.id());
            return;
        }
        Notification n = new Notification(m.id(), m.category(), m.recipientEmail(), m.subject(),
                m.body() == null ? "" : m.body(), m.shipmentId(), m.trackingNumber());
        try {
            SimpleMailMessage email = new SimpleMailMessage();
            email.setFrom(from);
            email.setTo(m.recipientEmail());
            email.setSubject(m.subject());
            email.setText(n.getBody());
            mail.send(email);
            n.sent();
            log.info("E-mail « {} » envoyé à {}", m.subject(), m.recipientEmail());
        } catch (MailException e) {
            n.failed(e.getMessage());
            log.error("Échec d'envoi de l'e-mail {} à {} : {}", m.id(), m.recipientEmail(), e.getMessage());
        }
        repository.save(n);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(String trackingNumber, Pageable pageable) {
        if (CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER")) {
            return (trackingNumber == null ? repository.findAll(pageable) : repository.findByTrackingNumber(trackingNumber, pageable))
                    .map(NotificationResponse::of);
        }
        String email = CurrentUser.verifiedEmail().orElseThrow(() -> new AccessDeniedException("Adresse e-mail absente ou non vérifiée"));
        return repository.findByRecipientIgnoreCase(email, pageable).map(NotificationResponse::of);
    }

    @Transactional(readOnly = true)
    public NotificationStats stats() {
        Map<String, Long> byCategory = new LinkedHashMap<>();
        repository.countByCategory().forEach(r -> byCategory.put((String) r[0], (Long) r[1]));
        return new NotificationStats(repository.count(), repository.countByStatus(Notification.Status.SENT),
                repository.countByStatus(Notification.Status.FAILED), byCategory);
    }
}
