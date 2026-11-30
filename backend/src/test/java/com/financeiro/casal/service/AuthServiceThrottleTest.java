package com.financeiro.casal.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/** Flooding the limiter with junk keys must never reset a victim's live counter. */
class AuthServiceThrottleTest {

    @Test
    void floodingDoesNotResetVictimCounter() {
        int saved = AuthService.MAX_TRACKED;
        AuthService.MAX_TRACKED = 50;
        try {
            AuthService auth = new AuthService(null, null, null);
            for (int i = 0; i < 4; i++) auth.recordFailure("pin:victim");
            for (int i = 0; i < 200; i++) {
                try { auth.recordFailure("login:junk" + i + "@x"); } catch (ResponseStatusException ignored) { }
            }
            assertTrue(auth.recordFailure("pin:victim"), "5th failure must still hit the limit");
            assertThrows(ResponseStatusException.class, () -> auth.checkThrottle("pin:victim"));
        } finally {
            AuthService.MAX_TRACKED = saved;
        }
    }
}
