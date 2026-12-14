package info.trizub.clamav.webclient;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class DocumentationResourcesTest {
  @Test
  void preservesTheAdminDownloadAndPublicManifest() throws IOException {
    String handbook = Files.readString(Path.of("DOCUMENTATION.md"));
    verify(handbook, "docs/HOME_LAB_TESTING.md", "admin/home-lab-testing.md");
    verify(handbook, "src/main/resources/static/js/VENDORED.md", "static/js/VENDORED.md");
  }

  private static void verify(String handbook, String section, String path) throws IOException {
    String start = "<!-- BEGIN: " + section + " -->";
    String end = "<!-- END: " + section + " -->";
    assertThat(handbook).containsOnlyOnce(start).containsOnlyOnce(end);
    int from = handbook.indexOf('\n', handbook.indexOf(start)) + 1;
    String expected = handbook.substring(from, handbook.indexOf(end));
    String actual = new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    assertThat(actual)
        .as(path)
        .startsWith("# ")
        .isEqualTo(expected.replaceAll("(?m)^##(?=#+ )", ""));
  }
}
