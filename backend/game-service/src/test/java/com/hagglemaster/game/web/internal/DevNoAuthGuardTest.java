package com.hagglemaster.game.web.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DevNoAuthGuardTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(DevNoAuthGuard.class, DevHeaderSubjectResolver.class);

  @Test
  void refusesToStartWithProd() {
    runner
        .withPropertyValues("spring.profiles.active=dev-noauth,prod")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("must never run with 'prod'"));
  }

  @Test
  void startsWithDevNoAuthAlone() {
    runner
        .withPropertyValues("spring.profiles.active=dev,dev-noauth")
        .run(context -> assertThat(context).hasNotFailed().hasSingleBean(SubjectResolver.class));
  }

  @Test
  void prodAloneHasNoDevHeaderResolver() {
    runner
        .withPropertyValues("spring.profiles.active=prod")
        .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SubjectResolver.class));
  }
}
