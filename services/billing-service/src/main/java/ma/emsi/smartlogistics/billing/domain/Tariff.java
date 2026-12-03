package ma.emsi.smartlogistics.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Grille tarifaire versionnée : une seule est active ; une modification crée une nouvelle version (traçabilité des devis). */
@Entity
@Table(name = "tariffs")
public class Tariff {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String version;

    /** Frais fixes de prise en charge (MAD HT). */
    @Column(name = "base_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseFee;

    /** Prix du km jusqu'à {@link #DEGRESSIVE_FROM_KM}. */
    @Column(name = "per_km", nullable = false, precision = 10, scale = 3)
    private BigDecimal perKm;

    /** Prix du km au-delà (tarif dégressif longue distance). */
    @Column(name = "per_km_long", nullable = false, precision = 10, scale = 3)
    private BigDecimal perKmLong;

    @Column(name = "per_kg", nullable = false, precision = 10, scale = 3)
    private BigDecimal perKg;

    /** Majoration du service express, en pourcentage du sous-total. */
    @Column(name = "express_surcharge_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal expressSurchargePct;

    @Column(name = "tva_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal tvaRate;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false, length = 60)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static final double DEGRESSIVE_FROM_KM = 200.0;

    protected Tariff() {
    }

    public Tariff(String version, BigDecimal baseFee, BigDecimal perKm, BigDecimal perKmLong, BigDecimal perKg,
                  BigDecimal expressSurchargePct, BigDecimal tvaRate, String createdBy) {
        this.version = version;
        this.baseFee = baseFee;
        this.perKm = perKm;
        this.perKmLong = perKmLong;
        this.perKg = perKg;
        this.expressSurchargePct = expressSurchargePct;
        this.tvaRate = tvaRate;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public Long getId() { return id; }
    public String getVersion() { return version; }
    public BigDecimal getBaseFee() { return baseFee; }
    public BigDecimal getPerKm() { return perKm; }
    public BigDecimal getPerKmLong() { return perKmLong; }
    public BigDecimal getPerKg() { return perKg; }
    public BigDecimal getExpressSurchargePct() { return expressSurchargePct; }
    public BigDecimal getTvaRate() { return tvaRate; }
    public boolean isActive() { return active; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
