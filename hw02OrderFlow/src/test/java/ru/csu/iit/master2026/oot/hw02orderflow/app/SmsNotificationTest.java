package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.ExpressDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.SmsNotifier;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.GatewayTimeoutException;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.SmsGatewayClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

class SmsNotificationTest {

    @Test
    void sendsAllFourMessagesWithoutLeadingPlus() {
        Notifier notifier = new SmsNotifier(new SmsGatewayClient(0));
        Order order = order("Анна");

        String output = TestConsole.capture(() -> {
            notifier.orderPlaced(order);
            notifier.orderPaid(order);
            notifier.orderShipped(order);
            notifier.orderCancelled(order, order.total());
        });

        assertThat(output.lines().toList()).containsExactly(
                "[SMS-GW 79000000001] Анна, заказ ORD-1 принят. Сумма: 3490.00 руб.",
                "[SMS-GW 79000000001] Заказ ORD-1 оплачен",
                "[SMS-GW 79000000001] Заказ ORD-1 передан в доставку, срок 1 дн.",
                "[SMS-GW 79000000001] Заказ ORD-1 отменён");
    }

    @Test
    void truncatesLongMessageAndKeepsTimeoutCause() {
        Order order = order("а".repeat(161));
        Notifier working = new SmsNotifier(new SmsGatewayClient(0));
        assertThat(TestConsole.capture(() -> working.orderPlaced(order)).lines().toList())
                .containsExactly("[SMS-GW 79000000001] " + "а".repeat(157) + "...");
        Notifier failing = new SmsNotifier(new SmsGatewayClient(1));
        assertThatThrownBy(() -> failing.orderPlaced(order))
                .isInstanceOf(NotificationFailedException.class).hasCauseInstanceOf(GatewayTimeoutException.class);
    }

    @Test
    void retriesOnlyDeliveryFailuresAndStopsAtLimit() {
        Notifier inner = mock(Notifier.class);
        Order order = order("Анна");
        NotificationFailedException failure = new NotificationFailedException("Сбой");
        doThrow(failure).doNothing().when(inner).orderPaid(order);
        doThrow(failure).when(inner).orderPlaced(order);
        doThrow(new IllegalArgumentException()).when(inner).orderShipped(order);
        Notifier notifier = new RetryingNotifier(inner, 3);

        notifier.orderPaid(order);
        assertThatThrownBy(() -> notifier.orderPlaced(order)).isSameAs(failure);
        assertThatThrownBy(() -> notifier.orderShipped(order)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetryingNotifier(inner, 0)).isInstanceOf(IllegalArgumentException.class);
        verify(inner, times(2)).orderPaid(order);
        verify(inner, times(3)).orderPlaced(order);
        verify(inner).orderShipped(order);
    }

    private static Order order(String name) {
        return Order.builder()
                .customer(new Customer(new CustomerId("c-1"), name, new Email("anna@example.ru"), "+79000000001"))
                .item("Товар", 1, rubles(2990)).delivery(new ExpressDelivery()).build(new OrderId("ORD-1"));
    }
}
