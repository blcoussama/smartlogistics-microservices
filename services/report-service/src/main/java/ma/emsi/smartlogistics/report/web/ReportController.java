package ma.emsi.smartlogistics.report.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ma.emsi.smartlogistics.report.batch.DailyReportJobConfig;
import ma.emsi.smartlogistics.report.batch.ReportJobLauncher;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobInstance;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.core.io.FileSystemResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "Rapports", description = "Job Spring Batch quotidien (CSV + indicateurs) et vue d'ensemble")
@PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
public class ReportController {

    public record DailyReport(LocalDate day, int created, int delivered, int onTime, BigDecimal onTimeRate, int delayed,
                              int cancelled, BigDecimal revenueTtc, String topRoutes, int csvLines, LocalDateTime generatedAt) {
    }

    public record ExecutionView(Long id, String day, String status, String exitCode, LocalDateTime startTime, LocalDateTime endTime,
                                Long durationMs, List<StepView> steps) {
        static ExecutionView of(JobExecution e) {
            return new ExecutionView(e.getId(), e.getJobParameters().getString("day"), e.getStatus().name(),
                    e.getExitStatus().getExitCode(), e.getStartTime(), e.getEndTime(),
                    e.getStartTime() == null || e.getEndTime() == null ? null : Duration.between(e.getStartTime(), e.getEndTime()).toMillis(),
                    e.getStepExecutions().stream().map(s -> new StepView(s.getStepName(), s.getStatus().name(), s.getReadCount(),
                            s.getWriteCount(), s.getCommitCount())).toList());
        }
    }

    public record StepView(String name, String status, long read, long written, long commits) {
    }

    private final ReportJobLauncher launcher;
    private final JobExplorer explorer;
    private final JdbcClient jdbc;

    public ReportController(ReportJobLauncher launcher, JobExplorer explorer, JdbcClient jdbc) {
        this.launcher = launcher;
        this.explorer = explorer;
        this.jdbc = jdbc;
    }

    @PostMapping("/daily/run")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lancer le job Spring Batch pour un jour (par défaut : aujourd'hui)")
    public ExecutionView run(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) throws Exception {
        return ExecutionView.of(launcher.run(day != null ? day : LocalDate.now(java.time.ZoneId.of("Africa/Casablanca"))));
    }

    @GetMapping("/daily")
    @Operation(summary = "Rapports quotidiens générés")
    public List<DailyReport> reports() {
        return jdbc.sql("SELECT * FROM daily_reports ORDER BY report_day DESC LIMIT 60").query(this::map).list();
    }

    @GetMapping("/daily/{day}")
    public DailyReport report(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        return jdbc.sql("SELECT * FROM daily_reports WHERE report_day = :d").param("d", Date.valueOf(day)).query(this::map)
                .optional().orElseThrow(() -> new ResourceNotFoundException("Rapport", day));
    }

    @GetMapping("/daily/{day}/csv")
    @Operation(summary = "Télécharger le CSV détaillé du jour")
    public ResponseEntity<FileSystemResource> csv(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        String file = jdbc.sql("SELECT csv_file FROM daily_reports WHERE report_day = :d").param("d", Date.valueOf(day))
                .query(String.class).optional().orElseThrow(() -> new ResourceNotFoundException("Rapport", day));
        if (!Files.exists(Path.of(file))) {
            throw new ResourceNotFoundException("Fichier CSV", day);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("activite-" + day + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(new FileSystemResource(file));
    }

    @GetMapping("/executions")
    @Operation(summary = "Dernières exécutions du job (JobRepository Spring Batch)")
    public List<ExecutionView> executions() {
        List<JobInstance> instances = explorer.getJobInstances(DailyReportJobConfig.JOB_NAME, 0, 20);
        return instances.stream().flatMap(i -> explorer.getJobExecutions(i).stream()).map(ExecutionView::of).toList();
    }

    @GetMapping("/overview")
    @Operation(summary = "Vue d'ensemble (modèle de lecture) : volumes par statut et par destination, chiffre d'affaires")
    public Map<String, Object> overview() {
        return Map.of(
                "byStatus", jdbc.sql("SELECT status, count(*) AS n FROM shipment_facts GROUP BY status ORDER BY status")
                        .query((rs, i) -> Map.of("status", rs.getString(1), "count", rs.getLong(2))).list(),
                "byDestination", jdbc.sql("SELECT destination_city, count(*) FROM shipment_facts GROUP BY 1 ORDER BY 2 DESC LIMIT 8")
                        .query((rs, i) -> Map.of("city", rs.getString(1), "count", rs.getLong(2))).list(),
                "revenueTtc", jdbc.sql("SELECT coalesce(sum(price_ttc), 0) FROM shipment_facts WHERE status = 'DELIVERED'")
                        .query(BigDecimal.class).single(),
                "averageDeliveryHours", jdbc.sql("SELECT coalesce(round(avg(extract(epoch FROM delivered_at - created_at)) / 3600, 1), 0) "
                        + "FROM shipment_facts WHERE delivered_at IS NOT NULL").query(BigDecimal.class).single());
    }

    private DailyReport map(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new DailyReport(rs.getDate("report_day").toLocalDate(), rs.getInt("created_count"), rs.getInt("delivered_count"),
                rs.getInt("on_time_count"), rs.getBigDecimal("on_time_rate"), rs.getInt("delayed_count"),
                rs.getInt("cancelled_count"), rs.getBigDecimal("revenue_ttc"), rs.getString("top_routes"), rs.getInt("csv_lines"),
                rs.getTimestamp("generated_at").toLocalDateTime());
    }
}
