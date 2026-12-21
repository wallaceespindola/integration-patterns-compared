package io.github.wallaceespindola.integration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import java.util.regex.Pattern;

/** Writes the order and its OrderPlaced event in one local transaction: no dual write. */
public final class OrderService {

    /** Letters, digits and dashes only: the ID goes into the JSON payload without a JSON library. */
    private static final Pattern CUSTOMER_ID = Pattern.compile("[A-Za-z0-9-]{1,36}");

    private final Connection connection;
    private final Clock clock;

    public OrderService(Connection connection, Clock clock) {
        this.connection = connection;
        this.clock = clock;
    }

    public String placeOrder(String customerId, long totalCents) throws SQLException {
        if (customerId == null || !CUSTOMER_ID.matcher(customerId).matches()) {
            throw new IllegalArgumentException("customerId must be 1-36 letters, digits or dashes");
        }
        String orderId = UUID.randomUUID().toString();
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            insertOrder(orderId, customerId, totalCents);
            insertOutboxRow(orderId, "OrderPlaced", """
                    {"orderId":"%s","customerId":"%s","totalCents":%d}"""
                    .formatted(orderId, customerId, totalCents));
            connection.commit();
            return orderId;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private void insertOrder(String orderId, String customerId, long totalCents) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO orders (id, customer_id, total_cents) VALUES (?, ?, ?)")) {
            insert.setString(1, orderId);
            insert.setString(2, customerId);
            insert.setLong(3, totalCents);
            insert.executeUpdate();
        }
    }

    private void insertOutboxRow(String orderId, String eventType, String payload) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO outbox (id, aggregate_id, event_type, payload, created_at)
                VALUES (?, ?, ?, ?, ?)""")) {
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, orderId);
            insert.setString(3, eventType);
            insert.setString(4, payload);
            insert.setTimestamp(5, Timestamp.from(clock.instant()));
            insert.executeUpdate();
        }
    }
}
