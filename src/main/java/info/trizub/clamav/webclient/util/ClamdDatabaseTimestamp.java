package info.trizub.clamav.webclient.util;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Shared parser for the timezone-free signature timestamp in a ClamD VERSION response. */
public final class ClamdDatabaseTimestamp {
  private static final DateTimeFormatter FORMAT =
      DateTimeFormatter.ofPattern("EEE MMM d HH:mm:ss uuuu", Locale.ENGLISH)
          .withResolverStyle(ResolverStyle.STRICT);

  private ClamdDatabaseTimestamp() {}

  /** A missing or malformed timestamp must not be interpreted as a fresh signature database. */
  public static Instant parse(String raw, ZoneId zone) {
    if (raw == null || raw.isBlank()) return null;
    try {
      // Single-digit days can be space-padded in the daemon's ctime-style output.
      var local = LocalDateTime.parse(raw.trim().replaceAll("\\s+", " "), FORMAT);
      return local.atZone(zone).toInstant();
    } catch (DateTimeException ignored) {
      return null;
    }
  }
}
