package ru.csu.iit.master2026.oot.hw02di;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class MiniContextTest {

    @Test
    void createsFreshPrototypeForEachLookupAndInjection() {
        MiniContext context = new MiniContext(PrototypeConfig.class);

        assertThat(context.getBean(UseTicket.class).ticket())
                .isNotSameAs(context.getBean(OtherUseTicket.class).ticket());
        assertThat(context.getBean(Ticket.class)).isNotSameAs(context.getBean(Ticket.class));
    }

    @Test
    void reportsMissingTypeAndNamesAllAmbiguousCandidates() {
        MiniContext context = new MiniContext(FirstConfig.class, SecondConfig.class);

        assertThatIllegalStateException().isThrownBy(() -> context.getBean(Ticket.class))
                .withMessage("Нет бина типа Ticket");
        assertThatIllegalStateException().isThrownBy(() -> context.getBean(CharSequence.class))
                .withMessageContainingAll("first", "second");
    }

    @Test
    void reportsCycleDuringConstruction() {
        assertThatIllegalStateException().isThrownBy(() -> new MiniContext(CycleConfig.class))
                .withMessageContaining("a → b → a");
    }

    @Test
    void reportsCycleBetweenPrototypesDuringConstruction() {
        assertThatIllegalStateException().isThrownBy(() -> new MiniContext(PrototypeCycleConfig.class))
                .withMessageContaining("a → b → a");
    }

    @Test
    void postProcessesBothSingletonAndPrototypeBeforeReturningThem() {
        MiniContext context = new MiniContext(ProxyConfig.class);

        Service service = context.getBean(Service.class);
        assertThat(service.name()).isEqualTo("service");
        assertThat(service).isSameAs(context.getBean(Service.class));
        assertThat(context.getBean(Ticket.class).name()).isEqualTo("ticket");
        assertThatIllegalStateException().isThrownBy(() -> context.getBean(ConcreteService.class))
                .withMessage("Нет бина типа ConcreteService");
    }

    @Test
    void ignoresInterfaceProxyWhenLookingUpTheConcreteClass() {
        MiniContext context = new MiniContext(PlainAndProxiedConfig.class);

        assertThat(context.getBean(ConcreteService.class).name()).isEqualTo("original");
        assertThatIllegalStateException().isThrownBy(() -> context.getBean(Service.class))
                .withMessageContainingAll("plain", "proxied");
    }

    @Test
    void injectsConcreteServiceInEitherConfigOrder() {
        var first = new MiniContext(ClientConfig.class, ServicesConfig.class);
        var last = new MiniContext(ServicesConfig.class, ClientConfig.class);

        for (var context : new MiniContext[]{first, last}) {
            assertThat(context.getBean(Client.class).service()).isSameAs(context.getBean(ConcreteService.class));
        }
    }

    record Client(ConcreteService service) {
    }

    static class ClientConfig {
        @Bean
        Client client(ConcreteService service) {
            return new Client(service);
        }
    }

    static class ServicesConfig {
        @Bean
        ConcreteService plain() {
            return new ConcreteService();
        }

        @Bean
        ConcreteService wrapped() {
            return new ConcreteService();
        }

        @Bean
        BeanPostProcessor wrapper() {
            return (bean, name) -> name.equals("wrapped") ? (Service) () -> name : bean;
        }
    }

    record Ticket(String name) {
    }

    record UseTicket(Ticket ticket) {
    }

    record OtherUseTicket(Ticket ticket) {
    }

    static class PrototypeConfig {
        @Bean
        @Prototype
        Ticket ticket() {
            return new Ticket("ticket");
        }

        @Bean
        UseTicket useTicket(Ticket ticket) {
            return new UseTicket(ticket);
        }

        @Bean
        OtherUseTicket otherUseTicket(Ticket ticket) {
            return new OtherUseTicket(ticket);
        }
    }

    static class FirstConfig {
        @Bean
        String first() {
            return "one";
        }
    }

    static class SecondConfig {
        @Bean
        String second() {
            return "two";
        }
    }

    record First(Second second) {
    }

    record Second(First first) {
    }

    static class CycleConfig {
        @Bean
        First a(Second second) {
            return new First(second);
        }

        @Bean
        Second b(First first) {
            return new Second(first);
        }
    }

    static class PrototypeCycleConfig {
        @Bean
        @Prototype
        First a(Second second) {
            return new First(second);
        }

        @Bean
        @Prototype
        Second b(First first) {
            return new Second(first);
        }
    }

    interface Service {
        String name();
    }

    static class ConcreteService implements Service {
        @Override
        public String name() {
            return "original";
        }
    }

    static class ProxyConfig {
        @Bean
        ConcreteService service() {
            return new ConcreteService();
        }

        @Bean
        @Prototype
        Ticket ticket() {
            return new Ticket("original");
        }

        @Bean
        BeanPostProcessor wrapper() {
            return (bean, name) -> {
                if (bean instanceof Service) {
                    return Proxy.newProxyInstance(Service.class.getClassLoader(),
                            new Class<?>[]{Service.class}, (proxy, method, args) -> name);
                }
                return bean instanceof Ticket ? new Ticket(name) : bean;
            };
        }
    }

    static class PlainAndProxiedConfig {
        @Bean
        ConcreteService plain() {
            return new ConcreteService();
        }

        @Bean
        @Prototype
        ConcreteService proxied() {
            return new ConcreteService();
        }

        @Bean
        BeanPostProcessor wrapper() {
            return (bean, name) -> name.equals("proxied")
                    ? Proxy.newProxyInstance(Service.class.getClassLoader(),
                            new Class<?>[]{Service.class}, (proxy, method, args) -> name)
                    : bean;
        }
    }
}
