package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

public interface ChannelRule {
    boolean deliver(Order order, String text);
}
