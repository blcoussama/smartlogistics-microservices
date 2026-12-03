package ma.emsi.smartlogistics.report.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.database.JdbcCursorItemReader;
import org.springframework.batch.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Job Spring Batch « dailyActivityReport » (paramètre {@code day}) :
 * <ol>
 *   <li>{@code exportShipments} — étape par lots (chunk de 100) : lecture curseur JDBC du modèle de lecture,
 *       traitement (ponctualité), écriture d'un CSV (séparateur « ; », lisible par Excel) ;</li>
 *   <li>{@code computeKpis} — tasklet : indicateurs du jour enregistrés dans {@code daily_reports}.</li>
 * </ol>
 * Les exécutions (statut, lignes lues/écrites, durée) sont tracées dans les tables du JobRepository.
 */
@Configuration
public class DailyReportJobConfig {

    public static final String JOB_NAME = "dailyActivityReport";
    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZONE);

    @Bean
    Job dailyActivityReport(JobRepository repository, Step exportShipments, Step computeKpis) {
        return new JobBuilder(JOB_NAME, repository).start(exportShipments).next(computeKpis).build();
    }

    @Bean
    Step exportShipments(JobRepository repository, PlatformTransactionManager tx, JdbcCursorItemReader<ActivityLine> activityReader,
                         FlatFileItemWriter<ActivityLine> activityWriter) {
        return new StepBuilder("exportShipments", repository)
                .<ActivityLine, ActivityLine>chunk(100, tx)
                .reader(activityReader)
                .processor(punctuality())
                .writer(activityWriter)
                .build();
    }

    @Bean
    Step computeKpis(JobRepository repository, PlatformTransactionManager tx, KpiTasklet kpiTasklet) {
        return new StepBuilder("computeKpis", repository).tasklet(kpiTasklet, tx).build();
    }

    @Bean
    @StepScope
    JdbcCursorItemReader<ActivityLine> activityReader(DataSource dataSource, @Value("#{jobParameters['day']}") String day) {
        LocalDate d = LocalDate.parse(day);
        return new JdbcCursorItemReaderBuilder<ActivityLine>()
                .name("activityReader")
                .dataSource(dataSource)
                .sql("""
                        SELECT tracking_number, client_name, origin_city, destination_city, service_level, weight_kg, price_ttc,
                               status, created_at, planned_delivery_at, delivered_at, delayed
                        FROM shipment_facts
                        WHERE (created_at AT TIME ZONE 'Africa/Casablanca')::date = ?
                           OR (delivered_at AT TIME ZONE 'Africa/Casablanca')::date = ?
                        ORDER BY created_at
                        """)
                .preparedStatementSetter(ps -> {
                    ps.setDate(1, Date.valueOf(d));
                    ps.setDate(2, Date.valueOf(d));
                })
                .rowMapper((rs, n) -> new ActivityLine(rs.getString("tracking_number"), rs.getString("client_name"),
                        rs.getString("origin_city"), rs.getString("destination_city"), rs.getString("service_level"),
                        rs.getDouble("weight_kg"), rs.getBigDecimal("price_ttc"), rs.getString("status"),
                        instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("planned_delivery_at")),
                        instant(rs.getTimestamp("delivered_at")), rs.getBoolean("delayed"), null))
                .build();
    }

    /** Ponctualité : livrée à l'heure / en retard, ou en cours (signalée en retard ou non). */
    static ItemProcessor<ActivityLine, ActivityLine> punctuality() {
        return l -> {
            String p;
            if (l.deliveredAt() != null) {
                p = l.plannedDeliveryAt() != null && l.deliveredAt().isAfter(l.plannedDeliveryAt()) ? "LIVREE_EN_RETARD" : "LIVREE_A_L_HEURE";
            } else if ("CANCELLED".equals(l.status())) {
                p = "ANNULEE";
            } else {
                p = l.delayed() ? "EN_COURS_RISQUE_RETARD" : "EN_COURS";
            }
            return new ActivityLine(l.trackingNumber(), l.clientName(), l.originCity(), l.destinationCity(), l.serviceLevel(),
                    l.weightKg(), l.priceTtc(), l.status(), l.createdAt(), l.plannedDeliveryAt(), l.deliveredAt(), l.delayed(), p);
        };
    }

    @Bean
    @StepScope
    FlatFileItemWriter<ActivityLine> activityWriter(@Value("#{jobParameters['outputFile']}") String outputFile) {
        return new FlatFileItemWriterBuilder<ActivityLine>()
                .name("activityWriter")
                .resource(new FileSystemResource(outputFile))
                .encoding(StandardCharsets.UTF_8.name())
                .headerCallback(w -> w.write("numero_suivi;client;depart;arrivee;service;poids_kg;prix_ttc_mad;statut;"
                        + "cree_le;livraison_prevue;livree_le;ponctualite"))
                .lineAggregator(l -> String.join(";", l.trackingNumber(), csv(l.clientName()), l.originCity(), l.destinationCity(),
                        l.serviceLevel(), String.valueOf(l.weightKg()), l.priceTtc() == null ? "" : l.priceTtc().toPlainString(),
                        l.status(), time(l.createdAt()), time(l.plannedDeliveryAt()), time(l.deliveredAt()), l.punctuality()))
                .shouldDeleteIfEmpty(false)
                .build();
    }

    private static String csv(String v) {
        return v == null ? "" : v.replace(";", ",");
    }

    private static String time(Instant i) {
        return i == null ? "" : CSV_TIME.format(i);
    }

    private static Instant instant(Timestamp t) {
        return t == null ? null : t.toInstant();
    }
}
