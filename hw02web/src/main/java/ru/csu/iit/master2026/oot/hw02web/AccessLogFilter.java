package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

public final class AccessLogFilter implements Filter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Clock clock;
    private final Consumer<String> log;

    public AccessLogFilter(Clock clock, Consumer<String> log) {
        this.clock = clock;
        this.log = log;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException | Error failure) {
            logFailure(httpRequest, failure);
            throw failure;
        }
        writeLog(httpRequest, httpResponse.getStatus());
    }

    private void logFailure(HttpServletRequest request, Throwable failure) {
        try {
            writeLog(request, HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (RuntimeException | Error loggingFailure) {
            if (loggingFailure != failure) {
                failure.addSuppressed(loggingFailure);
            }
        }
    }

    private void writeLog(HttpServletRequest request, int status) {
        Object id = request.getAttribute(RequestIdFilter.ATTRIBUTE);
        log.accept(LocalTime.now(clock).format(TIME) + " " + request.getMethod() + " "
                + request.getRequestURI() + " " + status + " " + (id == null ? "-" : id));
    }
}
