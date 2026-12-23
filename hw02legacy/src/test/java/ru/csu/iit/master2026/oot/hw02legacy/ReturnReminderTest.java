package ru.csu.iit.master2026.oot.hw02legacy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@FixedClock("2026-12-10T00:15:00+05:00")
class ReturnReminderTest {

    private static final String EMAIL = "anna@example.org";

    @Test
    void sendsOneReminderForRentalDueTomorrow(Clock clock) {
        RentalSource rentals = () -> List.of(rentalDue(11));
        MailerSpy mailer = new MailerSpy();

        assertThat(new ReturnReminder(clock, rentals, mailer).run()).isEqualTo(1);
        assertThat(mailer.messages).containsExactly(
                new Message(EMAIL, "Завтра последний день: верните «Палатка» до 11.12.2026."));
    }

    @Test
    void remindsOnDueDateAndLimitsLateFines(Clock clock) {
        RentalSource rentals = () -> List.of(rentalDue(10), rentalDue(7), rentalDue(6), rentalDue(12));
        MailerSpy mailer = new MailerSpy();

        assertThat(new ReturnReminder(clock, rentals, mailer).run()).isEqualTo(3);
        assertThat(mailer.messages).containsExactly(
                new Message(EMAIL, "Сегодня последний день: верните «Палатка»."),
                new Message(EMAIL, "Просрочка 3 дн. по «Палатка»: штраф 450.00 руб."),
                new Message(EMAIL, "Просрочка 4 дн. по «Палатка»: штраф 500.00 руб. Залог удержан полностью."));
    }

    @Test
    void stopsOnMailFailure(Clock clock) {
        RentalSource rentals = () -> List.of(rentalDue(10), rentalDue(11));
        Mailer mailer = mock(Mailer.class);
        IllegalStateException failure = new IllegalStateException("Отправка недоступна");
        String firstMessage = "Сегодня последний день: верните «Палатка».";
        doThrow(failure).when(mailer).send(EMAIL, firstMessage);

        assertThatThrownBy(() -> new ReturnReminder(clock, rentals, mailer).run()).isSameAs(failure);
        verify(mailer).send(EMAIL, firstMessage);
        verifyNoMoreInteractions(mailer);
    }

    @Test
    @FixedClock("2026-12-12T08:30:00+03:00")
    void usesMethodClockBeforeClassClock(Clock clock) {
        assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-12T05:30:00Z"));
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.ofHours(3));
    }

    @Test
    void reportsMissingFixedClockAnnotation() {
        FixedClockExtension extension = new FixedClockExtension();
        ExtensionContext context = mock(ExtensionContext.class);
        ParameterContext parameter = mock(ParameterContext.class);

        assertThatThrownBy(() -> extension.resolveParameter(parameter, context))
                .isInstanceOf(ParameterResolutionException.class)
                .hasMessageContaining("@FixedClock");
    }

    private static Rental rentalDue(int day) {
        return new Rental("Палатка", EMAIL, LocalDate.of(2026, 12, day), 15_000, 50_000);
    }

    private record Message(String to, String text) {
    }

    private static final class MailerSpy implements Mailer {
        private final List<Message> messages = new ArrayList<>();

        @Override
        public void send(String to, String text) {
            messages.add(new Message(to, text));
        }
    }
}
