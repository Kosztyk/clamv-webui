package info.trizub.clamav.webclient.service;

import info.trizub.clamav.webclient.util.PrivateFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridges the gap between a positive daemon response and a committed database record. Only an empty
 * file named after the opaque job ID is stored. It can never authorize a file move. The database
 * report, once committed, is authoritative for quarantine recovery.
 */
final class PositiveScanGuard {
  private static final Logger log = LoggerFactory.getLogger(PositiveScanGuard.class);
  private final Path directory;
  private final Path parent;
  private final Set<String> memoryOnly = ConcurrentHashMap.newKeySet();

  PositiveScanGuard(Path directory) {
    this.directory = directory;
    parent = Objects.requireNonNull(directory.getParent());
  }

  private Path marker(String id) {
    if (!id.matches("[A-Za-z0-9_-]{1,64}"))
      throw new IllegalArgumentException("Invalid scan job identifier");
    return directory.resolve(id + ".positive");
  }

  boolean pending(String id) throws IOException {
    if (memoryOnly.contains(id)) return true;
    Path file = marker(id);
    if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(parent))
      throw new IOException("Unexpected link in detection recovery storage");
    if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) return false;
    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
      throw new IOException("Cannot verify detection recovery marker");
    return true;
  }

  void protect(String id) {
    try {
      if (Files.isSymbolicLink(parent))
        throw new IOException("Unexpected link in detection recovery storage");
      PrivateFiles.directory(directory);
      PrivateFiles.create(marker(id));
    } catch (IOException | RuntimeException ex) {
      // A read-only filesystem must never prevent the database from recording a detection.
      memoryOnly.add(id);
      log.error("Cannot persist detection marker. Database commit required");
    }
  }

  void committed(String id) {
    if (memoryOnly.remove(id)) return;
    try {
      if (!Files.isSymbolicLink(directory) && !Files.isSymbolicLink(parent))
        Files.deleteIfExists(marker(id));
    } catch (IOException | RuntimeException ex) {
      log.warn("Cannot remove completed detection marker");
    }
  }
}
