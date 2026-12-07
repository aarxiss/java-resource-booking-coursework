package org.coursework.booking.repository;

import org.coursework.booking.domain.*;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class SqliteBookingRepository implements BookingRepository {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");
    private final String url;

    public SqliteBookingRepository(Path file) {
        url = "jdbc:sqlite:" + file.toAbsolutePath();
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS resources(id TEXT PRIMARY KEY,name TEXT NOT NULL,capacity INTEGER NOT NULL CHECK(capacity>0),kind TEXT NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS bookings(id TEXT PRIMARY KEY,resource_id TEXT NOT NULL REFERENCES resources(id),owner TEXT NOT NULL,start_at TEXT NOT NULL,end_at TEXT NOT NULL,attendees INTEGER NOT NULL CHECK(attendees>0),status TEXT NOT NULL CHECK(status IN ('ACTIVE','CANCELLED')),CHECK(start_at<end_at))");
            s.execute("CREATE INDEX IF NOT EXISTS booking_overlap ON bookings(resource_id,status,start_at,end_at)");
            s.execute("CREATE TABLE IF NOT EXISTS audit(sequence INTEGER PRIMARY KEY AUTOINCREMENT,booking_id TEXT NOT NULL REFERENCES bookings(id),action TEXT NOT NULL,created_at TEXT NOT NULL)");
            s.execute("INSERT OR IGNORE INTO resources VALUES('room-a','Meeting room A',8,'ROOM'),('lab-a','Engineering lab A',4,'LAB')");
        } catch (SQLException e) { throw storage(e); }
    }

    private Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000");
        } catch (SQLException e) { c.close(); throw e; }
        return c;
    }

    @Override public List<Resource> resources() {
        List<Resource> result = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM resources ORDER BY id")) {
            while (rs.next()) result.add(new Resource(rs.getString("id"),rs.getString("name"),rs.getInt("capacity"),Resource.Kind.valueOf(rs.getString("kind"))));
            return List.copyOf(result);
        } catch (SQLException e) { throw storage(e); }
    }

    @Override public List<Booking> bookings() {
        List<Booking> result = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM bookings ORDER BY start_at,id")) {
            while (rs.next()) result.add(new Booking(rs.getString("id"),rs.getString("resource_id"),rs.getString("owner"),LocalDateTime.parse(rs.getString("start_at")),LocalDateTime.parse(rs.getString("end_at")),rs.getInt("attendees"),Booking.Status.valueOf(rs.getString("status"))));
            return List.copyOf(result);
        } catch (SQLException e) { throw storage(e); }
    }

    @Override public List<AuditEvent> audit() {
        List<AuditEvent> result = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM audit ORDER BY sequence")) {
            while (rs.next()) result.add(new AuditEvent(rs.getLong("sequence"),rs.getString("booking_id"),rs.getString("action"),rs.getString("created_at")));
            return List.copyOf(result);
        } catch (SQLException e) { throw storage(e); }
    }

    @Override public void reserve(Booking b) {
        transaction(c -> {
            // BEGIN IMMEDIATE acquired the write lock before this check. A second writer waits,
            // then sees the committed row. Half-open intervals [start,end) allow adjacent bookings.
            try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM bookings WHERE resource_id=? AND status='ACTIVE' AND start_at<? AND end_at>? LIMIT 1")) {
                p.setString(1,b.resourceId()); p.setString(2,TIME.format(b.end())); p.setString(3,TIME.format(b.start()));
                try (ResultSet rs = p.executeQuery()) {
                    if (rs.next()) throw new BookingException("Resource is already booked for this interval");
                }
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO bookings VALUES(?,?,?,?,?,?,?)")) {
                p.setString(1,b.id()); p.setString(2,b.resourceId()); p.setString(3,b.owner());
                p.setString(4,TIME.format(b.start())); p.setString(5,TIME.format(b.end()));
                p.setInt(6,b.attendees()); p.setString(7,b.status().name()); p.executeUpdate();
            }
            event(c,b.id(),"CREATED");
        });
    }

    @Override public void cancel(String id) {
        transaction(c -> {
            try (PreparedStatement p = c.prepareStatement("UPDATE bookings SET status='CANCELLED' WHERE id=? AND status='ACTIVE'")) {
                p.setString(1,id);
                if (p.executeUpdate() != 1) throw new BookingException("Booking does not exist or is already cancelled");
            }
            event(c,id,"CANCELLED");
        });
    }

    private void event(Connection c, String id, String action) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("INSERT INTO audit(booking_id,action,created_at) VALUES(?,?,?)")) {
            p.setString(1,id); p.setString(2,action); p.setString(3,Instant.now().toString()); p.executeUpdate();
        }
    }

    @FunctionalInterface private interface Transaction { void run(Connection c) throws SQLException; }
    private void transaction(Transaction action) {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("BEGIN IMMEDIATE");
            try {
                action.run(c);
                s.execute("COMMIT");
            } catch (SQLException | RuntimeException e) {
                try { s.execute("ROLLBACK"); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch (SQLException e) { throw storage(e); }
    }
    private BookingException storage(SQLException e) {
        return new BookingException("Storage operation failed: " + e.getMessage(),e);
    }
}
