package io.github.wallaceespindola.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class WebhookSignatureTest {

    private static final long NOW = 1_766_275_200L;
    private static final String SECRET =
            "whsec_" + Base64.getEncoder().encodeToString("test-secret-of-32-bytes-length!!".getBytes());
    private static final String BODY = "{\"type\":\"shipment.delivered\",\"orderId\":\"order-42\"}";

    private final WebhookSignature signature =
            new WebhookSignature(SECRET, Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));

    @Test
    void acceptsAValidSignature() {
        String header = signature.sign("msg_1", NOW, BODY);

        assertTrue(signature.verify("msg_1", String.valueOf(NOW), BODY, header));
    }

    @Test
    void acceptsWhenOneOfSeveralSignaturesMatches() {
        String header = "v1,c3RhbGUtc2lnbmF0dXJl " + signature.sign("msg_1", NOW, BODY);

        assertTrue(signature.verify("msg_1", String.valueOf(NOW), BODY, header));
    }

    @Test
    void rejectsATamperedBody() {
        String header = signature.sign("msg_1", NOW, BODY);

        assertFalse(signature.verify("msg_1", String.valueOf(NOW), BODY.replace("42", "43"), header));
    }

    @Test
    void rejectsAReplayOutsideTheTolerance() {
        long tenMinutesAgo = NOW - 600;
        String header = signature.sign("msg_1", tenMinutesAgo, BODY);

        assertFalse(signature.verify("msg_1", String.valueOf(tenMinutesAgo), BODY, header));
    }

    @Test
    void rejectsAMalformedTimestamp() {
        assertFalse(signature.verify("msg_1", "yesterday", BODY, "v1,anything"));
    }
}
