package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import ru.csu.iit.master2026.oot.hw02orderflow.config.OrderFlowConfig;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderStatus;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderPaidSpringTest {

    @Test
    void notifiesClientAndIndependentSubscriberAfterSavingPayment() {
        try (var context = new AnnotationConfigApplicationContext(
                OrderFlowConfig.class, OrderFlowConfigTest.FixedTime.class, ExtraSubscriberConfig.class)) {
            Order order = context.getBean(PlaceOrder.class).place(OrderFlowConfigTest.draft());
            String output = TestConsole.capture(() -> context.getBean(PayOrder.class).pay(order.id(), order.total()));

            assertThat(output.lines().toList()).containsExactly("[EMAIL anna@example.ru] Заказ ORD-1 оплачен");
            assertThat(context.getBean(PaidOrders.class).received).containsExactly(OrderStatus.PAID);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class ExtraSubscriberConfig {
        @Bean
        PaidOrders paidOrders(OrderRepository orders) {
            return new PaidOrders(orders);
        }
    }

    static class PaidOrders {
        private final OrderRepository orders;
        private final List<OrderStatus> received = new ArrayList<>();

        PaidOrders(OrderRepository orders) {
            this.orders = orders;
        }

        @EventListener
        public void onPaid(OrderPaid event) {
            received.add(orders.find(event.order().id()).orElseThrow().status());
        }
    }
}
