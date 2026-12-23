package ru.csu.iit.master2026.oot.hw02legacy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Напоминания о возврате вещей, взятых напрокат. Планировщик запускает {@link #run()} раз в день.
 *
 * <p>Для каждой невозвращённой вещи, по сроку возврата {@code due} и сегодняшней дате:
 * <ul>
 *   <li>срок завтра — письмо {@code Завтра последний день: верните «Палатка» до 15.12.2026.};</li>
 *   <li>срок сегодня — {@code Сегодня последний день: верните «Палатка».};</li>
 *   <li>просрочка N дней — штраф N × дневной штраф, но не больше залога:
 *       {@code Просрочка 3 дн. по «Палатка»: штраф 450.00 руб.}; если штраф дошёл до залога, в конце
 *       добавляется {@code  Залог удержан полностью.};</li>
 *   <li>до срока больше дня — письма нет.</li>
 * </ul>
 * Письмо уходит на {@code email} вещи. Возвращает, сколько писем отправлено.
 * Если отправка упала, исключение летит дальше: остальные письма в этот запуск не уходят.
 */
public class ReturnReminder {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final Clock clock;
    private final RentalSource rentals;
    private final Mailer mailer;

    public ReturnReminder() {
        this(Clock.systemDefaultZone(), () -> RentalDatabase.getInstance().findActive(),
                new SmtpMailer("smtp.rental.example", 25)::send);
    }

    public ReturnReminder(Clock clock, RentalSource rentals, Mailer mailer) {
        this.clock = clock;
        this.rentals = rentals;
        this.mailer = mailer;
    }

    public int run() {
        LocalDate today = LocalDate.now(clock);
        int sent = 0;
        for (Rental rental : rentals.findActive()) {
            long overdue = ChronoUnit.DAYS.between(rental.due(), today);
            String text;
            if (overdue == -1) {
                text = "Завтра последний день: верните «" + rental.item() + "» до " + rental.due().format(DATE) + ".";
            } else if (overdue == 0) {
                text = "Сегодня последний день: верните «" + rental.item() + "».";
            } else if (overdue > 0) {
                long fine = Math.min(rental.dailyFineKopecks() * overdue, rental.depositKopecks());
                text = "Просрочка " + overdue + " дн. по «" + rental.item() + "»: штраф "
                        + "%d.%02d руб.".formatted(fine / 100, fine % 100);
                if (fine == rental.depositKopecks()) {
                    text += " Залог удержан полностью.";
                }
            } else {
                continue;
            }
            mailer.send(rental.email(), text);
            sent++;
        }
        return sent;
    }
}
