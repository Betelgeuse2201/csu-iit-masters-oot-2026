package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import org.springframework.context.ApplicationEventPublisher;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderEvent;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderEvents;

public final class SpringOrderEvents implements OrderEvents {

    private final ApplicationEventPublisher publisher;

    public SpringOrderEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(OrderEvent event) {
        publisher.publishEvent(event);
    }
}
