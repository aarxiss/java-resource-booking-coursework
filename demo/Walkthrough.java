import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

/** A visible demonstration harness. Every CLI output comes from a new JVM. */
public class Walkthrough {
    static JFrame frame;
    static JTextArea output;
    static JLabel title;
    static Path root, frames, db;
    static String java, jar;
    static int frameNumber;
    static StringBuilder transcript = new StringBuilder();
    static Robot robot;

    public static void main(String[] args) throws Exception {
        root = Path.of("").toAbsolutePath();
        java = Path.of(System.getProperty("java.home"),"bin","java.exe").toString();
        jar = root.resolve("target/resource-booking.jar").toString();
        frames = args.length == 0 ? root.resolve("demo/frames") : Path.of(args[0]);
        Files.createDirectories(frames);
        Files.createDirectories(root.resolve("report/screenshots"));
        db = root.resolve("demo/run-" + System.currentTimeMillis() + ".db");
        robot = new Robot();
        SwingUtilities.invokeAndWait(() -> {
            frame = new JFrame("Resource Booking - live CLI demonstration");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            JPanel panel = new JPanel(new BorderLayout(0,16));
            panel.setBackground(Color.WHITE);
            panel.setBorder(new EmptyBorder(24,28,24,28));
            title = new JLabel("Starting demonstration");
            title.setForeground(Color.BLACK);
            title.setFont(new Font("SansSerif",Font.BOLD,25));
            output = new JTextArea(); output.setEditable(false);
            output.setLineWrap(true); output.setWrapStyleWord(true);
            output.setForeground(Color.BLACK); output.setBackground(Color.WHITE);
            output.setFont(new Font("Consolas",Font.PLAIN,17));
            panel.add(title,BorderLayout.NORTH); panel.add(output,BorderLayout.CENTER);
            frame.setContentPane(panel); frame.setSize(1200,500);
            frame.setLocation(30,30); frame.setVisible(true);
        });
        Thread.sleep(800);
        String structure;
        try (var paths = Files.walk(root.resolve("src"))) {
            structure = paths.filter(Files::isRegularFile).map(root::relativize)
                .map(Path::toString).sorted().reduce("",(a,b)->a+b+"\n");
        }
        scene("01 Project structure", "Java 21 / Maven / SQLite / JUnit\n\n" + structure, "01-structure");
        String build = Files.readString(root.resolve("demo/build.log"));
        String summary = build.lines().filter(s->s.contains("Tests run:")||s.contains("BUILD SUCCESS")||s.contains("Building jar:")||s.contains("Total time:")).reduce("",(a,b)->a+b+"\n");
        scene("02 Build and automated tests", "$ mvn -B clean verify\n\n" + summary + "\nFull output: demo/build.log", "02-tests");
        String resources = run(0,"resources");
        String booking = run(0,"book","room-a","Olena","2026-12-08T10:00","2026-12-08T11:00","6");
        String id = booking.lines().filter(s->s.startsWith("CREATED ")).findFirst().orElseThrow().substring(8);
        scene("03 Resource list and successful booking", resources + "\n" + booking, "03-booking");
        scene("04 Conflict and capacity validation",run(2,"book","room-a","Taras","2026-12-08T10:30","2026-12-08T11:30","3")+"\n"+run(2,"book","lab-a","Iryna","2026-12-08T12:00","2026-12-08T13:00","9")+"\n"+run(2,"book","lab-a","Iryna","2026-12-08T12:00","2026-12-08T15:00","3"),"04-validation");
        scene("05 Adjacent interval and cancellation",run(0,"book","room-a","Taras","2026-12-08T11:00","2026-12-08T12:00","3")+"\n"+run(0,"cancel",id)+"\n"+run(0,"book","room-a","Iryna","2026-12-08T10:00","2026-12-08T11:00","4"),"05-cancellation");
        scene("06 Persistent state in a new JVM",run(0,"bookings"),"06-persistence");
        scene("07 Transactional audit",run(0,"audit")+"\nEvery command used the same SQLite file.\nRejected requests did not change the audit.\nExit code 0 = success; 2 = rejected request.","07-audit");
        Files.writeString(root.resolve("demo/scenarios.log"),transcript,StandardCharsets.UTF_8);
        Files.writeString(root.resolve("demo/database-path.txt"),root.relativize(db).toString());
        SwingUtilities.invokeAndWait(frame::dispose);
        System.out.println("Captured " + frameNumber + " frames in " + frames);
    }
    static String run(int expected, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(java,"-jar",jar,"--db",db.toString()));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String result = new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        int code = p.waitFor();
        String text = "$ " + String.join(" ",args) + "\n" + result + "[exit " + code + "]\n";
        transcript.append(text).append('\n');
        if(code != expected) throw new IllegalStateException(text);
        return text;
    }
    static void scene(String heading, String text, String name) throws Exception {
        SwingUtilities.invokeAndWait(()-> {title.setText(heading);output.setText(text);});
        Thread.sleep(400);
        // Capture the visible application window, not a synthetic terminal image.
        for(int i=0;i<35;i++) {
            Rectangle bounds = frame.getBounds();
            BufferedImage shot = robot.createScreenCapture(bounds);
            ImageIO.write(shot,"png",frames.resolve(String.format("frame-%05d.png",frameNumber++)).toFile());
            if(i==10) ImageIO.write(shot,"png",root.resolve("report/screenshots/"+name+".png").toFile());
            Thread.sleep(200);
        }
    }
}
