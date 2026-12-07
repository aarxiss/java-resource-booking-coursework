package org.coursework.booking.service;

import java.time.LocalDateTime;

/** Strategy for a resource-specific reservation restriction. */
@FunctionalInterface
public interface BookingPolicy {
    void validate(LocalDateTime start, LocalDateTime end);
}
