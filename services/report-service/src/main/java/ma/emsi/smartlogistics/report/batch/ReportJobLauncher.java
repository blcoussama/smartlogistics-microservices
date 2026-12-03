package ma.emsi.smartlogistics.report.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/** Lance le job : chaque nuit à 00:05 (heure du Maroc) pour la veille, ou à la demande depuis l'API. */
@Component
public class ReportJobLauncher {

    private static final Logger log = LoggerFactory.getLogger(ReportJobLauncher.class);

    private final JobLauncher launcher;
    private final Job job;
    private final Path dir;

    public ReportJobLauncher(JobLauncher launcher, Job dailyActivityReport, @Value("${app.reports.dir:./reports-output}") String dir) {
        this.launcher = launcher;
        this.job = dailyActivityReport;
        this.dir = Path.of(dir).toAbsolutePath();
    }

    public JobExecution run(LocalDate day) throws Exception {
        Files.createDirectories(dir);
        JobExecution execution = launcher.run(job, new JobParametersBuilder()
                .addString("day", day.toString())
                .addString("outputFile", dir.resolve("activite-" + day + ".csv").toString(), false)
                .addLong("requestedAt", System.currentTimeMillis()) // autorise la régénération d'un même jour
                .toJobParameters());
        log.info("Rapport du {} : {} ({} ms)", day, execution.getStatus(),
                execution.getEndTime() == null ? -1 : java.time.Duration.between(execution.getStartTime(), execution.getEndTime()).toMillis());
        return execution;
    }

    @Scheduled(cron = "${app.reports.cron:0 5 0 * * *}", zone = "Africa/Casablanca")
    public void nightly() throws Exception {
        run(LocalDate.now(DailyReportJobConfig.ZONE).minusDays(1));
    }
}
