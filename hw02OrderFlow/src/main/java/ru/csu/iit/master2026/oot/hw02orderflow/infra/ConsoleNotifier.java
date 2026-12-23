package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.app.Notifier;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.ExpressDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

import java.util.List;

/** Уведомления с выбором канала по правилам. */
public final class ConsoleNotifier implements Notifier {

    private static final Money SMS_FROM = Money.rubles(10_000);

    private final List<ChannelRule> rules;
    private final EmailRule email = new EmailRule();

    public ConsoleNotifier() {
        this(List.of(new SmsForLargeOrders(SMS_FROM), new EmailRule()));
    }

    public ConsoleNotifier(List<ChannelRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public void orderPlaced(Order order) {
        String text = order.customer().name() + ", заказ " + order.id()
                + " принят. Сумма: " + order.total();
        if (order.delivery() instanceof ExpressDelivery) {
            text += " Экспресс-доставка: привезём завтра.";
        }
        deliver(order, text);
    }

    @Override
    public void orderPaid(Order order) {
        email.deliver(order, "Заказ " + order.id() + " оплачен");
    }

    @Override
    public void orderShipped(Order order) {
        deliver(order, "Заказ " + order.id() + " передан в доставку, срок "
                + order.delivery().days() + " дн.");
    }

    @Override
    public void orderCancelled(Order order, Money refund) {
        email.deliver(order, "Заказ " + order.id() + " отменён");
    }

    private void deliver(Order order, String text) {
        for (ChannelRule rule : rules) {
            if (rule.deliver(order, text)) {
                return;
            }
        }
        throw new IllegalStateException("Нет канала для заказа " + order.id());
    }
}
