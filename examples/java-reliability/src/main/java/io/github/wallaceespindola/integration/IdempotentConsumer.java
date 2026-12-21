package io.github.wallaceespindola.integration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;
import java.time.Clock;

/**
 * Records the message ID and applies the side effect in the same local transaction.
 * A redelivered message hits the primary key on processed_messages and is skipped.
 */
public final class IdempotentConsumer {

    /** The business side effect, run on the consumer's own connection and transaction. */
    @FunctionalInterface
    public interface Handler {
        void handle(Connection connection, OutboxMessage message) throws SQLException;
    }

    private final Connection connection;
    private final Handler handler;
    private final Clock clock;

    public IdempotentConsumer(Connection connection, Handler handler, Clock clock) {
        this.connection = connection;
        this.handler = handler;
        this.clock = clock;
    }

    /** Returns true if the message was processed now, false if it was a duplicate. */
    public boolean consume(OutboxMessage message) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            if (!recordFirstDelivery(message.id())) {
                connection.rollback();
                return false;
            }
            handler.handle(connection, message);
            connection.commit();
            return true;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private boolean recordFirstDelivery(String messageId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO processed_messages (message_id, processed_at) VALUES (?, ?)")) {
            insert.setString(1, messageId);
            insert.setTimestamp(2, Timestamp.from(clock.instant()));
            insert.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException duplicate) {
            return false;
        }
    }
}
