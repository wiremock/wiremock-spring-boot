package org.wiremock.spring.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.wiremock.spring.ConfigureWireMock;
import org.wiremock.spring.EnableWireMock;
import org.wiremock.spring.WireMockConfigurationCustomizer;

class FailedContextStartupTest {

  private static final AtomicReference<GenericApplicationContext> CONTEXT = new AtomicReference<>();
  private static final AtomicReference<WireMockServer> FIRST_SERVER = new AtomicReference<>();

  /** Keeps the first server, because it is removed from the Store after the failure. */
  static class FailingCustomizer implements WireMockConfigurationCustomizer {
    @Override
    public void customize(
        final WireMockConfiguration configuration, final ConfigureWireMock options) {
      FIRST_SERVER.set(Store.INSTANCE.findWireMockInstance(CONTEXT.get(), "first"));
      throw new IllegalStateException("second server failed");
    }
  }

  @EnableWireMock({
    @ConfigureWireMock(name = "first"),
    @ConfigureWireMock(name = "second", configurationCustomizers = FailingCustomizer.class)
  })
  static class SecondServerFails {}

  @EnableWireMock(@ConfigureWireMock(name = "first"))
  static class SingleServer {}

  @Test
  void startedServersAreStoppedWhenAnotherServerFailsToStart() {
    final GenericApplicationContext context = new GenericApplicationContext();
    CONTEXT.set(context);

    try {
      assertThatThrownBy(() -> customizeContext(context, SecondServerFails.class))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("second server failed");

      assertThat(FIRST_SERVER.get()).isNotNull();
      assertThat(FIRST_SERVER.get().isRunning()).isFalse();
      assertThat(Store.INSTANCE.findWireMockInstance(context, "first")).isNull();
    } finally {
      Store.INSTANCE.remove(context);
      CONTEXT.set(null);
      final WireMockServer server = FIRST_SERVER.getAndSet(null);
      if (server != null) {
        server.stop();
      }
    }
  }

  @Test
  void contextThatFailedToRefreshIsRemovedFromStore() {
    final GenericApplicationContext context = new GenericApplicationContext();
    customizeContext(context, SingleServer.class);
    final WireMockServer server = Store.INSTANCE.findWireMockInstance(context, "first");
    context.registerBean(
        "broken",
        String.class,
        () -> {
          throw new IllegalStateException("broken bean");
        });

    try {
      assertThatThrownBy(context::refresh).hasRootCauseMessage("broken bean");

      assertThat(server.isRunning()).isFalse();
      assertThat(Store.INSTANCE.findWireMockInstance(context, "first")).isNull();
    } finally {
      Store.INSTANCE.remove(context);
    }
  }

  private static void customizeContext(
      final GenericApplicationContext context, final Class<?> testClass) {
    new WireMockContextCustomizerFactory()
        .createContextCustomizer(testClass, List.of())
        .customizeContext(context, null);
  }
}
