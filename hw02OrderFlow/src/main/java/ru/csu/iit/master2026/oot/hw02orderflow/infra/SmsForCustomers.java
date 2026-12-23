package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

import java.util.Set;

public final class SmsForCustomers implements ChannelRule {

    private final Set<CustomerId> customers;

    public SmsForCustomers(Set<CustomerId> customers) {
        this.customers = Set.copyOf(customers);
    }

    @Override
    public boolean deliver(Order order, String text) {
        if (!customers.contains(order.customer().id())) {
            return false;
        }
        System.out.println("[SMS " + order.customer().phone() + "] " + text);
        return true;
    }
}
