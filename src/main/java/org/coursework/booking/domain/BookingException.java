package org.coursework.booking.domain;

public final class BookingException extends RuntimeException {
    public BookingException(String message) { super(message); }
    public BookingException(String message, Throwable cause) { super(message, cause); }
}
