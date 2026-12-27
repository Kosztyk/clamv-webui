package info.trizub.clamav.webclient.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.util.List;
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
          "TIMEDOUT",
          "PARTIAL");
  private static final Set<String> POSITIVE =
      Set.of("INFECTED", "DETECTED", "VIRUS", "VIRUS_FOUND", "MALWARE", "MALWARE_FOUND", "FOUND");
  private static final Set<String> NEGATIVE =
      Set.of("CLEAN", "OK", "NOT_INFECTED", "NO_VIRUS_FOUND", "NOT_DETECTED");
  private static final Set<String> COMPLETE =
      Set.of("DONE", "COMPLETED", "COMPLETE", "FINISHED", "SUCCESS", "SUCCEEDED");

  private static final String RESULT = "result";
  private static final String VERDICT = "verdict";
  private static final String STATUS = "status";
  private static final String STATE = "state";
  private static final List<String> FILE_KEYS =
      List.of("files", "file_results", "fileResults", "results", "scan_results");
  private static final List<String> WRAPPERS =
      List.of("jobs", "history", "items", "records", "results", "entries", "scans", "data");
  private static final int MAX_WRAPPERS = 6;

  /** The monitor, analytics and CSV use the same file collection, including legacy envelopes. */
  public static JsonNode files(JsonNode job) {
    for (String field : FILE_KEYS) {
      JsonNode value = job.path(field);
      for (int depth = 0; depth < MAX_WRAPPERS && value.isObject(); depth++) {
        JsonNode nested = MissingNode.getInstance();
        for (String key : WRAPPERS) {
          if (value.path(key).isContainerNode()) {
            nested = value.path(key);
            break;
          }
        }
        value = nested;
      }
      if (value.isArray() && !value.isEmpty()) return value;
    }
    return MissingNode.getInstance();
  }

  public static RestJobOutcome from(JsonNode job) {
    RestJobOutcome parent = classify(job);
    boolean detected = parent.detected();
    boolean fileFailed = false;
    boolean filePending = false;
    for (JsonNode file : files(job)) {
      RestJobOutcome child = classify(file);
      detected |= child.detected();
      fileFailed |= child.kind() == Kind.FAILED;
      filePending |= child.kind() == Kind.PENDING;
    }
    if (parent.kind() == Kind.FAILED || parent.kind() == Kind.PENDING)
      return new RestJobOutcome(parent.kind(), detected, parent.finished());
    if (fileFailed) return new RestJobOutcome(Kind.FAILED, detected, true);
    if (filePending)
      return new RestJobOutcome(
          parent.finished() ? Kind.UNKNOWN : Kind.PENDING, detected, parent.finished());
    if (detected) return new RestJobOutcome(Kind.INFECTED, true, true);
    return parent;
  }

  private static RestJobOutcome classify(JsonNode item) {
    JsonNode result = item.path(RESULT);
    String status = code(item, STATUS, STATE);
    String verdict = code(item, VERDICT, RESULT);
    String innerStatus = code(result, STATUS, STATE);
    String innerVerdict = code(result, VERDICT, RESULT);
    boolean detected =
        positive(item, status, verdict) || positive(result, innerStatus, innerVerdict);
    if (FAILURES.contains(status)
        || FAILURES.contains(verdict)
        || FAILURES.contains(innerStatus)
        || FAILURES.contains(innerVerdict)) return new RestJobOutcome(Kind.FAILED, detected, true);
    if (ACTIVE.contains(status)
        || ACTIVE.contains(verdict)
        || ACTIVE.contains(innerStatus)
        || ACTIVE.contains(innerVerdict)) return new RestJobOutcome(Kind.PENDING, detected, false);
    if (detected) return new RestJobOutcome(Kind.INFECTED, true, true);
    String label = verdict.isEmpty() ? innerVerdict : verdict;
    if (NEGATIVE.contains(label) || (label.isEmpty() && NEGATIVE.contains(status)))
      return new RestJobOutcome(Kind.CLEAN, false, true);
    // Completion alone does not establish a clean verdict.
    return new RestJobOutcome(
        Kind.UNKNOWN, false, COMPLETE.contains(status) || COMPLETE.contains(innerStatus));
  }

  private static boolean positive(JsonNode item, String status, String verdict) {
    return POSITIVE.contains(status)
        || POSITIVE.contains(verdict)
        || item.path("infected").asBoolean()
        || item.path("isInfected").asBoolean()
        || item.path("infected_count").asLong() > 0
        || item.path("infectedCount").asLong() > 0
        || (item.path("viruses").isArray() && !item.path("viruses").isEmpty());
  }

  private static String code(JsonNode node, String key, String alias) {
    String raw = node.path(key).asText("");
    if (raw.isBlank()) raw = node.path(alias).asText("");
    return raw.strip().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
  }
}
