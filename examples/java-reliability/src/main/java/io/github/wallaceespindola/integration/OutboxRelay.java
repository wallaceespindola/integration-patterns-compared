package io.github.wallaceespindola.integration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Polls unpublished outbox rows in creation order and hands them to the broker.
 * A crash between publish and markPublished re-sends the row on the next run: delivery is at-least-once,
 * so consumers must be idempotent. In production, CDC (Debezium outbox router) can replace this poller.
 */
public final class OutboxRelay {

    /** The broker side, for example a Kafka producer send that waits for the ack. */
    @FunctionalInterface
    public interface Publisher {
        void publish(OutboxMessage message) throws Exception;
    }

    private final Connection connection;
    private final Publisher publisher;
    private final Clock clock;

    public OutboxRelay(Connection connection, Publisher publisher, Clock clock) {
        this.connection = connection;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Publishes up to batchSize rows and returns how many went out; stops at the first failure to keep order. */
    public int relay(int batchSize) throws SQLException {
        int published = 0;
        for (OutboxMessage message : pending(batchSize)) {
            try {
                publisher.publish(message);
            } catch (Exception e) {
                return published;
            }
            markPublished(message.id());
            published++;
        }
        return published;
    }

    private List<OutboxMessage> pending(int batchSize) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("""
                SELECT id, aggregate_id, event_type, payload FROM outbox
                WHERE published_at IS NULL ORDER BY created_at, id LIMIT ?""")) {
            select.setInt(1, batchSize);
            try (ResultSet rows = select.executeQuery()) {
                List<OutboxMessage> messages = new ArrayList<>();
                while (rows.next()) {
                    messages.add(new OutboxMessage(rows.getString(1), rows.getString(2), rows.getString(3),
                            rows.getString(4)));
                }
                return messages;
            }
        }
    }

    private void markPublished(String id) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE outbox SET published_at = ? WHERE id = ?")) {
            update.setTimestamp(1, Timestamp.from(clock.instant()));
            update.setString(2, id);
            update.executeUpdate();
        }
    }
}
