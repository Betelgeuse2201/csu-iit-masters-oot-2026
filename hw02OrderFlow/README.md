# hw02OrderFlow. ДЗ2, задачи 1, 2, 3 и 5

Копия конечного состояния `class06OrderFlow` (пакет переименован в `hw02orderflow`), в зависимостях добавлен
`spring-context`. Условие — в [hw02/README.md](../hw02/README.md), варианты задачи 5 —
в [hw02/VARIANTS.md](../hw02/VARIANTS.md).

Вариант 21: `BroadcastNotifier` рассылает уведомления всем участникам, а `ConsoleNotifier` выбирает
канал по цепочке правил. Для демо список клиентов с обязательным SMS пуст.

## Запуск

```shell
./mvnw -pl hw02OrderFlow test                      # все тесты
docker compose run --rm --build hw02orderflow      # app.Main
```
