package info.trizub.clamav.webclient.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import info.trizub.clamav.webclient.config.ClamdConfigurationObserver;
import info.trizub.clamav.webclient.metrics.ScanMetrics;
import info.trizub.clamav.webclient.model.*;
import info.trizub.clamav.webclient.repo.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import xyz.capybara.clamav.Platform;
import xyz.capybara.clamav.commands.scan.result.ScanResult;

@DataJpaTest(
    showSql = false,
    properties = {
      "spring.datasource.url=jdbc:h2:mem:positive_stage_audit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
      "spring.jpa.hibernate.ddl-auto=validate"
    })
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({
  ScanJobService.class,
  ScanExecutionService.class,
  UploadStorageService.class,
  UploadJobCommitter.class,
  ScanJobFinalizationService.class,
  QuarantineArtifactLedger.class,
  QuarantineArtifactCoordinator.class,
  DaemonScanPolicy.class,
  DetectionPersistenceRecoveryTest.Json.class
})
class DetectionPersistenceRecoveryTest {
  @TestConfiguration
  static class Json {
    @Bean
    ObjectMapper mapper() {
      return new ObjectMapper();
    }
  }

  @TempDir Path root;
  @Autowired ScanJobService service;
  @Autowired ScanJobRepository jobs;
  @Autowired ClamdEndpointRepository endpoints;
  @Autowired DataSource db;
  @Autowired ScanExecutionService executor;
  @Autowired QuarantineArtifactCoordinator coordinator;
  @MockitoBean SettingsService settings;
  @MockitoBean AuditService audit;
  @MockitoBean ScanMetrics metrics;
  @MockitoBean NotificationService notifications;
  @MockitoBean QuarantineService quarantine;
  @MockitoBean ClamavClientProvider provider;
  @MockitoBean ClamdConfigurationObserver observer;
  @MockitoBean EndpointService endpointService;
  ClamdEndpoint endpoint;
  JdbcTemplate sql;
  List<String> scanned = new CopyOnWriteArrayList<>();
  ThreadPoolExecutor pool;

  @BeforeEach
  void setup() throws Exception {
    ReflectionTestUtils.setField(
        coordinator, "positiveGuard", new PositiveScanGuard(root.resolve("scan-recovery")));
    jobs.deleteAll();
    endpoints.deleteAll();
    sql = new JdbcTemplate(db);
    endpoint = endpoints.saveAndFlush(new ClamdEndpoint("probe", "localhost", 3310, Platform.UNIX));
    when(settings.allowedRoots()).thenReturn(List.of(root.toRealPath()));
    when(settings.uploadDir()).thenReturn(root.resolve("uploads"));
    when(settings.uploadMaxBytes()).thenReturn(1_000_000L);
    when(settings.uploadPathScanEnabled()).thenReturn(true);
    when(settings.quarantineEnabled()).thenReturn(false);
    ClamdClient clamd = mock(ClamdClient.class);
    when(provider.clientFor(any())).thenReturn(clamd);
    when(clamd.parallelScan(any(Path.class)))
        .thenAnswer(
            inv -> {
              Path current = inv.getArgument(0);
              String value = Files.readString(current);
              scanned.add(value);
              return value.equals("original")
                  ? new ScanResult.VirusFound(
                      Map.of(current.toString(), List.of("Simulated.Detection")))
                  : ScanResult.OK.INSTANCE;
            });
    pool = (ThreadPoolExecutor) ReflectionTestUtils.getField(executor, "executor");
    assertThat(pool.getCorePoolSize()).isOne();
  }

