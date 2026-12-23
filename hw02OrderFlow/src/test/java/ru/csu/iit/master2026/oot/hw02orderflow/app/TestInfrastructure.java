package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.infra.InMemoryOrderRepository;

/** Семейство для тестов: заказы в памяти, уведомления запоминаются. Поля открыты для проверок. */
final class TestInfrastructure {

    final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    final RecordingNotifier notifier = new RecordingNotifier();
}
