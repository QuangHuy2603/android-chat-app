import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.mindrot.jbcrypt.BCrypt;

/** QA-only offline tool, not compiled into Backend. Password is supplied on stdin, never logged. */
class QaDemoPasswordReset {
    private static final String URL = "jdbc:postgresql://127.0.0.1:55484/android_chat_qa";
    public static void main(String[] args) {
        try { run(args); }
        catch (Exception e) {
            System.err.println("QA_RESET_ABORTED " + e.getClass().getSimpleName() + "; no secret/SQL parameter dump");
            System.exit(1);
        }
    }
    private static void run(String[] args) throws Exception {
        if (args.length != 0) throw new IllegalArgumentException("No configurable targets accepted");
        String password = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)).readLine();
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length < 10 ||
            password.getBytes(StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException("Existing policy required");
        Path privateRoot = Path.of(System.getenv("LOCALAPPDATA"), "AndroidChatQA", "manual-demo-accounts");
        if (!Files.isRegularFile(privateRoot.resolve("password-change-pending.json")))
            throw new IllegalStateException("Private recovery journal must be persisted first");
        String dbPassword = Files.readString(Path.of(System.getenv("LOCALAPPDATA"), "Temp", "android-chat-qa-postgres", "postgres_password")).strip();
        try (Connection c = DriverManager.getConnection(URL, "postgres", dbPassword)) {
            c.setAutoCommit(false);
            try {
                try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT current_database()")) {
                    if (!r.next() || !"android_chat_qa".equals(r.getString(1))) throw new IllegalStateException("Wrong database");
                }
                int count = 0;
                try (PreparedStatement s = c.prepareStatement("SELECT id,username,email,status FROM users WHERE id BETWEEN 17 AND 26 ORDER BY id FOR UPDATE");
                     ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        int id = r.getInt("id");
                        String name = String.format(Locale.ROOT, "demo%02d", id - 16);
                        if (id != 17 + count || !name.equals(r.getString("username")) ||
                            !(name + "@example.invalid").equals(r.getString("email")) ||
                            !"ACTIVE".equals(r.getString("status"))) throw new IllegalStateException("Identity mismatch");
                        count++;
                    }
                }
                if (count != 10) throw new IllegalStateException("Exactly ten guarded accounts required");
                try (PreparedStatement s = c.prepareStatement("UPDATE users SET password_hash=? WHERE id=? AND username=? AND email=? AND status='ACTIVE'")) {
                    for (int id = 17; id <= 26; id++) {
                        String name = String.format(Locale.ROOT, "demo%02d", id - 16);
                        // Same Backend dependency/API/cost. Fresh salt per account, no plaintext in DB.
                        String encoded = BCrypt.hashpw(password, BCrypt.gensalt(12));
                        if (!BCrypt.checkpw(password, encoded)) throw new IllegalStateException("Encoder verification failed");
                        s.setString(1, encoded); s.setInt(2, id); s.setString(3, name); s.setString(4, name + "@example.invalid");
                        if (s.executeUpdate() != 1) throw new IllegalStateException("Unexpected affected rows");
                    }
                }
                c.commit();
                System.out.println("QA_PASSWORD_RESET_COMMITTED count=10 userIds=17..26 encoder=jBCrypt cost=12");
            } catch (Exception e) { c.rollback(); throw e; }
        }
    }
}
