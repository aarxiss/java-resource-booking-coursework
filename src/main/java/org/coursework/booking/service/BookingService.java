package org.coursework.booking.service;

import org.coursework.booking.domain.*;
import org.coursework.booking.repository.BookingRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class BookingService {
    private final BookingRepository repository;
    public BookingService(BookingRepository repository) { this.repository = repository; }
    public List<Resource> resources() { return repository.resources(); }
    public List<Booking> bookings() { return repository.bookings(); }
    public List<AuditEvent> audit() { return repository.audit(); }

    public Booking book(String resourceId, String owner, LocalDateTime start, LocalDateTime end, int attendees) {
        Resource resource = repository.resources().stream().filter(r -> r.id().equals(resourceId)).findFirst()
                .orElseThrow(() -> new BookingException("Unknown resource: " + resourceId));
        if (owner == null || owner.isBlank() || owner.strip().length() > 80
                || owner.codePoints().anyMatch(Character::isISOControl)) {
            throw new BookingException("Owner must contain 1 to 80 printable characters");
        }
        if (attendees < 1 || attendees > resource.capacity()) {
            throw new BookingException("Attendees must be between 1 and " + resource.capacity());
        }
        if (start == null || end == null || !start.isBefore(end)) {
            throw new BookingException("Start must be before end");
        }
        if (start.getYear() < 1 || end.getYear() > 9999) {
            throw new BookingException("Year must be between 1 and 9999");
        }
        if (start.getSecond() != 0 || end.getSecond() != 0 || start.getNano() != 0 || end.getNano() != 0) {
            throw new BookingException("Booking times must use whole minutes");
        }
        PolicyFactory.forKind(resource.kind()).validate(start, end);
        Booking booking = new Booking(UUID.randomUUID().toString(), resourceId, owner.strip(), start, end,
                attendees, Booking.Status.ACTIVE);
        repository.reserve(booking);
        return booking;
    }
    public void cancel(String id) {
        if (id == null || id.isBlank()) throw new BookingException("Booking id is required");
        repository.cancel(id);
    }
}
