package org.wiremock.spring.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.annotation.DirtiesContext.HierarchyMode;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestContextManager;
import org.springframework.test.context.TestPropertySource;
import org.wiremock.spring.ConfigureWireMock;
import org.wiremock.spring.EnableWireMock;

class PredefinedPortTest {

  @Configuration
  static class Config {}

  @ContextConfiguration(classes = Config.class)
  @EnableWireMock(@ConfigureWireMock(usePortFromPredefinedPropertyIfFound = true))
  static class PropertyNotSet {}

  @ContextConfiguration(classes = Config.class)
  @TestPropertySource(properties = "wiremock.server.port=65433")
  @EnableWireMock(@ConfigureWireMock(usePortFromPredefinedPropertyIfFound = true))
  static class PropertySet {}

  @ContextConfiguration(classes = Config.class)
  @EnableWireMock({
    @ConfigureWireMock(name = "first", usePortFromPredefinedPropertyIfFound = true),
    @ConfigureWireMock(name = "second", usePortFromPredefinedPropertyIfFound = true)
  })
  static class TwoServersPropertyNotSet {}

  @Test
  void contextStaysCachedWhenPortPropertyIsNotSet() throws Exception {
    assertThat(isContextCachedAfterTestClass(new PropertyNotSet())).isTrue();
  }

  @Test
  void contextIsDirtyWhenPortPropertyIsSet() throws Exception {
    assertThat(isContextCachedAfterTestClass(new PropertySet())).isFalse();
  }

  @Test
  void serversSharingPortPropertyThatIsNotSetGetDifferentPorts() throws Exception {
    final TestContextManager manager = new TestContextManager(TwoServersPropertyNotSet.class);
    final TestContext testContext = manager.getTestContext();
    final ApplicationContext context = testContext.getApplicationContext();

    try {
      final int firstPort = Store.INSTANCE.findRequiredWireMockInstance(context, "first").port();
      final int secondPort = Store.INSTANCE.findRequiredWireMockInstance(context, "second").port();

      assertThat(firstPort).isNotEqualTo(secondPort);
    } finally {
      testContext.markApplicationContextDirty(HierarchyMode.EXHAUSTIVE);
    }
  }

  private static boolean isContextCachedAfterTestClass(final Object testInstance) throws Exception {
    final TestContextManager manager = new TestContextManager(testInstance.getClass());
    final TestContext testContext = manager.getTestContext();
    manager.beforeTestClass();
    manager.prepareTestInstance(testInstance);
    assertThat(testContext.hasApplicationContext()).isTrue();

    manager.afterTestClass();

    final boolean cached = testContext.hasApplicationContext();
    if (cached) {
      testContext.markApplicationContextDirty(HierarchyMode.EXHAUSTIVE);
    }
    return cached;
  }
}
