package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.csu.iit.master2026.oot.hw02orderflow.config.OrderFlowConfig;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Pickup;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.ConsoleNotifier;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.EmailRule;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.SmsForCustomers;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.SmsForLargeOrders;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

class Variant21Test {

    @Test
    void broadcastsInOrderAndReportsFirstFailureAfterAllMembers() {
        Order order = order("c-1", 3490);
        Notifier email = mock(Notifier.class);
        Notifier sms = mock(Notifier.class);
        Notifier accounting = mock(Notifier.class);
        var firstFailure = new IllegalStateException("Шлюз не ответил");
        doThrow(firstFailure).when(sms).orderPaid(order);
        doThrow(new IllegalArgumentException("Ошибка учёта")).when(accounting).orderPaid(order);
        var broadcast = new BroadcastNotifier(List.of(email, sms, accounting), TestClocks.DEC_10);

        assertThatThrownBy(() -> broadcast.orderPaid(order))
                .isInstanceOf(NotificationFailedException.class).hasCause(firstFailure);
        InOrder calls = inOrder(email, sms, accounting);
        calls.verify(email).orderPaid(order);
        calls.verify(sms).orderPaid(order);
        calls.verify(accounting).orderPaid(order);
        assertThat(broadcast.failures()).containsExactly(
                "2026-12-10 10:00:00 orderPaid ORD-1 #2: Шлюз не ответил",
                "2026-12-10 10:00:00 orderPaid ORD-1 #3: Ошибка учёта");
        assertThatThrownBy(() -> new BroadcastNotifier(List.of(), TestClocks.DEC_10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recordsAllFailuresAndCountsNestedBroadcastAsOneMember() {
        Order order = order("c-1", 3490);
        Notifier sms = mock(Notifier.class);
        Notifier email = mock(Notifier.class);
        doThrow(new IllegalStateException("SMS")).when(sms).orderPaid(order);
        doThrow(new IllegalStateException("Email")).when(email).orderPaid(order);
        var inner = new BroadcastNotifier(List.of(sms, email), TestClocks.DEC_10);
        var outer = new BroadcastNotifier(List.of(inner), TestClocks.DEC_10);

        assertThatThrownBy(() -> outer.orderPaid(order))
                .isInstanceOf(NotificationFailedException.class)
                .hasCauseInstanceOf(NotificationFailedException.class);
        assertThat(inner.failures()).hasSize(2);
        assertThat(outer.failures()).hasSize(1);
    }

    @Test
    void keepsFailuresAcrossNotifications() {
        Order order = order("c-1", 3490);
        Notifier sms = mock(Notifier.class);
        doThrow(new IllegalStateException("Сбой")).when(sms).orderPaid(order);
        var broadcast = new BroadcastNotifier(List.of(sms), TestClocks.DEC_10);

        assertThatThrownBy(() -> broadcast.orderPaid(order)).isInstanceOf(NotificationFailedException.class);
        broadcast.orderPlaced(order);

        assertThat(broadcast.failures()).containsExactly("2026-12-10 10:00:00 orderPaid ORD-1 #1: Сбой");
    }

    @Test
    void usesFirstMatchingChannelAndKeepsEmailForPaymentAndCancellation() {
        Notifier notifier = new ConsoleNotifier(List.of(
                new SmsForCustomers(Set.of(new CustomerId("c-2"))),
                new SmsForLargeOrders(rubles(10000)),
                new EmailRule()));
        Order optedIn = order("c-2", 3490);
        Order atThreshold = order("c-1", 10000);
        Order large = order("c-1", 10001);

        assertThat(TestConsole.capture(() -> {
            notifier.orderPlaced(optedIn);
            notifier.orderShipped(atThreshold);
            notifier.orderPlaced(large);
            notifier.orderPaid(optedIn);
            notifier.orderCancelled(large, large.total());
        }).lines().toList()).containsExactly(
                "[SMS +79000000001] Анна, заказ ORD-1 принят. Сумма: 3490.00 руб.",
                "[EMAIL anna@example.ru] Заказ ORD-1 передан в доставку, срок 0 дн.",
                "[SMS +79000000001] Анна, заказ ORD-1 принят. Сумма: 10001.00 руб.",
                "[EMAIL anna@example.ru] Заказ ORD-1 оплачен",
                "[EMAIL anna@example.ru] Заказ ORD-1 отменён");

        assertThatThrownBy(() -> new ConsoleNotifier(List.of((order, text) -> false)).orderPlaced(optedIn))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void springUsesBroadcastAndPreservesRefundBeforeCancellationEmail() {
        try (var context = new AnnotationConfigApplicationContext(OrderFlowConfig.class, OrderFlowConfigTest.FixedTime.class)) {
            assertThat(context.getBean(Notifier.class)).isInstanceOf(BroadcastNotifier.class);
            Order order = context.getBean(PlaceOrder.class).place(OrderFlowConfigTest.draft());
            context.getBean(PayOrder.class).pay(order.id(), order.total());
            assertThat(TestConsole.capture(() -> context.getBean(CancelOrder.class).cancel(order.id())).lines().toList())
                    .containsExactly("Возврат 100.00 руб. по заказу ORD-1",
                            "[EMAIL anna@example.ru] Заказ ORD-1 отменён");
        }
    }

    private Order order(String customerId, long total) {
        return Order.builder()
                .customer(new Customer(new CustomerId(customerId), "Анна", new Email("anna@example.ru"), "+79000000001"))
                .delivery(new Pickup()).item("Товар", 1, rubles(total)).build(new OrderId("ORD-1"));
    }
}
