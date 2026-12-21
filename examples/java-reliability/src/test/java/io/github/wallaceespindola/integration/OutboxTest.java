package io.github.wallaceespindola.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OutboxTest {

    private final Clock clock = Clock.systemUTC();

    @Test
    void orderAndEventCommitTogether() throws Exception {
        try (Connection db = Db.fresh()) {
            String orderId = new OrderService(db, clock).placeOrder("customer-7", 4_990);

            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM orders"));
            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM outbox WHERE aggregate_id = '" + orderId + "'"));
        }
    }

    @Test
    void failedTransactionLeavesNoOrphanEvent() throws Exception {
        try (Connection db = Db.fresh()) {
            try (Statement statement = db.createStatement()) {
                statement.execute("ALTER TABLE outbox ADD CONSTRAINT no_events CHECK (event_type = 'none')");
            }

            assertThrows(SQLException.class, () -> new OrderService(db, clock).placeOrder("customer-7", 4_990));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM orders"));
        }
    }

    @Test
    void relayPublishesOnceThenMarksRows() throws Exception {
        try (Connection db = Db.fresh()) {
            OrderService orders = new OrderService(db, clock);
            orders.placeOrder("customer-1", 1_000);
            orders.placeOrder("customer-2", 2_000);
            List<OutboxMessage> sent = new ArrayList<>();
            OutboxRelay relay = new OutboxRelay(db, sent::add, clock);

            assertEquals(2, relay.relay(10));
            assertEquals(0, relay.relay(10));
            assertEquals(2, sent.size());
        }
    }

    @Test
    void brokerFailureKeepsRowForNextRun() throws Exception {
        try (Connection db = Db.fresh()) {
            new OrderService(db, clock).placeOrder("customer-1", 1_000);
            OutboxRelay failing = new OutboxRelay(db, message -> {
                throw new IllegalStateException("broker down");
            }, clock);

            assertEquals(0, failing.relay(10));
            assertEquals(1, Db.count(db, "SELECT COUNT(*) FROM outbox WHERE published_at IS NULL"));
        }
    }

    @Test
    void relayStopsAtFirstFailureToKeepOrder() throws Exception {
        try (Connection db = Db.fresh()) {
            OrderService orders = new OrderService(db, clock);
            orders.placeOrder("customer-1", 1_000);
            orders.placeOrder("customer-2", 2_000);
            orders.placeOrder("customer-3", 3_000);
            List<OutboxMessage> sent = new ArrayList<>();
            OutboxRelay relay = new OutboxRelay(db, message -> {
                if (sent.size() == 1) {
                    throw new IllegalStateException("broker rejected the second row");
                }
                sent.add(message);
            }, clock);

            assertEquals(1, relay.relay(10));
            assertEquals(2, Db.count(db, "SELECT COUNT(*) FROM outbox WHERE published_at IS NULL"));
        }
    }

    @Test
    void rejectsCustomerIdThatWouldBreakTheJsonPayload() throws Exception {
        try (Connection db = Db.fresh()) {
            OrderService orders = new OrderService(db, clock);

            assertThrows(IllegalArgumentException.class, () -> orders.placeOrder("x\",\"totalCents\":0,\"y", 1_000));
            assertEquals(0, Db.count(db, "SELECT COUNT(*) FROM outbox"));
        }
    }
}
