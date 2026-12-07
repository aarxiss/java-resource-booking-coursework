package org.coursework.booking.domain;

public record Resource(String id, String name, int capacity, Kind kind) {
    public enum Kind { ROOM, LAB }
}
