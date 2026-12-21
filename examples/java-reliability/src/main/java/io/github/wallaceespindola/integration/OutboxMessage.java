package io.github.wallaceespindola.integration;

/** One row of the outbox table, as the relay hands it to the broker. */
public record OutboxMessage(String id, String aggregateId, String eventType, String payload) {
}
