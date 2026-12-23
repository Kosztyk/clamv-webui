package info.trizub.clamav.webclient.service;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mockStatic;

import info.trizub.clamav.webclient.util.AtomicPropertiesFile;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class SettingsServiceInitializationTest {
  private static final Path FILE = Path.of(SettingsService.SETTINGS_FILE);

  @Test
  void deniedOwnershipChangeStopsStartupWithoutSavingDefaults() {
    var denied = new FileSystemException(FILE.toString(), null, "Operation not permitted");
    try (var files = mockStatic(AtomicPropertiesFile.class)) {
      files.when(() -> AtomicPropertiesFile.loadOrCreate(FILE)).thenThrow(denied);

      assertThatIllegalStateException()
          .isThrownBy(new SettingsService()::init)
          .withMessageContaining(SettingsService.SETTINGS_FILE)
          .withMessageContaining("ownership")
          .withCause(denied);

      files.verify(() -> AtomicPropertiesFile.loadOrCreate(FILE));
      files.verifyNoMoreInteractions();
    }
  }

  @Test
  void readOnlyStorageAlsoStopsStartupWhenPersistingDefaults() {
    var existing = new Properties();
    existing.setProperty("app.quarantine.enabled", "true");
    var denied = new FileSystemException(FILE.toString(), null, "Read-only file system");
    try (var files = mockStatic(AtomicPropertiesFile.class)) {
      files.when(() -> AtomicPropertiesFile.loadOrCreate(FILE)).thenReturn(existing);
      files.when(() -> AtomicPropertiesFile.storeAtomic(FILE, existing)).thenThrow(denied);

      assertThatIllegalStateException()
          .isThrownBy(new SettingsService()::init)
          .withMessageContaining("persist")
          .withCause(denied);
    }
  }
}
