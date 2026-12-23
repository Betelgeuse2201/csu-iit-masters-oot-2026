# hw02legacy. ДЗ2, задача 6

`ReturnReminder` принимает `Clock`, `RentalSource` и `Mailer`. Конструктор без параметров использует системные
часы, `RentalDatabase` и `SmtpMailer`. Правила напоминаний описаны в javadoc класса.
Условие — в [hw02/README.md](../hw02/README.md).

## Запуск

```shell
./mvnw -pl hw02legacy test
```

`ReturnReminderTest` проверяет письма и суммы штрафов без базы и сети. `@FixedClock` передаёт тесту
фиксированные часы с указанным смещением.
