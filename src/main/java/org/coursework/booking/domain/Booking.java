package org.coursework.booking.domain;

import java.time.LocalDateTime;

public record Booking(String id, String resourceId, String owner,
                      LocalDateTime start, LocalDateTime end, int attendees, Status status) {
    public enum Status { ACTIVE, CANCELLED }
}
