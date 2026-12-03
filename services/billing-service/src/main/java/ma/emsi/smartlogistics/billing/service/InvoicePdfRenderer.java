package ma.emsi.smartlogistics.billing.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import ma.emsi.smartlogistics.billing.domain.Invoice;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Facture au format PDF (OpenPDF), téléchargeable depuis l'application. */
@Component
public class InvoicePdfRenderer {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.of("Africa/Casablanca"));
    private static final Color BRAND = new Color(0x1F, 0x4E, 0x79);

    public byte[] render(Invoice i) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 48, 48, 56, 56);
        PdfWriter.getInstance(doc, out);
        doc.open();
        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, BRAND);
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font small = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);

        doc.add(new Paragraph("SmartLogistics", title));
        doc.add(new Paragraph("Transport et livraison de marchandises — Maroc", small));
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("FACTURE " + i.getNumber(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14)));
        doc.add(new Paragraph("Émise le " + DAY.format(i.getIssuedAt())
                + (i.getDeliveredAt() != null ? " · livraison du " + DAY.format(i.getDeliveredAt()) : ""), normal));
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Client : " + i.getClientName(), bold));
        if (i.getClientEmail() != null) {
            doc.add(new Paragraph(i.getClientEmail(), normal));
        }
        doc.add(new Paragraph(" "));

        PdfPTable lines = new PdfPTable(new float[]{5, 2, 2, 2});
        lines.setWidthPercentage(100);
        for (String h : new String[]{"Désignation", "Poids", "Service", "Montant HT"}) {
            PdfPCell c = new PdfPCell(new Phrase(h, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE)));
            c.setBackgroundColor(BRAND);
            c.setPadding(6);
            lines.addCell(c);
        }
        lines.addCell(cell("Transport " + pdfText(i.getRoute()) + "\nExpédition " + i.getTrackingNumber(), normal, Element.ALIGN_LEFT));
        lines.addCell(cell(String.format(Locale.FRANCE, "%.1f kg", i.getWeightKg()), normal, Element.ALIGN_RIGHT));
        lines.addCell(cell(i.getServiceLevel(), normal, Element.ALIGN_CENTER));
        lines.addCell(cell(money(i.getAmountHt()), normal, Element.ALIGN_RIGHT));
        doc.add(lines);

        PdfPTable totals = new PdfPTable(new float[]{5, 4});
        totals.setWidthPercentage(55);
        totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totals.setSpacingBefore(12);
        totals.addCell(cell("Total HT", normal, Element.ALIGN_LEFT));
        totals.addCell(cell(money(i.getAmountHt()), normal, Element.ALIGN_RIGHT));
        totals.addCell(cell("TVA 20 %", normal, Element.ALIGN_LEFT));
        totals.addCell(cell(money(i.getTva()), normal, Element.ALIGN_RIGHT));
        totals.addCell(cell("Total TTC", bold, Element.ALIGN_LEFT));
        totals.addCell(cell(money(i.getAmountTtc()), bold, Element.ALIGN_RIGHT));
        doc.add(totals);

        doc.add(new Paragraph(" "));
        doc.add(new Paragraph(i.getStatus() == Invoice.Status.PAID
                ? "Facture réglée le " + DAY.format(i.getPaidAt()) + "." : "Facture à régler sous 30 jours.", normal));
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Document généré par SmartLogistics (projet académique, données fictives).", small));
        doc.close();
        return out.toByteArray();
    }

    /** Les polices standard PDF (WinAnsi) n'ont pas la flèche « → » : remplacée par un tiret demi-cadratin. */
    static String pdfText(String text) {
        return text == null ? "" : text.replace("→", "–");
    }

    private static PdfPCell cell(String text, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setHorizontalAlignment(align);
        c.setPadding(6);
        return c;
    }

    private static String money(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.FRANCE);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        // Java 21 groupe les milliers avec une espace fine insécable, absente de la police Helvetica standard.
        return f.format(v).replace('\u202F', ' ').replace('\u00A0', ' ') + " MAD";
    }
}
