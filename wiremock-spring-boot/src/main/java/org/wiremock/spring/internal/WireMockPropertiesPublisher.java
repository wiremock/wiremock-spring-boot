package org.wiremock.spring.internal;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;
import org.wiremock.spring.ConfigureWireMock;

class WireMockPropertiesPublisher {
  private static final Logger LOGGER = LoggerFactory.getLogger(WireMockPropertiesPublisher.class);

  private final ConfigurableEnvironment environment;

  WireMockPropertiesPublisher(final ConfigurableEnvironment environment) {
    this.environment = environment;
  }

  void publish(final ConfigureWireMock options, final WireMockServer server) {
    if (server.isHttpEnabled()) {
      this.publishProperties(
          options.baseUrlProperties(),
          String.format("http://localhost:%d", server.port()),
          "HTTP base URL");
      this.publishProperties(options.portProperties(), String.valueOf(server.port()), "HTTP port");
    }

    if (server.isHttpsEnabled()) {
      this.publishProperties(
          options.httpsBaseUrlProperties(),
          String.format("https://localhost:%d", server.httpsPort()),
          "HTTPS base URL");
      this.publishProperties(
          options.httpsPortProperties(), String.valueOf(server.httpsPort()), "HTTPS port");
    }
  }

  private void publishProperties(
      final String[] propertyNames, final String value, final String description) {
    Arrays.stream(propertyNames)
        .filter(StringUtils::hasText)
        .forEach(propertyName -> this.publishProperty(propertyName, value, description));
  }

  private void publishProperty(
      final String propertyName, final String value, final String description) {
    final String property = propertyName + "=" + value;
    LOGGER.info(
        "Adding property '{}' with {} to Spring application context", property, description);
    TestPropertyValues.of(property).applyTo(this.environment);
  }
}
