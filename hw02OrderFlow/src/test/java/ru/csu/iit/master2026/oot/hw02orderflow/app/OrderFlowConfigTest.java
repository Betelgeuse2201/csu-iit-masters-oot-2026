package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import ru.csu.iit.master2026.oot.hw02orderflow.config.OrderFlowConfig;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Pickup;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Promo;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

class OrderFlowConfigTest {

    @Test
    void sharesRepositoryBetweenUseCasesAndReports() {
        try (var context = new AnnotationConfigApplicationContext(OrderFlowConfig.class, FixedTime.class)) {
            Order order = context.getBean(PlaceOrder.class).place(draft().promo(Promo.NEWYEAR15));
            context.getBean(PayOrder.class).pay(order.id(), order.total());
            context.getBean(ShipOrder.class).ship(order.id());

            assertThat(context.getBean(OrderRepository.class).find(order.id())).containsSame(order);
            assertThat(context.getBean(TextSalesReport.class).render()).contains("ORD-1", "SHIPPED");
            assertThat(context.getBean(CsvSalesReport.class).render()).contains("ORD-1;SHIPPED;");
            assertThat(context.getBean(CancelOrder.class)).isNotNull();
        }
    }

    @Test
    void usesPrimaryClockForPromoValidity() {
        try (var context = new AnnotationConfigApplicationContext(OrderFlowConfig.class, ExpiredTime.class)) {
            assertThatThrownBy(() -> context.getBean(PlaceOrder.class).place(draft().promo(Promo.NEWYEAR15)))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Промокод NEWYEAR15 истёк");
            assertThat(context.getBean(OrderRepository.class).findAll()).isEmpty();
        }
    }

    static Order.Builder draft() {
        return Order.builder()
                .customer(new Customer(new CustomerId("c-1"), "Анна", new Email("anna@example.ru"), "+79000000001"))
                .delivery(new Pickup()).item("Товар", 1, rubles(100));
    }

    @Configuration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        @Primary
        Clock fixedClock() {
            return TestClocks.DEC_10;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class ExpiredTime {
        @Bean
        @Primary
        Clock expiredClock() {
            return TestClocks.JAN_1;
        }
    }
}
