package ma.emsi.smartlogistics.billing.service;

import ma.emsi.smartlogistics.billing.domain.Invoice;
import ma.emsi.smartlogistics.billing.domain.InvoiceRepository;
import ma.emsi.smartlogistics.billing.messaging.InvoiceIssued;
import ma.emsi.smartlogistics.billing.web.BillingDtos.BillingStats;
import ma.emsi.smartlogistics.billing.web.BillingDtos.InvoiceResponse;
import ma.emsi.smartlogistics.billing.web.BillingDtos.MonthlyRevenue;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.starter.CurrentUser;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@Transactional
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoices;
    private final TariffService tariffs;
    private final ApplicationEventPublisher events;

    public InvoiceService(InvoiceRepository invoices, TariffService tariffs, ApplicationEventPublisher events) {
        this.invoices = invoices;
        this.tariffs = tariffs;
        this.events = events;
    }

    /**
     * Émet la facture d'une expédition livrée. Idempotent : Kafka garantit « au moins une fois », un événement rejoué
     * (redémarrage, rééquilibrage) ne crée pas de doublon (contrôle + contrainte d'unicité sur shipment_id).
     */
    public void onShipmentEvent(ShipmentEvent e) {
        if (e.status() != ShipmentStatus.DELIVERED || e.price() == null) {
            return;
        }
        if (invoices.existsByShipmentId(e.shipmentId())) {
            log.info("Facture déjà émise pour {} : événement ignoré", e.trackingNumber());
            return;
        }
        BigDecimal ttc = e.price().setScale(2, RoundingMode.HALF_UP);
        BigDecimal rate = tariffs.current().getTvaRate();
        BigDecimal ht = ttc.divide(BigDecimal.ONE.add(rate), 2, RoundingMode.HALF_UP);
        Invoice invoice = new Invoice(e.shipmentId(), e.trackingNumber(), e.clientId(), e.clientName(), e.clientEmail(),
                e.originCity() + " → " + e.destinationCity(), e.weightKg(), e.serviceLevel(), ht, ttc.subtract(ht), ttc,
                e.deliveredAt());
        invoices.saveAndFlush(invoice);
        invoice.assignNumber();
        events.publishEvent(new InvoiceIssued(invoice.getId(), invoice.getNumber(), invoice.getShipmentId(),
                invoice.getTrackingNumber(), invoice.getClientName(), invoice.getClientEmail(), invoice.getAmountTtc()));
        log.info("Facture {} émise pour {} : {} MAD TTC", invoice.getNumber(), e.trackingNumber(), ttc);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> list(Invoice.Status status, Pageable pageable) {
        Page<Invoice> page;
        if (isManager()) {
            page = status == null ? invoices.findAll(pageable) : invoices.findByStatus(status, pageable);
        } else {
            Long clientId = CurrentUser.clientId().orElseThrow(() -> new AccessDeniedException("Compte non rattaché à un client"));
            page = status == null ? invoices.findByClientId(clientId, pageable)
                    : invoices.findByClientIdAndStatus(clientId, status, pageable);
        }
        return page.map(InvoiceResponse::of);
    }

    @Transactional(readOnly = true)
    public Invoice get(Long id) {
        Invoice i = invoices.findById(id).orElseThrow(() -> new ResourceNotFoundException("Facture", id));
        if (!isManager() && !CurrentUser.clientId().map(c -> c.equals(i.getClientId())).orElse(false)) {
            throw new AccessDeniedException("Facture d'un autre client");
        }
        return i;
    }

    public InvoiceResponse pay(Long id) {
        Invoice i = invoices.findById(id).orElseThrow(() -> new ResourceNotFoundException("Facture", id));
        i.markPaid();
        return InvoiceResponse.of(i);
    }

    @Transactional(readOnly = true)
    public BillingStats stats() {
        List<MonthlyRevenue> months = invoices.revenueByMonth().stream()
                .map(r -> new MonthlyRevenue((String) r[0], new BigDecimal(r[1].toString()))).toList();
        return new BillingStats(invoices.countByStatus(Invoice.Status.ISSUED), invoices.countByStatus(Invoice.Status.PAID),
                invoices.totalByStatus(Invoice.Status.ISSUED), invoices.totalByStatus(Invoice.Status.PAID), months);
    }

    private static boolean isManager() {
        return CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER");
    }
}
