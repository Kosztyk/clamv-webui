package info.trizub.clamav.webclient.service;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * An InputStream response may arrive as soon as the headers do. Charge the body to the same
 * monotonic deadline. The caller owns the stream and closes it on every exit, including timeout.
 */
final class RestResponseDeadline {
  private RestResponseDeadline() {}

  static byte[] read(long started, Duration budget, Callable<byte[]> reader)
      throws IOException, InterruptedException {
    long deadline = started + budget.toNanos();
    FutureTask<byte[]> task = new FutureTask<>(reader);
    try {
      Thread.startVirtualThread(task);
      byte[] bytes = task.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
      if (deadline - System.nanoTime() <= 0) throw new TimeoutException();
      return bytes;
    } catch (TimeoutException expired) {
      HttpTimeoutException timeout = new HttpTimeoutException("REST API response timed out");
      timeout.initCause(expired);
      throw timeout;
    } catch (ExecutionException failed) {
      throw new IOException("REST API response read failed", failed);
    } finally {
      task.cancel(true);
    }
  }
}
