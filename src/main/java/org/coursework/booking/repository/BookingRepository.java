package org.coursework.booking.repository;

import org.coursework.booking.domain.*;
import java.util.List;

public interface BookingRepository {
    List<Resource> resources();
    List<Booking> bookings();
    List<AuditEvent> audit();
    /** Atomically checks overlap, saves booking and adds its audit event. */
    void reserve(Booking booking);
    /** Only ACTIVE -> CANCELLED is allowed; transition and audit are atomic. */
    void cancel(String id);
}