  ScanJob afterWorker(String id) throws Exception {
    pool.submit(() -> {}).get(25, TimeUnit.SECONDS);
    assertThat(executor.isLocallyInFlight(id)).isFalse();
    ScanJob job = jobs.findById(id).orElseThrow();
    return job;
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void positiveRollbackFollowedByRecovery(boolean live) throws Exception {
    Path file = Files.writeString(root.resolve("sample.txt"), "original").toRealPath();
    sql.execute(
        "alter table scan_jobs add constraint fail_first_stage check (found_viruses_json is null)");
    String id;
    try {
      id = service.createPathJob(file.toString(), endpoint, "audit", "BROWSER").getId();
      ScanJob first = afterWorker(id);
      assertThat(scanned).containsExactly("original");
      assertThat(first.getStatus()).isEqualTo(ScanJobStatus.FINISHED);
      assertThat(first.getFoundVirusesJson()).isNull();
      assertThat(first.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
      assertThat(first.getErrorMessage()).contains("Manual review required");
      assertThat(coordinator.pendingDetection(id)).isFalse();
    } finally {
      sql.execute("alter table scan_jobs drop constraint fail_first_stage");
    }
    Files.writeString(file, "replacement");
    if (live) {
      sql.update(
          "update scan_jobs set started_at=? where id=?",
          java.sql.Timestamp.from(Instant.now().minusSeconds(310)),
          id);
      service.reconcileInterrupted();
    } else {
      service.resumeQueued();
    }
    ScanJob second = afterWorker(id);
    assertThat(scanned).containsExactly("original");
    assertThat(second.getStatus()).isEqualTo(ScanJobStatus.FINISHED);
    assertThat(second.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
    assertThat(second.getFoundVirusesJson()).isNull();
  }

  @Test
  void markerWriteFailureStillCommitsTheDaemonEvidence() throws Exception {
    Path file = Files.writeString(root.resolve("sample.txt"), "original").toRealPath();
    Path occupied = Files.writeString(root.resolve("scan-recovery"), "keep");
    // Simulate filesystem becoming read-only after checking for an earlier detection.
    PositiveScanGuard guard = new PositiveScanGuard(occupied);
    guard.protect("sample");
    assertThat(guard.pending("sample")).isTrue();
    assertThat(occupied).hasContent("keep");
    Files.delete(occupied);
    guard.committed("sample");
    assertThat(guard.pending("sample")).isFalse();
    when(provider.clientFor(any()))
        .thenAnswer(
            inv -> {
              Files.writeString(occupied, "keep");
              ClamdClient clamd = mock(ClamdClient.class);
              when(clamd.parallelScan(any(Path.class)))
                  .thenReturn(
                      new ScanResult.VirusFound(
                          Map.of(file.toString(), List.of("Simulated.Detection"))));
              return clamd;
            });
    ScanJob job =
        afterWorker(service.createPathJob(file.toString(), endpoint, "audit", "BROWSER").getId());
    assertThat(job.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
    assertThat(job.getFoundVirusesJson()).contains("Simulated.Detection");
    assertThat(occupied).hasContent("keep");
  }

  String upload() {
    var file =
        new org.springframework.mock.web.MockMultipartFile(
            "files",
            "sample.txt",
            "text/plain",
            "original".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return service.createUploadJobs(List.of(file), endpoint, "audit", "BROWSER").getFirst().getId();
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void simultaneousStageAndVerdictFailureDoesNotRescanOnReplay(boolean live) throws Exception {
    Path file = Files.writeString(root.resolve("sample.txt"), "original").toRealPath();
    sql.execute(
        "alter table scan_jobs add constraint fail_both check (found_viruses_json is null and verdict is null)");
    String id;
    try {
      id = service.createPathJob(file.toString(), endpoint, "audit", "BROWSER").getId();
      ScanJob first = afterWorker(id);
      assertThat(first.getStatus()).isEqualTo(ScanJobStatus.RUNNING);
      assertThat(first.getFoundVirusesJson()).isNull();
      assertThat(first.getVerdict()).isNull();
      assertThat(coordinator.pendingDetection(id)).isTrue();
    } finally {
      sql.execute("alter table scan_jobs drop constraint fail_both");
    }
    Files.writeString(file, "replacement");
    ReflectionTestUtils.setField(
        coordinator, "positiveGuard", new PositiveScanGuard(root.resolve("scan-recovery")));
    if (live) {
      sql.update(
          "update scan_jobs set started_at=? where id=?",
          java.sql.Timestamp.from(Instant.now().minusSeconds(310)),
          id);
      service.reconcileInterrupted();
    } else {
      service.resumeQueued();
    }
    ScanJob recovered = afterWorker(id);
    assertThat(scanned).containsExactly("original");
    assertThat(recovered.getStatus()).isEqualTo(ScanJobStatus.FINISHED);
    assertThat(recovered.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
    assertThat(coordinator.pendingDetection(id)).isFalse();
    assertThat(file).hasContent("replacement");
    ScanJob fresh =
        afterWorker(service.createPathJob(file.toString(), endpoint, "audit", "BROWSER").getId());
    assertThat(fresh.getId()).isNotEqualTo(id);
    assertThat(fresh.getVerdict()).isEqualTo(ScanVerdict.OK);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void successfulStageFollowedByRollbackOfFinish(boolean replaced) throws Exception {
    sql.execute("alter table scan_jobs add constraint fail_finish check (verdict is null)");
    String id;
    try {
      id = upload();
      ScanJob first = afterWorker(id);
      assertThat(scanned).containsExactly("original");
      assertThat(first.getStatus()).isEqualTo(ScanJobStatus.RUNNING);
      assertThat(first.getFoundVirusesJson()).contains("Simulated.Detection");
      assertThat(first.getVerdict()).isNull();
    } finally {
      sql.execute("alter table scan_jobs drop constraint fail_finish");
    }
    Path stored = Path.of(jobs.findById(id).orElseThrow().getStoredPath());
    if (replaced) {
      Files.writeString(stored, "modified");
      service.reconcileInterrupted();
    } else {
      service.resumeQueued();
    }
    ScanJob second = afterWorker(id);
    assertThat(scanned).containsExactly("original");
    assertThat(second.getStatus()).isEqualTo(ScanJobStatus.FINISHED);
    assertThat(second.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
    if (replaced) assertThat(stored).hasContent("modified");
    else assertThat(stored).doesNotExist();
    ScanJob control = afterWorker(upload());
    assertThat(control.getVerdict()).isEqualTo(ScanVerdict.VIRUS_FOUND);
    assertThat(Path.of(control.getStoredPath())).doesNotExist();
  }
}
