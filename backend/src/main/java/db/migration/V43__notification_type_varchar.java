package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

/** Legacy MySQL ENUM rejects new notification types (Office); VARCHAR keeps every existing value. */
public class V43__notification_type_varchar extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        if (!"MySQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName())) {
            return;
        }
        // A fresh installation has no notifications table until Hibernate runs.
        try (var query = connection.prepareStatement("""
                SELECT COLUMN_TYPE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notifications' AND COLUMN_NAME = 'type'
                """); var columns = query.executeQuery()) {
            if (!columns.next() || !columns.getString(1).toLowerCase(Locale.ROOT).startsWith("enum(")) {
                return;
            }
        }
        try (var statement = connection.createStatement()) {
            statement.execute("ALTER TABLE notifications MODIFY COLUMN type VARCHAR(64) NOT NULL");
        }
    }
}
