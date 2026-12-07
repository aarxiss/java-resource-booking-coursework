package org.coursework.booking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    @TempDir Path directory;
    private Result run(String... command) {
        var args = new ArrayList<>(List.of("--db",directory.resolve("cli.db").toString()));
        args.addAll(List.of(command));
        var out = new ByteArrayOutputStream(); var err = new ByteArrayOutputStream();
        int status = Main.run(args.toArray(String[]::new),new PrintStream(out),new PrintStream(err));
        return new Result(status,out.toString(),err.toString());
    }
    private record Result(int status, String output, String error) { }
    @Test void cliCreatesListsCancelsAndAudits() {
        Result created = run("book","room-a","Student","2026-12-07T10:00","2026-12-07T11:00","2");
        assertEquals(0,created.status());
        String id = created.output().lines().findFirst().orElseThrow().substring("CREATED ".length());
        assertTrue(run("bookings").output().contains("ACTIVE"));
        assertEquals(0,run("cancel",id).status());
        assertTrue(run("bookings").output().contains("CANCELLED"));
        assertTrue(run("audit").output().contains("CREATED"));
        assertTrue(run("audit").output().contains("CANCELLED"));
    }
    @Test void malformedDateReturnsReadableError() {
        Result result = run("book","room-a","Student","tomorrow","2026-12-07T11:00","2");
        assertEquals(2,result.status()); assertTrue(result.error().contains("Invalid date/time"));
    }
    @Test void malformedNumberReturnsReadableError() {
        Result result = run("book","room-a","Student","2026-12-07T10:00","2026-12-07T11:00","two");
        assertEquals(2,result.status()); assertTrue(result.error().contains("integer"));
    }
    @Test void unknownCommandAndMissingArgumentsFail() {
        assertEquals(2,run("unknown").status());
        assertEquals(2,run("book").status());
        assertEquals(2,run("resources","extra").status());
    }
    @Test void helpAndResourceListingSucceed() {
        assertEquals(0,run("help").status());
        Result result = run("resources");
        assertEquals(0,result.status()); assertTrue(result.output().contains("capacity=8"));
    }
}
