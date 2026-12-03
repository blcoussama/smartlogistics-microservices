package ma.emsi.smartlogistics.billing.messaging;

import java.math.BigDecimal;

/** Événement applicatif : une facture vient d'être émise (relayé vers RabbitMQ après le commit). */
public record InvoiceIssued(Long invoiceId, String number, Long shipmentId, String trackingNumber, String clientName,
                            String clientEmail, BigDecimal amountTtc) {
}
