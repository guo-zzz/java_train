import java.nio.CharBuffer;
import java.util.Arrays;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Interactive local helper for sql/demo.sql. Never accepts passwords via command-line arguments. */
public class DemoDigest {
    public static void main(String[] args) {
        var terminal = System.console();
        if (terminal == null) throw new IllegalStateException("Run from an interactive terminal");
        var value = terminal.readPassword("Temporary demo password (6-20 characters): ");
        if (value == null) return;
        try {
            if (value.length < 6 || value.length > 20) throw new IllegalArgumentException("Invalid length");
            terminal.printf("%s%n", new BCryptPasswordEncoder(10).encode(CharBuffer.wrap(value)));
        } finally {
            Arrays.fill(value, '\0');
        }
    }
}
