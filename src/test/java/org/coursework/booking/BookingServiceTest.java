package org.coursework.booking;

import org.coursework.booking.domain.*;
import org.coursework.booking.repository.SqliteBookingRepository;
import org.coursework.booking.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {
    @TempDir Path directory;
    Path db;
    BookingService service;
    @BeforeEach void setup() {
        db = directory.resolve("test.db");
        service = new BookingService(new SqliteBookingRepository(db));
    }
    Booking book(String resource, String start, String end, int attendees) {
        return service.book(resource,"Student",LocalDateTime.parse(start),LocalDateTime.parse(end),attendees);
    }
    Booking standard() { return book("room-a","2026-12-07T10:00","2026-12-07T11:00",4); }

    @Test void persistsBookingAndAuditAcrossRepositoryInstances() {
        Booking booking = standard();
        BookingService reopened = new BookingService(new SqliteBookingRepository(db));
        assertEquals(booking,reopened.bookings().getFirst());
        assertEquals("CREATED",reopened.audit().getFirst().action());
        assertEquals(booking.id(),reopened.audit().getFirst().bookingId());
    }
    @ParameterizedTest
    @CsvSource({"09:30,10:30","10:30,11:30","10:00,11:00","09:00,12:00","10:15,10:45"})
    void rejectsEveryOverlapShape(String start, String end) {
        standard();
        assertThrows(BookingException.class,() -> book("room-a","2026-12-07T"+start,"2026-12-07T"+end,2));
        assertEquals(1,service.bookings().size());
        assertEquals(1,service.audit().size());
    }
    @Test void acceptsAdjacentIntervalsOnBothSides() {
        standard();
        book("room-a","2026-12-07T09:00","2026-12-07T10:00",2);
        book("room-a","2026-12-07T11:00","2026-12-07T12:00",2);
        assertEquals(3,service.bookings().size());
    }
    @Test void acceptsSameIntervalForAnotherResource() {
        standard(); book("lab-a","2026-12-07T10:00","2026-12-07T11:00",4);
        assertEquals(2,service.bookings().size());
    }
    @Test void cancelReleasesResourceAndPreservesHistory() {
        Booking original = standard(); service.cancel(original.id()); standard();
        assertEquals(2,service.bookings().size());
        assertEquals(1,service.bookings().stream().filter(b -> b.status()==Booking.Status.CANCELLED).count());
        assertEquals(3,service.audit().size());
        assertEquals("CANCELLED",service.audit().get(1).action());
    }
    @Test void rejectsRepeatedAndMissingCancellationWithoutAudit() {
        Booking original = standard(); service.cancel(original.id());
        assertThrows(BookingException.class,() -> service.cancel(original.id()));
        assertThrows(BookingException.class,() -> service.cancel("missing"));
        assertEquals(2,service.audit().size());
    }
    @ParameterizedTest
    @CsvSource({"0","-1","9"})
    void rejectsInvalidCapacity(int attendees) {
        assertThrows(BookingException.class,() -> book("room-a","2026-12-07T10:00","2026-12-07T11:00",attendees));
        assertTrue(service.audit().isEmpty());
    }
    @ParameterizedTest
    @CsvSource({"2026-12-07T10:00,2026-12-07T10:00","2026-12-07T11:00,2026-12-07T10:00","2026-12-07T07:59,2026-12-07T09:00","2026-12-07T19:00,2026-12-07T20:01","2026-12-12T10:00,2026-12-12T11:00","2026-12-07T19:00,2026-12-08T09:00","2026-12-07T10:00,2026-12-07T14:01","2026-12-07T10:00:01,2026-12-07T11:00"})
    void rejectsInvalidTimeRanges(String start, String end) {
        assertThrows(BookingException.class,() -> book("room-a",start,end,2));
        assertTrue(service.bookings().isEmpty());
    }
    @Test void selectsDurationStrategyByResourceType() {
        book("room-a","2026-12-07T08:00","2026-12-07T12:00",8);
        book("lab-a","2026-12-07T08:00","2026-12-07T10:00",4);
        assertThrows(BookingException.class,() -> book("lab-a","2026-12-07T10:00","2026-12-07T12:01",1));
    }
    @Test void acceptsClosingBoundary() {
        book("room-a","2026-12-07T16:00","2026-12-07T20:00",8);
        assertEquals(1,service.bookings().size());
    }
    @Test void rejectsFractionalSeconds() {
        assertThrows(BookingException.class,() -> book("room-a","2026-12-07T10:00:00.000000001","2026-12-07T11:00",2));
    }
    @Test void rejectsYearsOutsideFixedWidthStorageRange() {
        assertThrows(BookingException.class,() -> book("room-a","0000-01-03T10:00","0000-01-03T11:00",2));
        assertThrows(BookingException.class,() -> book("room-a","+10000-01-03T10:00","+10000-01-03T11:00",2));
    }
    @Test void validatesOwnerAndResource() {
        var start = LocalDateTime.parse("2026-12-07T10:00");
        for (String owner : new String[]{null," ","a".repeat(81),"bad\nowner"}) {
            assertThrows(BookingException.class,() -> service.book("room-a",owner,start,start.plusHours(1),2));
        }
        assertThrows(BookingException.class,() -> service.book("missing","Student",start,start.plusHours(1),2));
        assertThrows(BookingException.class,() -> service.book("room-a","Student",null,start,2));
    }
    @Test void auditFailureRollsBackInsert() throws Exception {
        try (var c = DriverManager.getConnection("jdbc:sqlite:"+db); var s = c.createStatement()) {
            s.execute("CREATE TRIGGER reject_audit BEFORE INSERT ON audit BEGIN SELECT RAISE(ABORT,'audit unavailable'); END");
        }
        assertThrows(BookingException.class,this::standard);
        assertTrue(service.bookings().isEmpty());
        assertTrue(service.audit().isEmpty());
    }
    @Test void auditFailureRollsBackCancellation() throws Exception {
        Booking b = standard();
        try (var c = DriverManager.getConnection("jdbc:sqlite:"+db); var s = c.createStatement()) {
            s.execute("CREATE TRIGGER reject_audit BEFORE INSERT ON audit BEGIN SELECT RAISE(ABORT,'audit unavailable'); END");
        }
        assertThrows(BookingException.class,() -> service.cancel(b.id()));
        assertEquals(Booking.Status.ACTIVE,service.bookings().getFirst().status());
        assertEquals(1,service.audit().size());
    }
    @Test void concurrentRequestsCannotDoubleBook() throws Exception {
        BookingService other = new BookingService(new SqliteBookingRepository(db));
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> first = () -> attempt(service,start);
            Callable<Boolean> second = () -> attempt(other,start);
            Future<Boolean> a = pool.submit(first), b = pool.submit(second);
            start.countDown();
            assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
        }
        assertEquals(1,service.bookings().size()); assertEquals(1,service.audit().size());
    }
    private boolean attempt(BookingService target, CountDownLatch start) throws Exception {
        start.await();
        try {
            target.book("room-a","Student",LocalDateTime.parse("2026-12-07T10:00"),LocalDateTime.parse("2026-12-07T11:00"),2);
            return true;
        } catch (BookingException e) {
            assertTrue(e.getMessage().contains("already booked"),e.getMessage()); return false;
        }
    }
}
