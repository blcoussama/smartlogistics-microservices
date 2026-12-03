package ma.emsi.smartlogistics.billing.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ma.emsi.smartlogistics.billing.domain.Invoice;
import ma.emsi.smartlogistics.billing.service.InvoicePdfRenderer;
import ma.emsi.smartlogistics.billing.service.InvoiceService;
import ma.emsi.smartlogistics.billing.service.PricingEngine;
import ma.emsi.smartlogistics.billing.service.TariffService;
import ma.emsi.smartlogistics.billing.web.BillingDtos.BillingStats;
import ma.emsi.smartlogistics.billing.web.BillingDtos.InvoiceResponse;
import ma.emsi.smartlogistics.billing.web.BillingDtos.SimulationRequest;
import ma.emsi.smartlogistics.billing.web.BillingDtos.TariffRequest;
import ma.emsi.smartlogistics.billing.web.BillingDtos.TariffResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/billing")
@Tag(name = "Facturation", description = "Grille tarifaire versionnée, factures (émises à la livraison), PDF")
public class BillingController {

    private final TariffService tariffs;
    private final InvoiceService invoices;
    private final InvoicePdfRenderer pdf;

    public BillingController(TariffService tariffs, InvoiceService invoices, InvoicePdfRenderer pdf) {
        this.tariffs = tariffs;
        this.invoices = invoices;
        this.pdf = pdf;
    }

    @GetMapping("/tariff")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Grille tarifaire active")
    public TariffResponse currentTariff() {
        return TariffResponse.of(tariffs.current());
    }

    @GetMapping("/tariffs")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Historique des versions de la grille")
    public List<TariffResponse> tariffHistory() {
        return tariffs.history().stream().map(TariffResponse::of).toList();
    }

    @PutMapping("/tariff")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Publier une nouvelle version de la grille (prise en compte immédiate par le moteur gRPC)")
    public TariffResponse publishTariff(@Valid @RequestBody TariffRequest request) {
        return TariffResponse.of(tariffs.publish(request));
    }

    @PostMapping("/simulate")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Simuler un prix avec la grille active (même moteur que le service gRPC)")
    public PricingEngine.Breakdown simulate(@Valid @RequestBody SimulationRequest r) {
        return PricingEngine.quote(tariffs.current(), r.distanceKm(), r.weightKg(), r.serviceLevel());
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER','CLIENT')")
    @Operation(summary = "Factures (un client ne voit que les siennes)")
    public Page<InvoiceResponse> list(@RequestParam(required = false) Invoice.Status status,
                                      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return invoices.list(status, PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "issuedAt")));
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER','CLIENT')")
    public InvoiceResponse get(@PathVariable Long id) {
        return InvoiceResponse.of(invoices.get(id));
    }

    @GetMapping(value = "/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER','CLIENT')")
    @Operation(summary = "Télécharger la facture en PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        Invoice i = invoices.get(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(i.getNumber() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.render(i));
    }

    @PostMapping("/invoices/{id}/pay")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Enregistrer le règlement d'une facture")
    public InvoiceResponse pay(@PathVariable Long id) {
        return invoices.pay(id);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Chiffre d'affaires et encours")
    public BillingStats stats() {
        return invoices.stats();
    }
}
