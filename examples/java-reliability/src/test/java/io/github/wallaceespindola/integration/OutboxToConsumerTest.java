package io.github.wallaceespindola.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** End to end: a relay crash re-sends the same outbox row, and the consumer applies it once. */
class OutboxToConsumerTest {

    private final Clock clock = Clock.systemUTC();

    @Test
    void reSentEventIsAppliedOnce() throws Exception {
        try (Connection orders = Db.fresh(); Connection shipping = Db.fresh()) {
            new OrderService(orders, clock).placeOrder("customer-7", 4_990);
            List<OutboxMessage> broker = new ArrayList<>();
            OutboxRelay relay = new OutboxRelay(orders, broker::add, clock);

            relay.relay(10);
            try (Statement statement = orders.createStatement()) {
                statement.execute("UPDATE outbox SET published_at = NULL"); // crash before mark published
            }
            relay.relay(10);

            IdempotentConsumer consumer = new IdempotentConsumer(shipping, (connection, message) -> {
                try (Statement insert = connection.createStatement()) {
                    insert.execute("INSERT INTO shipments (order_id, status) VALUES ('"
                            + message.aggregateId() + "', 'PENDING')");
                }
            }, clock);
            for (OutboxMessage message : broker) {
                consumer.consume(message);
            }

            assertEquals(2, broker.size());
            assertEquals(1, Db.count(shipping, "SELECT COUNT(*) FROM shipments"));
        }
    }
}
