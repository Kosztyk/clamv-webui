package info.trizub.clamav.webclient.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;
import java.util.Set;

/** A failed or pending REST job can still have detections among its individual files. */
public record RestJobOutcome(Kind kind, boolean detected, boolean finished) {
  public enum Kind {
    CLEAN,
    INFECTED,
    FAILED,
    PENDING,
    UNKNOWN
  }

  private static final Set<String> ACTIVE =
      Set.of(
          "QUEUED",
          "PENDING",
          "RUNNING",
          "PROCESSING",
          "IN_PROGRESS",
          "ACCEPTED",
          "SUBMITTED",
          "SCANNING");
  private static final Set<String> FAILURES =
      Set.of(
          "ERROR",
          "FAILED",
          "FAILURE",
          "CANCELED",
          "CANCELLED",
          "ABORTED",
          "TIMEOUT",
          "TIMED_OUT",
          "PARTIAL");
  private static final Set<String> POSITIVE =
      Set.of("INFECTED", "DETECTED", "VIRUS", "VIRUS_FOUND", "MALWARE", "MALWARE_FOUND", "FOUND");
  private static final Set<String> NEGATIVE =
      Set.of("CLEAN", "OK", "NOT_INFECTED", "NO_VIRUS_FOUND", "NOT_DETECTED");
  private static final Set<String> COMPLETE =
      Set.of("DONE", "COMPLETED", "COMPLETE", "FINISHED", "SUCCESS", "SUCCEEDED");

  public static RestJobOutcome from(JsonNode job) {
    String status = code(job, "status", "state");
    String verdict = code(job, "verdict", "result");
    boolean detected = positive(job, status, verdict);
    boolean failed = FAILURES.contains(status) || FAILURES.contains(verdict);
    boolean pending = ACTIVE.contains(status) || ACTIVE.contains(verdict);
    boolean fileFailed = false;
    for (JsonNode file : job.path("files")) {
      String fileStatus = code(file, "status", "state");
      String fileVerdict = code(file, "verdict", "result");
      detected |= positive(file, fileStatus, fileVerdict);
      fileFailed |= FAILURES.contains(fileStatus) || FAILURES.contains(fileVerdict);
    }
    if (failed) return new RestJobOutcome(Kind.FAILED, detected, true);
    if (pending) return new RestJobOutcome(Kind.PENDING, detected, false);
    if (fileFailed) return new RestJobOutcome(Kind.FAILED, detected, true);
    if (detected) return new RestJobOutcome(Kind.INFECTED, true, true);
    if (NEGATIVE.contains(verdict) || (verdict.isEmpty() && NEGATIVE.contains(status)))
      return new RestJobOutcome(Kind.CLEAN, false, true);
    // Completion alone does not establish a clean verdict.
    return new RestJobOutcome(Kind.UNKNOWN, false, COMPLETE.contains(status));
  }

  private static boolean positive(JsonNode item, String status, String verdict) {
    JsonNode result = item.path("result");
    return POSITIVE.contains(status)
        || POSITIVE.contains(verdict)
        || item.path("infected").asBoolean()
        || item.path("isInfected").asBoolean()
        || item.path("infected_count").asLong() > 0
        || item.path("infectedCount").asLong() > 0
        || result.path("isInfected").asBoolean()
        || (result.path("viruses").isArray() && !result.path("viruses").isEmpty());
  }

  private static String code(JsonNode node, String key, String alias) {
    String raw = node.path(key).asText("");
    if (raw.isBlank()) raw = node.path(alias).asText("");
    return raw.strip().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
  }
}
