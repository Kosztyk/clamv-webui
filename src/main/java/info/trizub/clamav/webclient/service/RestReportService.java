package info.trizub.clamav.webclient.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class RestReportService {
  private static final int ISO_DATE_LENGTH = "yyyy-MM-dd".length();
  private final RestApiClient client;

  public RestReportService(RestApiClient client) {
    this.client = client;
  }

  public Map<String, Object> report(Map<String, String> filters) {
    Map<String, String> query = new LinkedHashMap<>(filters);
    query.remove("offset");
    query.remove("limit");
    Instant now = Instant.now();
    String captured = now.toString();
    if (!query.containsKey("to") || Instant.parse(query.get("to")).isAfter(now))
      query.put("to", captured);
    Map<String, JsonNode> jobs = new LinkedHashMap<>();
    int offset = 0, total = 0, max = client.config().reportMaxJobs;
    long deadline = System.nanoTime() + Duration.ofSeconds(45).toNanos();
    while (offset < max) {
      query.put("offset", String.valueOf(offset));
      query.put("limit", String.valueOf(Math.min(100, max - offset)));
      JsonNode page = client.get("history", Map.copyOf(query));
      if (!page.path("jobs").isArray())
        throw new RestApiClient.ApiException(502, "Invalid API history response");
      total = page.path("total").asInt();
      for (JsonNode j : page.path("jobs")) jobs.put(j.path("id").asText(), j);
      int count = page.path("jobs").size();
      offset += count;
      if (count == 0 || offset >= total || System.nanoTime() > deadline) break;
    }
    List<JsonNode> selected = new ArrayList<>(jobs.values());
    Map<String, Object> report = summarize(selected);
    report.put("captured_at", captured);
    report.put("matching_retained_jobs", total);
    report.put("included_jobs", jobs.size());
    report.put("truncated", jobs.size() < total);
    report.put("max_jobs", max);
    query.remove("offset");
    query.remove("limit");
    report.put("filters", query);
    report.put(
        "scope",
        "Retained terminal REST API jobs, filtered by creation time. UTC daily buckets. Live"
            + " history can change during collection; this is not an archival snapshot.");
    report.put("jobs", selected);
    return report;
  }

  /** Group offset-aware timestamps on the UTC day used by report filters. */
  public static String utcDay(String timestamp) {
    try {
      if (timestamp.length() == ISO_DATE_LENGTH) return LocalDate.parse(timestamp).toString();
      return Instant.parse(timestamp).atOffset(ZoneOffset.UTC).toLocalDate().toString();
    } catch (DateTimeException invalid) {
      return "unknown";
    }
  }

  public static Map<String, Object> summarize(List<JsonNode> jobs) {
    Map<String, Object> out = new LinkedHashMap<>();
    Map<String, long[]> days = new TreeMap<>();
    Map<String, Long> threats = new TreeMap<>();
    long clean = 0,
        infected = 0,
        failed = 0,
        pending = 0,
        unknown = 0,
        bytes = 0,
        files = 0,
        infectedFiles = 0,
        failedFiles = 0,
        duration = 0,
        timed = 0;
    for (JsonNode j : jobs) {
      String day = utcDay(text(j, "created_at", "createdAt", "submittedAt"));
      long[] counts = days.computeIfAbsent(day, k -> new long[6]);
      counts[0]++;
      switch (RestJobOutcome.from(j).kind()) {
        case CLEAN -> {
          clean++;
          counts[1]++;
        }
        case INFECTED -> {
          infected++;
          counts[2]++;
        }
        case FAILED -> {
          failed++;
          counts[3]++;
        }
        case PENDING -> {
          pending++;
          counts[4]++;
        }
        case UNKNOWN -> {
          unknown++;
          counts[5]++;
        }
      }
      for (JsonNode f : RestJobOutcome.files(j)) {
        RestJobOutcome file = RestJobOutcome.from(f);
        if (file.detected() || file.kind() == RestJobOutcome.Kind.CLEAN) {
          files++;
          bytes += f.path("size").asLong();
        }
        if (file.detected()) infectedFiles++;
        if (file.kind() == RestJobOutcome.Kind.FAILED) failedFiles++;
        Set<String> names = new HashSet<>();
        for (JsonNode v : f.path("result").path("viruses")) names.add(v.asText());
        for (String v : names) threats.merge(v, 1L, Long::sum);
      }
      try {
        long ms =
            Duration.between(
                    Instant.parse(j.path("started_at").asText()),
                    Instant.parse(j.path("finished_at").asText()))
                .toMillis();
        if (ms >= 0) {
          duration += ms;
          timed++;
        }
      } catch (DateTimeException | ArithmeticException ignored) {
        // Missing or out-of-range durations do not affect verdict counts.
      }
    }
    out.put("clean_jobs", clean);
    out.put("infected_jobs", infected);
    out.put("failed_jobs", failed);
    out.put("pending_jobs", pending);
    out.put("unknown_jobs", unknown);
    out.put("files_scanned", files);
    out.put("infected_files", infectedFiles);
    out.put("failed_files", failedFiles);
    out.put("bytes_scanned", bytes);
    out.put("average_duration_ms", timed == 0 ? null : duration / timed);
    out.put(
        "daily",
        days.entrySet().stream()
            .map(
                e ->
                    Map.of(
                        "date",
                        e.getKey(),
                        "total",
                        e.getValue()[0],
                        "clean",
                        e.getValue()[1],
                        "infected",
                        e.getValue()[2],
                        "failed",
                        e.getValue()[3],
                        "pending",
                        e.getValue()[4],
                        "unknown",
                        e.getValue()[5]))
            .toList());
    out.put(
        "threats",
        threats.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .map(e -> Map.of("signature", e.getKey(), "files", e.getValue()))
            .toList());
    return out;
  }

  public static String csv(Map<String, Object> report) {
    StringBuilder csv =
        new StringBuilder(
            "source,job_id,request_id,created_at,finished_at,status,verdict,filename,bytes,file_status,signatures,error,webhook_status\r\n");
    @SuppressWarnings("unchecked")
    List<JsonNode> jobs = (List<JsonNode>) report.get("jobs");
    for (JsonNode j : jobs) {
      RestJobOutcome summary = RestJobOutcome.from(j);
      String verdict =
          summary.detected() ? "infected" : summary.kind().name().toLowerCase(Locale.ROOT);
      for (JsonNode f : RestJobOutcome.files(j)) {
        List<String> signatures = new ArrayList<>();
        for (JsonNode v : f.path("result").path("viruses")) signatures.add(v.asText());
        List<String> row =
            List.of(
                "REST API",
                text(j, "id", "job_id", "jobId"),
                text(j, "request_id", "requestId"),
                text(j, "created_at", "createdAt", "submittedAt"),
                text(j, "finished_at", "finishedAt"),
                text(j, "status", "state"),
                verdict,
                text(f, "name", "filename", "file_name"),
                f.path("size").asText(""),
                f.path("status").asText(""),
                String.join("; ", signatures),
                f.path("error").asText(""),
                j.path("webhook").path("status").asText(""));
        csv.append(
                row.stream()
                    .map(RestReportService::cell)
                    .collect(java.util.stream.Collectors.joining(",")))
            .append("\r\n");
      }
    }
    return csv.toString();
  }

  public static String text(JsonNode node, String... fields) {
    for (String field : fields) if (node.hasNonNull(field)) return node.path(field).asText("");
    return "";
  }

  static String cell(String value) {
    return CsvCellEncoder.encode(value);
  }
}
