package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CourierDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.ExpressDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderItem;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

class OrderScenariosTest {

    private final Customer anna = new Customer(new CustomerId("c-1"), "Анна",
            new Email("anna@example.ru"), "+79000000001");
    private final List<OrderItem> laptop = List.of(new OrderItem("Ноутбук", 1, rubles(64990)));

    private final TestInfrastructure infra = new TestInfrastructure();
    private final PlaceOrder placeOrder = new PlaceOrder(infra.orders, infra.notifier, TestClocks.DEC_10);
    private final List<OrderEvent> events = new ArrayList<>();
    private final PayOrder payOrder = new PayOrder(infra.orders, events::add);
    private final CancelOrder cancelOrder = new CancelOrder(infra.orders, infra.notifier);

    @Test
    void savesOrderAndNotifiesCustomer() {
        Order order = placeOrder.place(
                Order.builder().customer(anna).items(laptop).delivery(new ExpressDelivery()));

        assertThat(infra.orders.find(order.id())).contains(order);
        assertThat(infra.notifier.events).containsExactly("placed ORD-1");
    }

    @Test
    void savesPaymentBeforePublishingEvent() {
        Order order = placeOrder.place(Order.builder().customer(anna).items(laptop).delivery(new CourierDelivery()));
        OrderRepository orders = mock(OrderRepository.class);
        when(orders.find(order.id())).thenReturn(Optional.of(order));
        PayOrder payment = new PayOrder(orders, event -> {
            verify(orders).save(order);
            events.add(event);
        });

        payment.pay(order.id(), order.total());

        assertThat(events).containsExactly(new OrderPaid(order));
    }

    @Test
    void rejectsIncorrectPaymentWithoutPublishingEvent() {
        Order order = placeOrder.place(
                Order.builder().customer(anna).items(laptop).delivery(new CourierDelivery()));

        assertThatThrownBy(() -> payOrder.pay(order.id(), rubles(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(order.status()).isEqualTo(OrderStatus.NEW);
        assertThat(events).isEmpty();
    }

    @Test
    void paidOrderPublishesEventAndCancellationRefundsPayment() {
        Order order = placeOrder.place(
                Order.builder().customer(anna).items(laptop).delivery(new CourierDelivery()));
        payOrder.pay(order.id(), rubles(64990));

        assertThat(events).containsExactly(new OrderPaid(order));
        cancelOrder.cancel(order.id());

        assertThat(infra.notifier.events).containsExactly(
                "placed ORD-1", "cancelled ORD-1 refund 64990.00 руб.");
    }
}
