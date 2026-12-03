package ma.emsi.smartlogistics.client.service;

import ma.emsi.smartlogistics.client.domain.Client;
import ma.emsi.smartlogistics.client.domain.ClientRepository;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientRequest;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientResponse;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientStats;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Règles métier des clients : unicité de l'e-mail, code client séquentiel, activation. */
@Service
@Transactional
public class ClientService {

    private final ClientRepository repository;

    public ClientService(ClientRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<ClientResponse> search(String q, Pageable pageable) {
        // Chaîne vide plutôt que null : PostgreSQL ne sait pas typer un paramètre null dans lower(...).
        String term = q == null ? "" : q.trim();
        return repository.search(term, pageable).map(ClientResponse::of);
    }

    @Transactional(readOnly = true)
    public ClientResponse get(Long id) {
        return ClientResponse.of(find(id));
    }

    public ClientResponse create(ClientRequest r) {
        if (repository.existsByEmailIgnoreCase(r.email())) {
            throw new BusinessRuleException("Un client utilise déjà l'e-mail " + r.email());
        }
        long next = (repository.maxId() == null ? 0 : repository.maxId()) + 1;
        Client c = new Client("CL-%04d".formatted(next), r.companyName(), r.contactName(), r.email().toLowerCase(), r.phone(),
                r.address(), r.city());
        return ClientResponse.of(repository.save(c));
    }

    public ClientResponse update(Long id, ClientRequest r) {
        Client c = find(id);
        if (repository.existsByEmailIgnoreCaseAndIdNot(r.email(), id)) {
            throw new BusinessRuleException("Un autre client utilise déjà l'e-mail " + r.email());
        }
        c.update(r.companyName(), r.contactName(), r.email().toLowerCase(), r.phone(), r.address(), r.city());
        return ClientResponse.of(c);
    }

    public ClientResponse setActive(Long id, boolean active) {
        Client c = find(id);
        c.setActive(active);
        return ClientResponse.of(c);
    }

    @Transactional(readOnly = true)
    public ClientStats stats() {
        return new ClientStats(repository.count(), repository.countByActiveTrue());
    }

    private Client find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }
}
