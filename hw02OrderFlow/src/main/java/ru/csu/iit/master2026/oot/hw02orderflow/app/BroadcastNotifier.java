package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public final class BroadcastNotifier implements Notifier {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<Notifier> members;
    private final Clock clock;
    private final List<String> failures = Collections.synchronizedList(new ArrayList<>());

    public BroadcastNotifier(List<Notifier> members, Clock clock) {
        if (members.isEmpty()) {
            throw new IllegalArgumentException("Нужен хотя бы один нотификатор");
        }
        this.members = List.copyOf(members);
        this.clock = clock;
    }

    @Override
    public void orderPlaced(Order order) {
        broadcast("orderPlaced", order, member -> member.orderPlaced(order));
    }

    @Override
    public void orderPaid(Order order) {
        broadcast("orderPaid", order, member -> member.orderPaid(order));
    }

    @Override
    public void orderShipped(Order order) {
        broadcast("orderShipped", order, member -> member.orderShipped(order));
    }

    @Override
    public void orderCancelled(Order order, Money refund) {
        broadcast("orderCancelled", order, member -> member.orderCancelled(order, refund));
    }

    public List<String> failures() {
        return List.copyOf(failures);
    }

    private void broadcast(String event, Order order, Consumer<Notifier> send) {
        RuntimeException firstFailure = null;
        for (int i = 0; i < members.size(); i++) {
            try {
                send.accept(members.get(i));
            } catch (RuntimeException failure) {
                failures.add(LocalDateTime.now(clock).format(TIMESTAMP)
                        + " " + event + " " + order.id() + " #" + (i + 1) + ": " + failure.getMessage());
                if (firstFailure == null) {
                    firstFailure = failure;
                }
            }
        }
        if (firstFailure != null) {
            throw new NotificationFailedException(firstFailure.getMessage(), firstFailure);
        }
    }
}
