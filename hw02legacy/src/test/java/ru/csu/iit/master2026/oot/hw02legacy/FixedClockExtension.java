package ru.csu.iit.master2026.oot.hw02legacy;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.time.Clock;
import java.time.OffsetDateTime;

public final class FixedClockExtension implements ParameterResolver {

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == Clock.class;
    }

    @Override
    public Clock resolveParameter(ParameterContext parameter, ExtensionContext context) {
        FixedClock annotation = context.getTestMethod().map(method -> method.getAnnotation(FixedClock.class))
                .or(() -> context.getTestClass().map(type -> type.getAnnotation(FixedClock.class)))
                .orElseThrow(() -> new ParameterResolutionException("Укажите @FixedClock на методе или классе теста"));
        OffsetDateTime dateTime = OffsetDateTime.parse(annotation.value());
        return Clock.fixed(dateTime.toInstant(), dateTime.getOffset());
    }
}
