package ma.emsi.smartlogistics.notification;

import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.notification.domain.Notification;
import ma.emsi.smartlogistics.notification.domain.NotificationRepository;
import ma.emsi.smartlogistics.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final NotificationService service = new NotificationService(repository, mail, "test@example.com");

    private NotificationMessage message(String id, String to) {
        return new NotificationMessage(id, "SHIPMENT_CREATED", to, "Objet", "Corps", 1L, "SL-1", Instant.now());
    }

    @Test
    void invalidMessageIsRejectedSoTheBinderCanDeadLetterIt() {
        assertThatThrownBy(() -> service.handle(message("1", null))).isInstanceOf(IllegalArgumentException.class);
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void alreadyProcessedMessageIsIgnored() {
        when(repository.existsByMessageId("2")).thenReturn(true);
        service.handle(message("2", "a@example.com"));
        verify(mail, never()).send(any(SimpleMailMessage.class));
        verify(repository, never()).save(any());
    }

    @Test
    void smtpFailureIsRecordedAsFailed() {
        doThrow(new MailSendException("SMTP indisponible")).when(mail).send(any(SimpleMailMessage.class));
        service.handle(message("3", "a@example.com"));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(Notification.Status.FAILED);
        assertThat(saved.getValue().getError()).contains("SMTP indisponible");
    }
}
