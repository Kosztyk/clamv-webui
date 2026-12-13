package info.trizub.clamav.webclient.identity;

import static org.assertj.core.api.Assertions.*;

import javax.naming.NamingException;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocketFactory;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.support.DefaultTlsDirContextAuthenticationStrategy;
import org.springframework.test.util.ReflectionTestUtils;

/** StartTLS must use JNDI's default strict certificate/hostname checks on JDK 21. */
class Issue44StartTlsHostnameVerificationTest {
  @Test
  void actualJndiStartTlsRejectsTrustedCertificateWithWrongSan() throws Exception {
    StartTlsJndiMismatchProbe.verify();
  }

  @Test
  void strategyDoesNotOverrideJndiDefaultHostnameVerifier() {
    DefaultTlsDirContextAuthenticationStrategy strategy =
        IdentityLdapConfiguration.startTlsStrategy();
    // Explicitly setting a verifier that returns true would bypass validation.
    assertThat(ReflectionTestUtils.getField(strategy, "hostnameVerifier")).isNull();
  }

  @Test
  void subjectAlternativeNameMismatchIsReportedWithoutLeakingDirectoryNames() {
    var failure = new NamingException("StartTLS failure");
    failure.setRootCause(
        new SSLHandshakeException(
            "No subject alternative DNS name matching LDAP-PRIVATE.example found"));
    String diagnostic = AuthenticationProviderProber.ldapFailureReason(failure);
    assertThat(diagnostic).contains("hostname/IP mismatch");
    assertThat(diagnostic).doesNotContain("LDAP-PRIVATE.example");
  }

  @Test
  void realStartTlsSanMismatchFailsClosed() throws Exception {
    String url = System.getenv("CLAMAV_TEST_STARTTLS_MISMATCH_URL");
    if (url != null && url.startsWith("ldap://")) {
      // Explicit lab fixture with a trusted certificate issued for a different host.
      checkMismatch(url, null);
    } else {
      StartTlsJndiMismatchProbe.withServer(Issue44StartTlsHostnameVerificationTest::checkMismatch);
    }
  }

  private static void checkMismatch(String url, SSLSocketFactory factory) throws Exception {
    var ldap = new IdentityProperties.Ldap();
    ldap.setUrl(url);
    ldap.setBaseDn("dc=test");
    ldap.setManagerDn("cn=service,dc=test");
    ldap.setUserSearchFilter("(uid={0})");
    ldap.setStartTls(true);
    var constructed = IdentityLdapConfiguration.createContext(ldap, "test-secret");
    if (factory != null) {
      // Trust only this test certificate, without changing the default hostname verifier.
      var strategy = IdentityLdapConfiguration.startTlsStrategy();
      strategy.setSslSocketFactory(factory);
      constructed.context().setAuthenticationStrategy(strategy);
    }
    assertThatThrownBy(
            () -> {
              var context = constructed.context().getReadOnlyContext();
              try {
                context.getAttributes("");
              } finally {
                context.close();
              }
            })
        .isInstanceOf(org.springframework.ldap.NamingException.class)
        .satisfies(
            error ->
                assertThat(AuthenticationProviderProber.ldapFailureReason(error))
                    .containsAnyOf("hostname/IP mismatch", "TLS handshake failed"));
  }
}
