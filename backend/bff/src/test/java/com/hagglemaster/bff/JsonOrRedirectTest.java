package com.hagglemaster.bff;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JsonOrRedirectTest {

  private final JsonOrRedirect strategy = new JsonOrRedirect();

  @Test
  void callerAcceptingJsonGetsTheUrlInTheBody() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
    request.addHeader("Accept", "application/json");
    MockHttpServletResponse response = new MockHttpServletResponse();

    strategy.sendRedirect(request, response, "http://kc.test/logout?a=1&b=\"x\"");

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentType()).startsWith("application/json");
    assertThat(response.getContentAsString())
        .isEqualTo("{\"redirectUrl\":\"http://kc.test/logout?a=1&b=\\\"x\\\"\"}");
  }

  @Test
  void anyoneElseIsRedirected() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
    request.addHeader("Accept", "text/html");
    MockHttpServletResponse response = new MockHttpServletResponse();

    strategy.sendRedirect(request, response, "http://kc.test/logout");

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl()).isEqualTo("http://kc.test/logout");
  }
}
