package info.trizub.clamav.webclient.service;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import info.trizub.clamav.webclient.config.RestApiConfig;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class RestResponseDeadlineTest {
  @Test
  void stalledBodyTimesOutAndReleasesWaitingViewersWithoutAnotherRead() throws Exception {
    var requests = new AtomicInteger();
    var firstByte = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/jobs",
        exchange -> {
          requests.incrementAndGet();
          try (exchange) {
            exchange.sendResponseHeaders(200, 0);
            var out = exchange.getResponseBody();
            out.write('{');
            out.flush();
            firstByte.countDown();
            release.await(12, TimeUnit.SECONDS);
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
          }
        });
    server.start();
    try (var tasks = Executors.newVirtualThreadPerTaskExecutor()) {
      var bridge =
          new RestApiBridge(
              new ObjectMapper(),
              "http://127.0.0.1:" + server.getAddress().getPort(),
              "",
              "x-api-key",
              "FILES",
              2,
              5,
              100,
              "/stats",
              "/jobs",
              "/history",
              "/webhooks",
              "/scan",
              "/scan-history",
              "webhookId");
      var cache = new RestJobHistoryCache(bridge, 5000);
      var first = tasks.submit(() -> cache.read("jobs"));
      assertThat(firstByte.await(5, TimeUnit.SECONDS)).isTrue();
      var second = tasks.submit(() -> cache.read("jobs"));
      for (var reply : java.util.List.of(first, second)) {
        assertThatThrownBy(() -> reply.get(5, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .cause()
            .isInstanceOfSatisfying(
                ResponseStatusException.class,
                failure -> assertThat(failure.getStatusCode().value()).isEqualTo(504));
      }
      assertThat(requests).hasValue(1);
    } finally {
      release.countDown();
      server.stop(0);
    }
  }

  @Test
  void tricklingBodyCannotExtendTheSecondaryClientsDeadline() throws Exception {
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    var cancelled = new CountDownLatch(1);
    server.createContext(
        "/api/v1/history",
        exchange -> {
          try (exchange) {
            exchange.sendResponseHeaders(200, 0);
            var out = exchange.getResponseBody();
            for (int i = 0; i < 60; i++) {
              out.write(' ');
              out.flush();
              Thread.sleep(100);
            }
          } catch (IOException disconnected) {
            cancelled.countDown();
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
          }
        });
    server.start();
    try {
      var client =
          new RestApiClient(
              new RestApiConfig(
                  "http://127.0.0.1:" + server.getAddress().getPort(), "", "FILES", 1, 5, 100),
              new ObjectMapper());
      assertThatThrownBy(() -> client.get("history"))
          .isInstanceOfSatisfying(
              RestApiClient.ApiException.class,
              failure -> assertThat(failure.status).isEqualTo(504));
      assertThat(cancelled.await(4, TimeUnit.SECONDS)).isTrue();
    } finally {
      server.stop(0);
    }
  }
}
