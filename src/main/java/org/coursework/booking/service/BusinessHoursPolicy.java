package org.coursework.booking.service;

import org.coursework.booking.domain.BookingException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record BusinessHoursPolicy(int maximumHours) implements BookingPolicy {
    @Override public void validate(LocalDateTime start, LocalDateTime end) {
        if (!start.toLocalDate().equals(end.toLocalDate()) || start.getDayOfWeek().getValue() > 5
                || start.toLocalTime().isBefore(LocalTime.of(8, 0))
                || end.toLocalTime().isAfter(LocalTime.of(20, 0))) {
            throw new BookingException("Bookings must be on one weekday between 08:00 and 20:00");
        }
        if (Duration.between(start, end).compareTo(Duration.ofHours(maximumHours)) > 0) {
            throw new BookingException("Maximum duration is " + maximumHours + " hours");
        }
    }
}
