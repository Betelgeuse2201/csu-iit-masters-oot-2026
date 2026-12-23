package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

public final class SmsForLargeOrders implements ChannelRule {

    private final Money threshold;

    public SmsForLargeOrders() {
        this(Money.rubles(10_000));
    }

    public SmsForLargeOrders(Money threshold) {
        this.threshold = threshold;
    }

    @Override
    public boolean deliver(Order order, String text) {
        if (order.total().compareTo(threshold) <= 0) {
            return false;
        }
        System.out.println("[SMS " + order.customer().phone() + "] " + text);
        return true;
    }
}
