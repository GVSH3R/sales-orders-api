package com.example.salesorders.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void assignsAServerGeneratedIdAndClearsItAfterwards() throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(RequestIdFilter.HEADER, "bad id\ninjected");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(
        request,
        response,
        (req, res) -> assertThat(MDC.get(RequestIdFilter.MDC_KEY)).matches("[0-9a-fA-F-]{36}"));

    String responseId = response.getHeader(RequestIdFilter.HEADER);
    assertThat(responseId).matches("[0-9a-fA-F-]{36}");
    assertThat(responseId).isNotEqualTo("bad id\ninjected");
    assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
  }
}
