package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

public final class EmailRule implements ChannelRule {

    @Override
    public boolean deliver(Order order, String text) {
        System.out.println("[EMAIL " + order.customer().email() + "] " + text);
        return true;
    }
}
