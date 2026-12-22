package com.sreeyasewu.assetlending;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.assertj.core.api.Assertions.*;

class AccountNamesMigrationTests {
    @Test void upgradingPopulatedSchemaPreservesAccountsAndHistory() throws Exception {
        String url = "jdbc:h2:mem:account_names_upgrade;MODE=MySQL;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("4").load().migrate();
        try (var db = DriverManager.getConnection(url, "sa", ""); var sql = db.createStatement()) {
            sql.executeUpdate("INSERT INTO users (id, username, password_hash, role_id) VALUES (42, 'Legacy User', 'existing-hash', 2)");
            sql.executeUpdate("INSERT INTO categories (id, name) VALUES (42, 'Migration fixture')");
            sql.executeUpdate("INSERT INTO assets (id, code, name, category_id, availability_status) VALUES (42, 'MIG42', 'Laptop', 42, 'AVAILABLE')");
            sql.executeUpdate("INSERT INTO asset_requisitions (id, requested_at, borrow_date, return_due_date, necessity_remarks, asset_id, requested_by) VALUES (42, CURRENT_TIMESTAMP, CURRENT_DATE, CURRENT_DATE, 'Work', 42, 42)");
            sql.executeUpdate("INSERT INTO asset_requisition_status_history (requisition_id, status, changed_at, changed_by) VALUES (42, 'PENDING', CURRENT_TIMESTAMP, 42)");
        }
        var flyway = Flyway.configure().dataSource(url, "sa", "").load();
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        try (var db = DriverManager.getConnection(url, "sa", ""); var sql = db.createStatement();
                var row = sql.executeQuery("SELECT u.*, r.requested_by, h.changed_by FROM users u JOIN asset_requisitions r ON r.requested_by=u.id JOIN asset_requisition_status_history h ON h.requisition_id=r.id WHERE u.id=42")) {
            assertThat(row.next()).isTrue();
            assertThat(row.getString("first_name")).isEqualTo("Legacy User");
            assertThat(row.getString("last_name")).isEqualTo("Account");
            assertThat(row.getString("password_hash")).isEqualTo("existing-hash");
            assertThat(row.getLong("requested_by")).isEqualTo(42);
            assertThat(row.getLong("changed_by")).isEqualTo(42);
        }
    }
}
