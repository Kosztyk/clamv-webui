package info.trizub.clamav.webclient.identity;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class ExternalOidcUserServiceTest {
  private static final String ISSUER = "https://id.example/realm";

  @Test
  void discoveryRequiresAnExplicitExactIssuer() {
    assertThat(ExternalOidcUserService.matchesIssuer(ISSUER, null)).isFalse();
    assertThat(ExternalOidcUserService.matchesIssuer(null, null)).isFalse();
    assertThat(ExternalOidcUserService.matchesIssuer(" ", " ")).isFalse();
    assertThat(ExternalOidcUserService.matchesIssuer(ISSUER, ISSUER + "/")).isFalse();
    assertThat(ExternalOidcUserService.matchesIssuer(ISSUER, ISSUER)).isTrue();
  }

  @Test
  void signInRequiresUserIssuerSubjectAndMappedGroup() throws Exception {
    var properties = new IdentityProperties();
    var oidc = properties.getOidc();
    oidc.setIssuer(ISSUER);
    oidc.getGroups().setViewer("readers");
    var mapper = new ExternalIdentityMapper(properties);
    var request = mock(OidcUserRequest.class);
    var user = mock(OidcUser.class);
    var service = new ExternalOidcUserService(mapper, properties, ignored -> user);
    assertDenied(service, request);
    oidc.setEnabled(true);
    assertDenied(new ExternalOidcUserService(mapper, properties, ignored -> null), request);
    assertDenied(service, request);
    when(user.getIssuer()).thenReturn(URI.create(ISSUER + "/other").toURL());
    assertDenied(service, request);
    when(user.getIssuer()).thenReturn(URI.create(ISSUER).toURL());
    assertDenied(service, request);
    when(user.getSubject()).thenReturn(" ");
    assertDenied(service, request);
    when(user.getSubject()).thenReturn("stable-id");
    assertDenied(service, request);
    when(user.getClaims()).thenReturn(Map.of("groups", List.of("readers")));
    var principal = service.loadUser(request);
    assertThat(principal.getName()).startsWith("oidc:");
    assertThat(principal.getAuthorities()).extracting("authority").containsExactly("ROLE_VIEWER");
    oidc.setIssuer(ISSUER + "/other");
    assertDenied(service, request);
  }

  private static void assertDenied(ExternalOidcUserService service, OidcUserRequest request) {
    var ex = assertThrows(OAuth2AuthenticationException.class, () -> service.loadUser(request));
    assertThat(ex.getError().getErrorCode()).isEqualTo("access_denied");
  }

  @Test
  void nestedKeycloakRolesAndAuthentikGroupsAreReadWithoutImplicitAdmin() {
    Map<String, Object> claims =
        Map.of(
            "realm_access",
            Map.of("roles", List.of("readers", "writers")),
            "groups",
            List.of("ClamAV Viewers"));
    assertThat(ExternalOidcUserService.extractGroups(claims, "realm_access.roles"))
        .containsExactly("readers", "writers");
    assertThat(ExternalOidcUserService.extractGroups(claims, "groups"))
        .containsExactly("ClamAV Viewers");
    assertThat(ExternalOidcUserService.extractGroups(claims, "admin")).isEmpty();
    assertThat(ExternalOidcUserService.extractGroups(claims, "realm_access.__proto__.roles"))
        .isEmpty();
  }
}
