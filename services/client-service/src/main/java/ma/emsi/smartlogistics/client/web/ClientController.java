package ma.emsi.smartlogistics.client.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ma.emsi.smartlogistics.client.service.ClientService;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientRequest;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientResponse;
import ma.emsi.smartlogistics.client.web.ClientDtos.ClientStats;
import ma.emsi.smartlogistics.starter.CurrentUser;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clients")
@Tag(name = "Clients", description = "Gestion des clients expéditeurs")
public class ClientController {

    private final ClientService service;

    public ClientController(ClientService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Rechercher les clients (nom, contact, ville, code), paginé")
    public Page<ClientResponse> search(@RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return service.search(q, PageRequest.of(page, Math.min(size, 100), Sort.by("companyName")));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Détail d'un client (un compte CLIENT ne voit que sa propre fiche)")
    public ClientResponse get(@PathVariable Long id) {
        if (CurrentUser.hasRole("CLIENT") && !CurrentUser.hasRole("ADMIN") && !CurrentUser.hasRole("DISPATCHER")
                && CurrentUser.clientId().map(c -> !c.equals(id)).orElse(true)) {
            throw new AccessDeniedException("Fiche d'un autre client");
        }
        return service.get(id);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Fiche du client connecté")
    public ClientResponse me() {
        Long id = CurrentUser.clientId().orElseThrow(() -> new ResourceNotFoundException("Client rattaché au compte", CurrentUser.username()));
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Créer un client")
    public ClientResponse create(@Valid @RequestBody ClientRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Modifier un client")
    public ClientResponse update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activer ou désactiver un client")
    public ClientResponse setActive(@PathVariable Long id, @RequestParam boolean active) {
        return service.setActive(id, active);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Indicateurs : nombre de clients et de clients actifs")
    public ClientStats stats() {
        return service.stats();
    }
}
