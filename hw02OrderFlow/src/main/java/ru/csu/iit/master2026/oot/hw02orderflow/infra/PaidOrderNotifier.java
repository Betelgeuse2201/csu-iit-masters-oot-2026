package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import org.springframework.context.event.EventListener;
import ru.csu.iit.master2026.oot.hw02orderflow.app.Notifier;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderPaid;

public final class PaidOrderNotifier {

    private final Notifier notifier;

    public PaidOrderNotifier(Notifier notifier) {
        this.notifier = notifier;
    }

    @EventListener
    public void onPaid(OrderPaid event) {
        notifier.orderPaid(event.order());
    }
}
