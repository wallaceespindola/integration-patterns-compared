package io.github.wallaceespindola.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import org.junit.jupiter.api.Test;

class IdempotentConsumerTest {

    private static final OutboxMessage ORDER_PLACED =
            new OutboxMessage("msg-1", "order-42", "OrderPlaced", "{\"orderId\":\"order-42\"}");

    private static void createShipment(Connection connection, OutboxMessage message) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO shipments (order_id, status) VALUES (?, 'PENDING')")) {
            insert.setString(1, message.aggregateId());
            insert.executeUpdate();
        }
    }

    @Test
    void duplicateDeliveryIsSkipped() throws Exception {
        try (Connection db = Db.fresh()) {
            IdempotentConsumer consumer =
                    new IdempotentConsumer(db, IdempotentConsumerTest::createShipment, Clock.systemUTC());

            assertTrue(consumer.consume(ORDER_PLACED));
            assertFalse(consumer.consume(ORDER_PLACED));
            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM shipments"));
        }
    }

    @Test
    void failedHandlerDoesNotMarkMessageProcessed() throws Exception {
        try (Connection db = Db.fresh()) {
            IdempotentConsumer failing = new IdempotentConsumer(db, (connection, message) -> {
                throw new SQLException("downstream constraint");
            }, Clock.systemUTC());

            assertThrows(SQLException.class, () -> failing.consume(ORDER_PLACED));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM processed_messages"));
        }
    }

    @Test
    void runtimeFailureInHandlerRollsBackTheDedupeRow() throws Exception {
        try (Connection db = Db.fresh()) {
            IdempotentConsumer failing = new IdempotentConsumer(db, (connection, message) -> {
                throw new IllegalStateException("bug in handler");
            }, Clock.systemUTC());

            assertThrows(IllegalStateException.class, () -> failing.consume(ORDER_PLACED));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM processed_messages"));
        }
    }
}
