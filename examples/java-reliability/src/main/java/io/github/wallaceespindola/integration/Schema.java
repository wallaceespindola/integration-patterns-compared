package io.github.wallaceespindola.integration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Tables for the examples: business data, the outbox, and the consumer's dedupe table. */
public final class Schema {

    private Schema() {
    }

    public static void create(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE orders (
                        id          VARCHAR(36) PRIMARY KEY,
                        customer_id VARCHAR(36) NOT NULL,
                        total_cents BIGINT      NOT NULL
                    )""");
            statement.execute("""
                    CREATE TABLE outbox (
                        id           VARCHAR(36)  PRIMARY KEY,
                        aggregate_id VARCHAR(36)  NOT NULL,
                        event_type   VARCHAR(100) NOT NULL,
                        payload      VARCHAR(4000) NOT NULL,
                        created_at   TIMESTAMP    NOT NULL,
                        published_at TIMESTAMP
                    )""");
            statement.execute("""
                    CREATE TABLE processed_messages (
                        message_id   VARCHAR(36) PRIMARY KEY,
                        processed_at TIMESTAMP   NOT NULL
                    )""");
            statement.execute("""
                    CREATE TABLE shipments (
                        order_id VARCHAR(36) PRIMARY KEY,
                        status   VARCHAR(20) NOT NULL
                    )""");
        }
    }
}
