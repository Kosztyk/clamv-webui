package info.trizub.clamav.webclient.web;

import static info.trizub.clamav.webclient.service.RestReportService.text;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import info.trizub.clamav.webclient.service.AuditService;
import info.trizub.clamav.webclient.service.CsvCellEncoder;
import info.trizub.clamav.webclient.service.RestApiBridge;
import info.trizub.clamav.webclient.service.RestJobHistoryCache;
import info.trizub.clamav.webclient.service.RestJobOutcome;
import info.trizub.clamav.webclient.service.RestReportService;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * The browser never receives external REST API credentials. Spring Security protects each endpoint.
 */
@Controller
public class RestMonitorController {
  private static final String PAGE_FIELD = "page";
  private static final String PAGE_SIZE_FIELD = "page_size";
  private static final String JOBS_FIELD = "jobs";
  private static final String INFECTED_FIELD = "infected";
  private static final String FROM_FIELD = "from";
  private static final String FORMAT_FIELD = "format";
  private static final String CSV_FORMAT = "csv";
  private static final String JSON_FORMAT = "json";
  private static final String LIMIT_FIELD = "limit";
  private static final String OFFSET_FIELD = "offset";
  private static final String FAILED_AUDIT = "FAILED";
  private static final String STATUS_FIELD = "status";
  private static final String MODE_FIELD = "mode";
  private static final String REQUEST_ID_FIELD = "request_id";
  private static final String HISTORY_OPERATION = "history";
  private static final String REPORT_AUDIT = "REST_REPORT_EXPORT";
  private static final String TRUNCATED = "truncated";
  private static final String TOTAL = "total";
  private static final String LIMITED = "limited";
  private static final String UPSTREAM_TOTAL = "upstream_total";
  private static final String UPSTREAM_RETURNED = "upstream_returned";
  private static final String INCLUDED_HEADER = "X-Report-Included-Jobs";
  private static final String TRUNCATED_HEADER = "X-Report-Truncated";
  private static final String JOB_FIELD = "job";

  private final RestApiBridge api;
  private final ObjectMapper mapper;
  private final AuditService audit;
  private final RestJobHistoryCache historyCache;

  public RestMonitorController(
      RestApiBridge api,
      ObjectMapper mapper,
      AuditService audit,
      RestJobHistoryCache historyCache) {
    this.api = api;
    this.mapper = mapper;
    this.audit = audit;
    this.historyCache = historyCache;
  }

  @ModelAttribute
  void model(Model model, Authentication auth) {
    if (auth != null) model.addAttribute("username", auth.getName());
  }

  @GetMapping("/api-scan")
  String apiScan(Model model) {
    model.addAttribute("restConfigured", api.configured());
    return "pages/api-scan";
  }

  @GetMapping("/api-reports")
  String apiReports(Model model) {
    model.addAttribute("restConfigured", api.configured());
    return "pages/api-reports";
  }

