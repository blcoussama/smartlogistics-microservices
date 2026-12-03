package ma.emsi.smartlogistics.report.batch;

import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Étape 2 : indicateurs du jour (créations, livraisons, ponctualité, chiffre d'affaires, axes les plus demandés). */
@Component
public class KpiTasklet implements Tasklet {

    private static final String DAY_OF = "(%s AT TIME ZONE 'Africa/Casablanca')::date = :day";

    private final JdbcClient jdbc;

    public KpiTasklet(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunk) {
        Map<String, Object> params = chunk.getStepContext().getJobParameters();
        LocalDate day = LocalDate.parse((String) params.get("day"));
        Date d = Date.valueOf(day);

        long created = count("SELECT count(*) FROM shipment_facts WHERE " + DAY_OF.formatted("created_at"), d);
        long delivered = count("SELECT count(*) FROM shipment_facts WHERE " + DAY_OF.formatted("delivered_at"), d);
        long onTime = count("SELECT count(*) FROM shipment_facts WHERE " + DAY_OF.formatted("delivered_at")
                + " AND delivered_at <= planned_delivery_at", d);
        long delayed = count("SELECT count(*) FROM shipment_facts WHERE delayed AND (" + DAY_OF.formatted("created_at")
                + " OR " + DAY_OF.formatted("delivered_at") + ")", d);
        long cancelled = count("SELECT count(*) FROM shipment_facts WHERE status = 'CANCELLED' AND " + DAY_OF.formatted("updated_at"), d);
        BigDecimal revenue = jdbc.sql("SELECT coalesce(sum(price_ttc), 0) FROM shipment_facts WHERE " + DAY_OF.formatted("delivered_at"))
                .param("day", d).query(BigDecimal.class).single();
        List<String> routes = jdbc.sql("SELECT origin_city || ' → ' || destination_city || ' (' || count(*) || ')' FROM shipment_facts "
                        + "WHERE " + DAY_OF.formatted("created_at") + " GROUP BY origin_city, destination_city ORDER BY count(*) DESC, 1 LIMIT 3")
                .param("day", d).query(String.class).list();
        BigDecimal rate = delivered == 0 ? null
                : BigDecimal.valueOf(onTime * 100.0 / delivered).setScale(2, RoundingMode.HALF_UP);

        StepExecution export = chunk.getStepContext().getStepExecution().getJobExecution().getStepExecutions().stream()
                .filter(s -> s.getStepName().equals("exportShipments")).findFirst().orElseThrow();

        jdbc.sql("""
                INSERT INTO daily_reports (report_day, created_count, delivered_count, on_time_count, on_time_rate, delayed_count,
                    cancelled_count, revenue_ttc, top_routes, csv_file, csv_lines, generated_at)
                VALUES (:day, :created, :delivered, :onTime, :rate, :delayed, :cancelled, :revenue, :routes, :file, :lines, :at)
                ON CONFLICT (report_day) DO UPDATE SET created_count = EXCLUDED.created_count,
                    delivered_count = EXCLUDED.delivered_count, on_time_count = EXCLUDED.on_time_count,
                    on_time_rate = EXCLUDED.on_time_rate, delayed_count = EXCLUDED.delayed_count,
                    cancelled_count = EXCLUDED.cancelled_count, revenue_ttc = EXCLUDED.revenue_ttc,
                    top_routes = EXCLUDED.top_routes, csv_file = EXCLUDED.csv_file, csv_lines = EXCLUDED.csv_lines,
                    generated_at = EXCLUDED.generated_at
                """)
                .param("day", d).param("created", created).param("delivered", delivered).param("onTime", onTime)
                .param("rate", rate).param("delayed", delayed).param("cancelled", cancelled).param("revenue", revenue)
                .param("routes", String.join(", ", routes)).param("file", params.get("outputFile"))
                .param("lines", export.getWriteCount()).param("at", Timestamp.from(Instant.now()))
                .update();
        contribution.incrementWriteCount(1);
        return RepeatStatus.FINISHED;
    }

    private long count(String sql, Date day) {
        return jdbc.sql(sql).param("day", day).query(Long.class).single();
    }
}
