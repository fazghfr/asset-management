import java.sql.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** One-time local data update; run after Flyway V5. See README. */
class UpdateLocalAccounts {
    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !args[0].equals("jdbc:mysql://127.0.0.1:3306/asset_lending"))
            throw new IllegalArgumentException("Supply the local asset_lending JDBC URL explicitly.");
        var env = System.getenv();
        try (var connection = DriverManager.getConnection(args[0], env.getOrDefault("DB_USERNAME", "root"), env.getOrDefault("DB_PASSWORD", ""))) {
            connection.setAutoCommit(false);
            try {
                var encoder = new BCryptPasswordEncoder(12);
                for (var row : new String[][] {
                    {"admin", "admin@example.com", "Admin", "Account", "ADMIN"},
                    {"user", "user@example.com", "User", "Account", "USER"},
                    {"Akun testing", "user1@example.com", "Akun", "Testing", "USER"}
                }) {
                    long id;
                    try (var query = connection.prepareStatement("SELECT u.id, r.name FROM users u JOIN roles r ON r.id=u.role_id WHERE u.username IN (?, ?) FOR UPDATE")) {
                        query.setString(1, row[0]); query.setString(2, row[1]);
                        try (var result = query.executeQuery()) {
                            if (!result.next()) throw new IllegalStateException("Expected local account is missing: " + row[0]);
                            id = result.getLong(1);
                            if (!row[4].equals(result.getString(2)) || result.next())
                                throw new IllegalStateException("Account mapping conflicts: " + row[0]);
                        }
                    }
                    try (var update = connection.prepareStatement("UPDATE users SET username=?, first_name=?, last_name=?, password_hash=? WHERE id=?")) {
                        update.setString(1, row[1]); update.setString(2, row[2]); update.setString(3, row[3]);
                        update.setString(4, encoder.encode("passwordtest")); update.setLong(5, id);
                        if (update.executeUpdate() != 1) throw new IllegalStateException("Account update failed");
                    }
                }
                connection.commit();
                System.out.println("Updated the three local accounts; IDs, roles, and history preserved.");
            } catch (Exception failure) {
                connection.rollback();
                throw failure;
            }
        }
    }
}
