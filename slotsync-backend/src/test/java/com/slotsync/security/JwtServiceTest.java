package com.slotsync.security;

import com.slotsync.entity.Role;
import com.slotsync.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void generateAndValidateToken() {
        JwtService jwt = new JwtService(
                "U2xvdFN5bmNTdXBlclNlY3JldEtleUZvckpXVFRva2VuU2lnbmluZzIwMjYhIQ==",
                3600000L
        );
        User user = User.builder()
                .id(1L).name("Aarav").email("aarav@slotsync.com")
                .password("hashed").role(Role.USER).enabled(true).build();
        CustomUserDetails details = new CustomUserDetails(user);

        String token = jwt.generateToken(details);
        assertNotNull(token);
        assertEquals("aarav@slotsync.com", jwt.extractUsername(token));
        assertTrue(jwt.isTokenValid(token, details));
    }
}