  @GetMapping(value = "/rest-monitor/summary", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> summary() {
    if (!api.configured()) {
      ObjectNode value = mapper.createObjectNode();
      value.put("configured", false);
      value.put(
          "message",
          "Configure the external REST scanner in Configuration Center or deployment"
              + " configuration");
      return secured(value, HttpStatus.OK.value());
    }
    RestApiBridge.ApiResponse response = api.read("summary", Map.of());
    if (response.status() >= HttpStatus.BAD_REQUEST.value()) return respond(response);
    ObjectNode value = mapper.createObjectNode();
    value.put("configured", true);
    value.set("stats", unpackStats(response.json()));
    return secured(value, response.status());
  }

  @ExceptionHandler(ResponseStatusException.class)
  @ResponseBody
  ResponseEntity<JsonNode> monitorError(ResponseStatusException error) {
    ObjectNode result = mapper.createObjectNode();
    boolean upstream = error.getStatusCode().is5xxServerError();
    result.put("error", upstream ? "UPSTREAM_ERROR" : "REQUEST_ERROR");
    result.put(
        "message",
        upstream
            ? "External REST API request failed"
            : error.getReason() == null ? "REST monitor request failed" : error.getReason());
    return secured(result, error.getStatusCode().value());
  }

  @GetMapping(value = "/rest-monitor/jobs", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> jobs(@RequestParam Map<String, String> query) {
    return jobListing(JOBS_FIELD, query);
  }

  @GetMapping(value = "/rest-monitor/history", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> history(@RequestParam Map<String, String> query) {
    return jobListing(HISTORY_OPERATION, query);
  }

  @GetMapping(value = "/rest-monitor/jobs/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> job(@PathVariable String id) {
    RestApiBridge.ApiResponse detail = unpackApiResponse(api.detail(id));
    if (detail.status() >= HttpStatus.BAD_REQUEST.value()) return respond(detail);
    JsonNode job = detail.json();
    if (job instanceof ObjectNode wrapper && job.path(JOB_FIELD).isObject()) {
      ObjectNode copy = mapper.createObjectNode().setAll(wrapper);
      copy.set(JOB_FIELD, withOutcome(wrapper.path(JOB_FIELD)));
      return secured(copy, detail.status());
    }
    return secured(withOutcome(job), detail.status());
  }

  @GetMapping(value = "/rest-monitor/scan-history", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> scanHistory(@RequestParam Map<String, String> query) {
    return respond(api.read("scan-history", params(query)));
  }

  @GetMapping(
      value = "/rest-monitor/jobs/{id}/progress",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> progress(@PathVariable String id) {
    return respond(unpackApiResponse(api.progress(id)));
  }

  @GetMapping(
      value = "/rest-monitor/jobs/{id}/webhook",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> webhookStatus(@PathVariable String id) {
    return respond(unpackApiResponse(api.webhookStatus(id)));
  }

  @PostMapping(
      value = "/rest-monitor/jobs/{id}/webhook/retry",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> retryWebhook(
      @PathVariable String id, Authentication authentication, HttpServletRequest request) {
    RestApiBridge.ApiResponse response = api.retryWebhook(id);
    if (response.status() < HttpStatus.BAD_REQUEST.value()) historyCache.invalidate();
    audit.record(
        authentication,
        request,
        "REST_WEBHOOK_RETRY",
        "externalJobId=" + id,
        response.status() < HttpStatus.BAD_REQUEST.value() ? "SUCCESS" : FAILED_AUDIT,
        null);
    return respond(response);
  }

  @GetMapping(value = "/rest-monitor/webhooks", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> webhooks() {
    return respond(unpackApiResponse(api.read("webhooks", Map.of())));
  }

  @PostMapping(
      value = "/rest-monitor/upload",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> upload(
      @RequestParam("files") List<MultipartFile> files,
      @RequestParam(value = "webhookId", required = false) String webhookId,
      Authentication authentication,
      HttpServletRequest request) {
    try {
      RestApiBridge.ApiResponse response = api.upload(files, webhookId);
      if (response.status() < HttpStatus.BAD_REQUEST.value()) historyCache.invalidate();
      audit.record(
          authentication,
          request,
          "SCAN_REST_UPLOAD",
          "files=" + files.size(),
          response.status() < HttpStatus.BAD_REQUEST.value() ? "SUCCESS" : FAILED_AUDIT,
          null);
      return respond(unpackApiResponse(response));
    } catch (RuntimeException e) {
      audit.record(
          authentication,
          request,
          "SCAN_REST_UPLOAD",
          "external API request failed",
          FAILED_AUDIT,
          null);
      throw e;
    }
  }

  @GetMapping(value = "/rest-monitor/analytics", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  ResponseEntity<JsonNode> analytics(@RequestParam Map<String, String> query) {
    Snapshot snapshot = fetchedJobs(HISTORY_OPERATION, params(query));
    ArrayNode entries = snapshot.jobs();
    ObjectNode report = mapper.createObjectNode();
    report.put("inspectedJobs", entries.size());
    Map<RestJobOutcome.Kind, Integer> counts = new EnumMap<>(RestJobOutcome.Kind.class);
    Map<String, Integer> byDay = new TreeMap<>();
    for (JsonNode job : entries) {
      counts.merge(RestJobOutcome.from(job).kind(), 1, Integer::sum);
      String timestamp = text(job, "created_at", "createdAt", "submittedAt");
      byDay.merge(RestReportService.utcDay(timestamp), 1, Integer::sum);
    }
    for (RestJobOutcome.Kind kind : RestJobOutcome.Kind.values()) {
      report.put(kind.name().toLowerCase(Locale.ROOT) + "Jobs", counts.getOrDefault(kind, 0));
    }
    report.put(
        "scope",
        "Aggregated from the returned external history page (upstream pagination may apply)");
    ObjectNode daily = report.putObject("dailyJobs");
    byDay.forEach(daily::put);
    snapshot.coverage(report);
    return secured(report, 200);
  }

  private Map<String, Object> detailedReport(Map<String, String> filters) {
    filters
        .keySet()
        .removeAll(Set.of(PAGE_FIELD, PAGE_SIZE_FIELD, LIMIT_FIELD, OFFSET_FIELD, "view"));
    JobPage page = cachedPage(HISTORY_OPERATION);
    int max = api.reportMaxJobs();
    int matching = 0;
    boolean terminalOnly = !page.historyFallback();
    List<JsonNode> selected = new ArrayList<>();
    for (JsonNode item : page.records()) {
      if (!RestJobOutcome.from(item).finished()) {
        terminalOnly = false;
        continue;
      }
      if (!matches(item, filters)) continue;
      matching++;
      if (selected.size() < max) selected.add(withOutcome(item));
    }
    // The upstream total applies to the unfiltered page. Never claim a filtered
    // total for records that were not present in the cached snapshot.
    long total = page.upstreamTotal();
    boolean partial = page.partial();
    Long retained = null;
    if (total == page.records().size() && !partial) retained = (long) matching;
    else if (total > page.records().size() && terminalOnly && filters.isEmpty()) retained = total;
    Map<String, Object> report = RestReportService.summarize(selected);
    report.put("captured_at", Instant.now().toString());
    report.put("filters", filters);
    report.put(
        "scope",
        "Terminal jobs in the cached REST history snapshot. UTC day buckets. Upstream pagination"
            + " may apply.");
    report.put("max_jobs", max);
    report.put("included_jobs", selected.size());
    report.put("matching_retained_jobs", retained);
    report.put(TRUNCATED, partial || matching > selected.size());
    if (total >= 0) report.put(UPSTREAM_TOTAL, total);
    report.put(UPSTREAM_RETURNED, page.records().size());
    report.put(JOBS_FIELD, selected);
    return report;
  }

  @GetMapping("/rest-monitor/export")
  @ResponseBody
  ResponseEntity<byte[]> export(
      @RequestParam Map<String, String> query,
      @RequestParam(value = FORMAT_FIELD, defaultValue = CSV_FORMAT) String format,
      Authentication auth,
      HttpServletRequest request) {
    boolean json = JSON_FORMAT.equalsIgnoreCase(format);
    if (!json && !CSV_FORMAT.equalsIgnoreCase(format))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected csv or json");
    Map<String, String> options = new LinkedHashMap<>(query);
    String detail = options.remove("detail");
    boolean files = "files".equals(detail);
    if (detail != null && !files && !JOBS_FIELD.equals(detail))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected files or jobs");
    String filename =
        (files ? "clamav-api-report." : "clamav-api-jobs.") + (json ? JSON_FORMAT : CSV_FORMAT);
    var response =
        ResponseEntity.ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CONTENT_TYPE, json ? "application/json" : "text/csv;charset=UTF-8");
    String outcome = FAILED_AUDIT;
    try {
      Map<String, String> filters = params(options);
      String body;
      if (files) {
        Map<String, Object> report = detailedReport(filters);
        response
            .header(INCLUDED_HEADER, report.get("included_jobs").toString())
            .header(
                "X-Report-Matching-Retained-Jobs",
                Objects.toString(report.get("matching_retained_jobs"), "unknown"))
            .header(TRUNCATED_HEADER, report.get(TRUNCATED).toString());
        body = json ? mapper.valueToTree(report).toString() : RestReportService.csv(report);
      } else {
        Snapshot snapshot = fetchedJobs(HISTORY_OPERATION, filters);
        ArrayNode jobs = snapshot.jobs();
        response
            .header(INCLUDED_HEADER, Integer.toString(jobs.size()))
            .header(TRUNCATED_HEADER, Boolean.toString(snapshot.limited()));
        body = json ? jobs.toString() : jobsCsv(jobs);
      }
      ResponseEntity<byte[]> result = response.body(body.getBytes(StandardCharsets.UTF_8));
      outcome = "SUCCESS";
      return result;
    } finally {
      audit.record(
          auth,
          request,
          REPORT_AUDIT,
          "format="
              + (json ? JSON_FORMAT : CSV_FORMAT)
              + ", detail="
              + (files ? "files" : JOBS_FIELD),
          outcome,
          null);
    }
  }

  private static String jobsCsv(ArrayNode jobs) {
    StringBuilder csv = new StringBuilder("id,status,mode,infected,created_at,request_id\r\n");
    for (JsonNode job : jobs) {
      RestJobOutcome outcome = RestJobOutcome.from(job);
      String infected =
          outcome.detected() ? "true" : outcome.kind() == RestJobOutcome.Kind.CLEAN ? "false" : "";
      csv.append(csv(text(job, "id", "job_id", "jobId")))
          .append(',')
          .append(csv(text(job, STATUS_FIELD)))
          .append(',')
          .append(csv(text(job, MODE_FIELD)))
          .append(',')
          .append(infected)
          .append(',')
          .append(csv(text(job, "created_at", "createdAt", "submittedAt")))
          .append(',')
          .append(csv(text(job, REQUEST_ID_FIELD, "requestId")))
          .append("\r\n");
    }
    return csv.toString();
  }

  /**
   * Many REST API versions return {success:true,data:{...}} rather than flat results. Unwrap the
   * envelope at the server so all browser pages and tests see one stable shape.
   */
  static JsonNode payload(JsonNode raw) {
    JsonNode current = raw;
    for (int i = 0; i < 5 && current != null && current.isObject(); i++) {
      JsonNode inner = current.get("data");
      if (inner == null || inner.isNull()) break;
      current = inner;
    }
    return current == null ? raw : current;
  }

  static JsonNode unpackStats(JsonNode raw) {
    JsonNode data = payload(raw);
    if (data != null && data.isObject()) {
      for (String key : List.of("stats", "statistics", "summary")) {
        JsonNode value = data.get(key);
        if (value != null && value.isObject()) return value;
      }
    }
    return data;
  }

  private static RestApiBridge.ApiResponse unpackApiResponse(RestApiBridge.ApiResponse response) {
    return new RestApiBridge.ApiResponse(response.status(), payload(response.json()));
  }

  /** Never write browser metadata into the shared cached response or trust an upstream override. */
  private JsonNode withOutcome(JsonNode item) {
    if (!(item instanceof ObjectNode job)) return item;
    ObjectNode copy = mapper.createObjectNode().setAll(job);
    copy.set("monitorOutcome", mapper.valueToTree(RestJobOutcome.from(job)));
    return copy;
  }

  private record JobPage(
      ArrayNode records, boolean historyFallback, long upstreamTotal, boolean partial) {
    static JobPage of(JsonNode raw, ArrayNode records, boolean fallback) {
      JsonNode data = payload(raw);
      long total = -1;
      boolean partial = false;
      for (JsonNode node :
          List.of(
              raw,
              data,
              raw.path("pagination"),
              data.path("pagination"),
              raw.path("meta"),
              data.path("meta"),
              data.path(JOBS_FIELD),
              data.path(HISTORY_OPERATION))) {
        total = Math.max(total, node.path(TOTAL).asLong(-1));
        partial |=
            node.path(TRUNCATED).asBoolean()
                || node.path(LIMITED).asBoolean()
                || node.path("has_more").asBoolean()
                || node.path("hasMore").asBoolean()
                || node.path(OFFSET_FIELD).asLong() > 0
                || node.path(PAGE_FIELD).asLong() > 1
                || node.path("total_pages").asLong() > 1
                || node.path("totalPages").asLong() > 1;
      }
      return new JobPage(records, fallback, total, partial || total > records.size());
    }
  }

  /** Local result counts alone determine which pages can actually be displayed. */
  private record Snapshot(
      ArrayNode jobs, boolean limited, long upstreamTotal, int upstreamReturned) {
    void coverage(ObjectNode result) {
      result.put(LIMITED, limited);
      result.put(TRUNCATED, limited);
      if (upstreamTotal >= 0) result.put(UPSTREAM_TOTAL, upstreamTotal);
      result.put(UPSTREAM_RETURNED, upstreamReturned);
    }
  }

  private JobPage cachedPage(String kind) {
    // Cache one bounded upstream snapshot across viewers and page requests.
    // Filter locally for compatibility with upstream APIs lacking pagination.
    // Never interpret an unknown response as an empty list.
    RestApiBridge.ApiResponse response = historyCache.read(kind);
    boolean historyFallback =
        HISTORY_OPERATION.equals(kind) && response.status() == HttpStatus.NOT_FOUND.value();
    if (historyFallback) response = historyCache.read(JOBS_FIELD);
    if (response.status() >= HttpStatus.BAD_REQUEST.value()) {
      throw new ResponseStatusException(
          HttpStatus.valueOf(response.status()),
          "External API returned " + response.status() + " for " + kind);
    }
    ArrayNode records = findJobs(response.json(), 0);
    if (records == null)
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY,
          "External API returned an unrecognized jobs/history response; check the API endpoint"
              + " configuration");
    return JobPage.of(response.json(), records, historyFallback);
  }

  private Snapshot fetchedJobs(String kind, Map<String, String> query) {
    JobPage page = cachedPage(kind);
    ArrayNode filtered = mapper.createArrayNode();
    boolean limited = page.partial();
    for (JsonNode item : page.records()) {
      if (page.historyFallback() && !RestJobOutcome.from(item).finished()) continue;
      if (!matches(item, query)) continue;
      if (filtered.size() >= api.reportMaxJobs()) {
        limited = true;
        break;
      }
      filtered.add(item);
    }
    return new Snapshot(filtered, limited, page.upstreamTotal(), page.records().size());
  }

  static ArrayNode findJobs(JsonNode raw, int depth) {
    if (raw == null || raw.isNull() || depth > 6) return null;
    if (raw.isArray()) return (ArrayNode) raw;
    if (!raw.isObject()) return null;
    for (String key :
        List.of(
            JOBS_FIELD,
            HISTORY_OPERATION,
            "items",
            "results",
            "records",
            "entries",
            "scans",
            "data")) {
      JsonNode nested = raw.get(key);
      if (nested != null) {
        ArrayNode array = findJobs(nested, depth + 1);
        if (array != null) return array;
      }
    }
    return null;
  }

  private static boolean matches(JsonNode item, Map<String, String> query) {
    if (!query.getOrDefault(STATUS_FIELD, "").isBlank()
        && !query.get(STATUS_FIELD).equalsIgnoreCase(text(item, STATUS_FIELD, "state")))
      return false;
    if (!query.getOrDefault(MODE_FIELD, "").isBlank()
        && !query.get(MODE_FIELD).equalsIgnoreCase(text(item, MODE_FIELD))) return false;
    if (query.containsKey(INFECTED_FIELD)) {
      RestJobOutcome outcome = RestJobOutcome.from(item);
      if (Boolean.parseBoolean(query.get(INFECTED_FIELD))
          ? !outcome.detected()
          : outcome.kind() != RestJobOutcome.Kind.CLEAN) return false;
    }
    if (!query.getOrDefault(REQUEST_ID_FIELD, "").isBlank()
        && !query.get(REQUEST_ID_FIELD).equals(text(item, REQUEST_ID_FIELD, "requestId")))
      return false;
    String timestamp = text(item, "created_at", "createdAt", "submittedAt", "created", "timestamp");
    if (!query.getOrDefault(FROM_FIELD, "").isBlank() || !query.getOrDefault("to", "").isBlank()) {
      try {
        Instant created = Instant.parse(timestamp);
        if (query.containsKey(FROM_FIELD)
            && created.isBefore(OffsetDateTime.parse(query.get(FROM_FIELD)).toInstant()))
          return false;
        if (query.containsKey("to")
            && created.isAfter(OffsetDateTime.parse(query.get("to")).toInstant())) return false;
      } catch (DateTimeParseException e) {
        return false;
      }
    }
    return true;
  }

  private ResponseEntity<JsonNode> jobListing(String kind, Map<String, String> query) {
    Map<String, String> filters = params(query);
    Snapshot snapshot = fetchedJobs(kind, filters);
    ArrayNode all = snapshot.jobs();
    int page = Integer.parseInt(filters.getOrDefault(PAGE_FIELD, "1"));
    int size = Integer.parseInt(filters.getOrDefault(PAGE_SIZE_FIELD, "25"));
    long start = ((long) page - 1) * size;
    ArrayNode jobs = mapper.createArrayNode();
    for (long i = start; i < all.size() && i < start + size; i++)
      jobs.add(withOutcome(all.get((int) i)));
    ObjectNode result = mapper.createObjectNode();
    result.set(JOBS_FIELD, jobs);
    result.put(TOTAL, all.size());
    result.put(PAGE_FIELD, page);
    result.put(PAGE_SIZE_FIELD, size);
    snapshot.coverage(result);
    return secured(result, 200);
  }

  /**
   * Only documented filters reach the upstream REST server. Invalid input is rejected, not silently
   * discarded. The export format is handled locally and never forwarded.
   */
  static Map<String, String> params(Map<String, String> source) {
    Set<String> allowed =
        Set.of(
            PAGE_FIELD,
            PAGE_SIZE_FIELD,
            LIMIT_FIELD,
            OFFSET_FIELD,
            "view",
            STATUS_FIELD,
            MODE_FIELD,
            INFECTED_FIELD,
            FROM_FIELD,
            "to",
            REQUEST_ID_FIELD);
    Map<String, String> result = new LinkedHashMap<>();
    for (var entry : source.entrySet()) {
      String key = entry.getKey();
      String value = entry.getValue();
      if (FORMAT_FIELD.equals(key)) continue; // export's local-only parameter
      if (!allowed.contains(key) || value == null || value.length() > 256)
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Unsupported or oversized API filter");
      if (value.isBlank()) continue;
      switch (key) {
        case PAGE_FIELD, PAGE_SIZE_FIELD, LIMIT_FIELD, OFFSET_FIELD -> {
          if (!value.matches("[0-9]{1,8}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination value");
          long number = Long.parseLong(value);
          if (number > 100000
              || ((PAGE_FIELD.equals(key) || PAGE_SIZE_FIELD.equals(key) || LIMIT_FIELD.equals(key))
                  && number < 1))
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Pagination value out of range");
        }
        case INFECTED_FIELD -> {
          if (!"true".equals(value) && !"false".equals(value))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid infected filter");
        }
        case MODE_FIELD -> {
          if (!"sync".equals(value) && !"async".equals(value))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid scan mode");
        }
        case "view" -> {
          if (!JOBS_FIELD.equals(value) && !HISTORY_OPERATION.equals(value))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid view");
        }
        case STATUS_FIELD, REQUEST_ID_FIELD -> {
          if (!value.matches("[A-Za-z0-9._:-]{1,128}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid API filter value");
        }
        case FROM_FIELD, "to" -> {
          try {
            OffsetDateTime.parse(value);
          } catch (DateTimeParseException e) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Dates must be ISO-8601 with UTC offset");
          }
        }
        default -> {
          /* All keys are covered above. */
        }
      }
      result.put(key, value);
    }
    if (result.containsKey(FROM_FIELD)
        && result.containsKey("to")
        && OffsetDateTime.parse(result.get(FROM_FIELD))
            .toInstant()
            .isAfter(OffsetDateTime.parse(result.get("to")).toInstant()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "From date must be before To date");
    return result;
  }

  static String csv(String value) {
    return CsvCellEncoder.encode(value);
  }

  private ResponseEntity<JsonNode> respond(RestApiBridge.ApiResponse response) {
    if (response.status() >= HttpStatus.BAD_REQUEST.value()) {
      // Never relay even an accidentally unfiltered upstream error JSON to browsers.
      ObjectNode safe = mapper.createObjectNode();
      safe.put("error", response.status() == 404 ? "UPSTREAM_NOT_FOUND" : "UPSTREAM_ERROR");
      safe.put(
          "message",
          response.status() == 404
              ? "Upstream resource not found"
              : "External REST API request failed");
      return secured(safe, response.status());
    }
    return secured(response.json(), response.status());
  }

  private static ResponseEntity<JsonNode> secured(JsonNode json, int status) {
    return ResponseEntity.status(status)
        .header(HttpHeaders.CACHE_CONTROL, "no-store")
        .header("X-Content-Type-Options", "nosniff")
        .contentType(MediaType.APPLICATION_JSON)
        .body(json);
  }
}
