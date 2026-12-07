package org.coursework.booking.domain;

public record AuditEvent(long sequence, String bookingId, String action, String timestamp) { }
