package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.Filter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderFiltersTest {

    private static final String REQUEST_ID = "X-Request-Id";
    private static final String API_KEY = "X-Api-Key";
    private static final String URI = "/orders/ORD-1";
    private static final String ORDER = "ORD-1 PAID 3490.00 руб.";
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T05:00:45Z"), ZoneOffset.ofHours(5));

    private final OrdersServlet servlet = new OrdersServlet(Map.of("ORD-1", ORDER));
    private final List<String> log = new ArrayList<>();

    @Test
    void preservesIncomingRequestId() throws ServletException, IOException {
        var request = new MockHttpServletRequest("GET", URI);
        request.addHeader(REQUEST_ID, "client-id");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        new RequestIdFilter(() -> "generated").doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(request.getAttribute("requestId")).isEqualTo("client-id");
        assertThat(response.getHeader(REQUEST_ID)).isEqualTo("client-id");
    }

    @Test
    void routesAndLogsAcceptedAndRejectedRequests() throws ServletException, IOException {
        List<Filter> filters = List.of(
                new RequestIdFilter(() -> "req-7"),
                new AccessLogFilter(CLOCK, log::add),
                new ApiKeyFilter(Set.of("first", "second")),
                new RateLimitFilter(CLOCK, 1));

        assertThat(send(filters, null).getStatus()).isEqualTo(401);
        var unauthorized = send(filters, "unknown");
        assertThat(unauthorized.getStatus()).isEqualTo(401);
        assertThat(unauthorized.getHeader(REQUEST_ID)).isEqualTo("req-7");
        assertThat(unauthorized.getContentAsString()).isEqualTo("Нужен ключ API");

        var accepted = send(filters, "first");
        assertThat(accepted.getStatus()).isEqualTo(200);
        assertThat(accepted.getContentAsString()).isEqualTo(ORDER);
        var limited = send(filters, "first");
        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(limited.getHeader("Retry-After")).isEqualTo("15");
        assertThat(limited.getContentAsString()).isEmpty();
        assertThat(send(filters, "second").getStatus()).isEqualTo(200);

        assertThat(log).containsExactly(
                "10:00:45 GET /orders/ORD-1 401 req-7",
                "10:00:45 GET /orders/ORD-1 401 req-7",
                "10:00:45 GET /orders/ORD-1 200 req-7",
                "10:00:45 GET /orders/ORD-1 429 req-7",
                "10:00:45 GET /orders/ORD-1 200 req-7");
    }

    @Test
    void logsFailureAndRethrowsOriginalException() {
        var failure = new ServletException("Ошибка");
        var request = new MockHttpServletRequest("GET", URI);
        var response = new MockHttpServletResponse();

        assertThatThrownBy(() -> new AccessLogFilter(CLOCK, log::add)
                .doFilter(request, response, (req, res) -> {
                    throw failure;
                })).isSameAs(failure);
        assertThat(log).containsExactly("10:00:45 GET /orders/ORD-1 500 -");
    }

    @Test
    void preservesOriginalExceptionWhenLoggingAlsoFails() {
        var failure = new ServletException("Ошибка обработки");
        var loggingFailure = new IllegalStateException("Ошибка журнала");
        var filter = new AccessLogFilter(CLOCK, line -> {
            throw loggingFailure;
        });

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", URI),
                new MockHttpServletResponse(), (req, res) -> {
                    throw failure;
                })).isSameAs(failure);
        assertThat(failure.getSuppressed()).containsExactly(loggingFailure);
    }

    @Test
    void resetsLimitAtTheStartOfNextMinute() throws ServletException, IOException {
        var current = new AtomicReference<>(CLOCK);
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return current.get().getZone();
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return current.get().withZone(zone);
            }

            @Override
            public Instant instant() {
                return current.get().instant();
            }
        };
        List<Filter> filters = List.of(new RateLimitFilter(clock, 1));

        assertThat(send(filters, "first").getStatus()).isEqualTo(200);
        current.set(Clock.fixed(Instant.parse("2026-12-10T05:00:59Z"), CLOCK.getZone()));
        assertThat(send(filters, "first").getHeader("Retry-After")).isEqualTo("1");
        current.set(Clock.fixed(Instant.parse("2026-12-10T05:01:00Z"), CLOCK.getZone()));
        assertThat(send(filters, "first").getStatus()).isEqualTo(200);
    }

    @Test
    void doesNotCallServletTwice() throws ServletException, IOException {
        var chain = new SimpleFilterChain(List.of(), servlet);
        var request = new MockHttpServletRequest("GET", URI);
        var response = new MockHttpServletResponse();

        chain.doFilter(request, response);

        assertThat(response.getContentAsString()).isEqualTo(ORDER);
        assertThatThrownBy(() -> chain.doFilter(request, response)).isInstanceOf(IllegalStateException.class);
    }

    private MockHttpServletResponse send(List<Filter> filters, String key) throws ServletException, IOException {
        var request = new MockHttpServletRequest("GET", URI);
        if (key != null) {
            request.addHeader(API_KEY, key);
        }
        var response = new MockHttpServletResponse();
        new SimpleFilterChain(filters, servlet).doFilter(request, response);
        return response;
    }
}
