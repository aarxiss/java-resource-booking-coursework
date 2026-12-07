package org.coursework.booking;

import org.coursework.booking.domain.Booking;
import org.coursework.booking.domain.BookingException;
import org.coursework.booking.repository.SqliteBookingRepository;
import org.coursework.booking.service.BookingService;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;

public final class Main {
    private Main() { }
    public static void main(String[] args) { System.exit(run(args,System.out,System.err)); }
    public static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            Path db = Path.of("booking.db");
            if (args.length > 0 && args[0].equals("--db")) {
                if (args.length < 3) throw new BookingException("Use --db <path> <command>");
                db = Path.of(args[1]); args = Arrays.copyOfRange(args,2,args.length);
            }
            if (args.length == 0 || args[0].equals("help")) {
                out.println("Resource Booking | local campus time | weekdays 08:00-20:00");
                out.println("Usage: java -jar resource-booking.jar [--db <path>] <command>");
                out.println("resources | bookings | audit | cancel <bookingId>");
                out.println("book <resourceId> <owner> <start YYYY-MM-DDTHH:mm> <end> <attendees>");
                return 0;
            }
            BookingService service = new BookingService(new SqliteBookingRepository(db));
            switch (args[0]) {
                case "resources" -> { count(args,1); service.resources().forEach(r -> out.printf("%s | %s | capacity=%d | %s%n",r.id(),r.name(),r.capacity(),r.kind())); }
                case "book" -> {
                    count(args,6);
                    Booking b = service.book(args[1],args[2],LocalDateTime.parse(args[3]),LocalDateTime.parse(args[4]),Integer.parseInt(args[5]));
                    out.println("CREATED " + b.id()); print(out,b);
                }
                case "cancel" -> { count(args,2); service.cancel(args[1]); out.println("CANCELLED " + args[1]); }
                case "bookings" -> { count(args,1); var bookings = service.bookings(); out.println("BOOKINGS " + bookings.size()); bookings.forEach(b -> print(out,b)); }
                case "audit" -> { count(args,1); service.audit().forEach(e -> out.printf("%d | %s | %s | %s%n",e.sequence(),e.timestamp(),e.action(),e.bookingId())); }
                default -> throw new BookingException("Unknown command: " + args[0] + ". Use help.");
            }
            return 0;
        } catch (DateTimeParseException e) {
            err.println("ERROR: Invalid date/time. Use YYYY-MM-DDTHH:mm"); return 2;
        } catch (NumberFormatException e) {
            err.println("ERROR: Attendees must be an integer"); return 2;
        } catch (BookingException | IllegalArgumentException e) {
            err.println("ERROR: " + e.getMessage()); return 2;
        }
    }
    private static void count(String[] args, int expected) {
        if (args.length != expected) throw new BookingException("Wrong argument count. Use help.");
    }
    private static void print(PrintStream out, Booking b) {
        out.printf("%s | %s | %s | %s -> %s | people=%d | %s%n",b.id(),b.resourceId(),b.owner(),b.start(),b.end(),b.attendees(),b.status());
    }
}
