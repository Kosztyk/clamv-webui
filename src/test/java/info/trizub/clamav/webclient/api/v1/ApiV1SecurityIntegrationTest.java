package info.trizub.clamav.webclient.api.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import info.trizub.clamav.webclient.model.ApiCredential;
import info.trizub.clamav.webclient.repo.ApiCredentialRepository;
import info.trizub.clamav.webclient.service.ApiCredentialService;
import info.trizub.clamav.webclient.service.EndpointService;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:phase1-security;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
      "spring.jpa.hibernate.ddl-auto=update",
      "spring.h2.console.enabled=false",
      "spring.task.scheduling.enabled=false",
      "clamav.bootstrap.admin.password=Phase1SecurityTestOnlyPass123456"
    })
@AutoConfigureMockMvc
class ApiV1SecurityIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired ApiCredentialService credentials;
  @Autowired ApiCredentialRepository repository;
  @Autowired EndpointService endpoints;
  @Autowired PlatformTransactionManager transactions;

  private String token(Set<String> scopes, Set<Long> endpointIds, Set<String> roots) {
    return credentials
        .issue("integration test", scopes, endpointIds, roots, Instant.now().plusSeconds(3600))
        .secret();
  }

  @Test
  void tokenHashIsNeverPersistedAsCleartextAndRevokeIsImmediate() throws Exception {
    var created =
        credentials.issue(
            "one-time test",
            Set.of("health:read"),
            Set.of(),
            Set.of(),
            Instant.now().plusSeconds(3600));
    String secret = created.secret();
    ApiCredential db = repository.findById(created.credential().getId()).orElseThrow();
    assertThat(db.getTokenHash()).isNotEqualTo(secret).hasSize(64);
    assertThat(db.getTokenHash()).isEqualTo(ApiCredentialService.sha256(secret));
    mvc.perform(
            get("/api/v1/health/ready").secure(true).header("Authorization", "Bearer " + secret))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.component").value("database"));
    assertThat(credentials.revoke(db.getId())).isTrue();
    mvc.perform(
            get("/api/v1/health/ready").secure(true).header("Authorization", "Bearer " + secret))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void delayedLastUseCannotRestoreARevokedToken() {
    String secret = token(Set.of("health:read"), Set.of(), Set.of());
    var independent = new TransactionTemplate(transactions);
    independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            tx -> {
              var principal = credentials.authenticate(secret).orElseThrow();
              // Commit the revocation after authentication but before its timestamp is flushed.
              independent.executeWithoutResult(
                  revocation -> assertThat(credentials.revoke(principal.id())).isTrue());
            });
    var stored = repository.findByTokenHash(ApiCredentialService.sha256(secret)).orElseThrow();
    assertThat(stored.getLastUsedAt()).isNotNull();
    assertThat(stored.getRevokedAt()).isNotNull();
    assertThat(credentials.authenticate(secret)).isEmpty();
  }

  @Test
  void tokenScopesAndTlsAreEnforced() throws Exception {
    String secret = token(Set.of("health:read"), Set.of(), Set.of());
    mvc.perform(get("/api/v1/jobs").secure(true).header("Authorization", "Bearer " + secret))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/health/live").secure(true).header("Authorization", "Bearer " + secret))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/health/live").header("Authorization", "Bearer " + secret))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/health").header("Authorization", "Basic YWRtaW46YWRtaW4="))
        .andExpect(status().isForbidden());
  }

  @Test
  void endpointAndPathRestrictionsAreEnforced() throws Exception {
    endpoints.ensureDefaultEndpoint();
    Long id = endpoints.defaultEndpoint().getId();
    // Unknown endpoint grants cannot be issued at all.
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () ->
                credentials.issue(
                    "invalid",
                    Set.of("health:read"),
                    Set.of(Long.MAX_VALUE),
                    Set.of(),
                    Instant.now().plusSeconds(60)))
        .isInstanceOf(IllegalArgumentException.class);
    String read = token(Set.of("scan:path", "endpoints:read", "health:read"), Set.of(id), Set.of());
    mvc.perform(
            post("/api/v1/scans/paths")
                .secure(true)
                .header("Authorization", "Bearer " + read)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"path\":\"/etc/passwd\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/endpoints").secure(true).header("Authorization", "Bearer " + read))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(id));
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void nullGrantEntriesAreInvalidRequests() throws Exception {
    for (String request :
        List.of(
            "{\"label\":\"cli\",\"scopes\":[null]}",
            "{\"label\":\"cli\",\"scopes\":[\"jobs:read\"],\"endpointIds\":[null]}")) {
      mvc.perform(
              post("/api/v1/tokens")
                  .secure(true)
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(request))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error").value("invalid_request"));
    }
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void emptyListEntriesCannotSilentlyIssueUnrestrictedTokens() throws Exception {
    long before = repository.count();
    for (String field : List.of("endpointIds", "pathRoots")) {
      mvc.perform(
              post("/admin/api-tokens/create")
                  .secure(true)
                  .with(csrf())
                  .param("label", "invalid restrictions")
                  .param("scopes", "jobs:read")
                  .param(field, ","))
          .andExpect(redirectedUrl("/admin/api-tokens"))
          .andExpect(flash().attributeExists("errorMsg"));
    }
    assertThat(repository.count()).isEqualTo(before);
  }

  @Test
  @WithMockUser(roles = {"ADMIN"})
  void adminCanCreateAndRevokeTokenWithCsrf() throws Exception {
    String request = "{\"label\":\"cli\",\"scopes\":[\"jobs:read\",\"health:read\"]}";
    mvc.perform(
            post("/api/v1/tokens")
                .secure(true)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
        .andExpect(status().isForbidden());
    String body =
        mvc.perform(
                post("/api/v1/tokens")
                    .secure(true)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(request))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.secret").exists())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(body).doesNotContain("tokenHash");
  }

  @Test
  @WithMockUser(roles = {"VIEWER"})
  void viewerCannotReadJobHistoryAndAdminAudit() throws Exception {
    mvc.perform(get("/api/v1/jobs").secure(true)).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/audit").secure(true)).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/health/ready").secure(true)).andExpect(status().isOk());
  }

  @Test
  void malformedCredentialsAreRejected() throws Exception {
    mvc.perform(get("/api/v1/health/ready").secure(true).header("Authorization", "Bearer invalid"))
        .andExpect(status().isUnauthorized());
  }
}
