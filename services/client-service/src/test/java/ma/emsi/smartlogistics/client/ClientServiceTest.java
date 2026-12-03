package ma.emsi.smartlogistics.client;

import ma.emsi.smartlogistics.client.domain.Client;
import ma.emsi.smartlogistics.client.domain.ClientRepository;
import ma.emsi.smartlogistics.client.service.ClientService;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientRequest;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tests unitaires des règles métier des clients (dépôt simulé par Mockito). */
@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

    @Mock
    ClientRepository repository;

    @InjectMocks
    ClientService service;

    private final ClientRequest request = new ClientRequest("Nord Fret", "Ali Amrani", "Ali@Nord-Fret.example.com",
            "+212 600 00 00 00", "Port de Tanger", "Tanger");

    @Test
    void createGeneratesSequentialCodeAndLowercasesEmail() {
        when(repository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(repository.maxId()).thenReturn(8L);
        when(repository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

        var created = service.create(request);

        assertThat(created.code()).isEqualTo("CL-0009");
        assertThat(created.email()).isEqualTo("ali@nord-fret.example.com");
        assertThat(created.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase(request.email())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("déjà");
        verify(repository, never()).save(any());
    }

    @Test
    void getUnknownClientThrowsNotFound() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deactivateClient() {
        Client c = new Client("CL-0001", "Atlas", "Samira", "a@example.com", null, null, "Tanger");
        when(repository.findById(1L)).thenReturn(Optional.of(c));

        assertThat(service.setActive(1L, false).active()).isFalse();
    }
}
