package info.trizub.clamav.webclient.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import info.trizub.clamav.webclient.service.ApiCredentialService;
import info.trizub.clamav.webclient.service.SettingsService;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;

class ApiV1AccessTest {
  private final ApiV1Access access = new ApiV1Access(mock(SettingsService.class));

  @Test
  void browserRolesOnlyAllowTheirDocumentedScopes() {
    var admin = new TestingAuthenticationToken("admin", null, "ROLE_ADMIN");
    var operator = new TestingAuthenticationToken("operator", null, "ROLE_OPERATOR");
    var viewer = new TestingAuthenticationToken("viewer", null, "ROLE_VIEWER");
    for (String scope : ApiCredentialService.ALLOWED_SCOPES) {
      access.require(admin, scope);
      if ("audit:read".equals(scope)) {
        assertThatThrownBy(() -> access.require(operator, scope))
            .isInstanceOf(AccessDeniedException.class);
      } else {
        access.require(operator, scope);
      }
      if (Set.of("health:read", "endpoints:read").contains(scope)) {
        access.require(viewer, scope);
      } else {
        assertThatThrownBy(() -> access.require(viewer, scope))
            .isInstanceOf(AccessDeniedException.class);
      }
    }
    assertThatThrownBy(() -> access.require(viewer, "unknown:read"))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> access.require(admin, "scan:unknown"))
        .isInstanceOf(AccessDeniedException.class);
  }
}
