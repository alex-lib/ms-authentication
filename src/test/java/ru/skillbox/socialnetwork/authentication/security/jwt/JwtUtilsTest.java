package ru.skillbox.socialnetwork.authentication.security.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.skillbox.socialnetwork.authentication.entities.user.Role;
import ru.skillbox.socialnetwork.authentication.entities.user.RoleType;
import ru.skillbox.socialnetwork.authentication.entities.user.User;
import ru.skillbox.socialnetwork.authentication.security.AppUserDetails;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilsTest {
    private JwtUtils jwtUtils;

    private static final String SECRET = "test-secret";

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(jwtUtils, "tokenExpiration", Duration.ofMinutes(5));
    }

    @Test
    void generateJwtToken_containsUserIdAsSubject() {
        UUID userId = UUID.randomUUID();
        AppUserDetails userDetails = new AppUserDetails(buildUser(userId));

        String token = jwtUtils.generateJwtToken(userDetails);

        assertThat(jwtUtils.getUserId(token)).isEqualTo(userId.toString());
    }

    @Test
    void validate_returnsTrue_forValidToken() {
        String token = jwtUtils.generateTokenFromId(UUID.randomUUID());

        assertThat(jwtUtils.validate(token)).isTrue();
    }

    @Test
    void validate_returnsFalse_forExpiredToken() {
        Instant now = Instant.now();
        String token = Jwts.builder()
                .setSubject(UUID.randomUUID().toString())
                .setIssuedAt(Date.from(now.minusSeconds(120)))
                .setExpiration(Date.from(now.minusSeconds(60)))
                .signWith(SignatureAlgorithm.HS256, SECRET)
                .compact();

        assertThat(jwtUtils.validate(token)).isFalse();
    }

    private User buildUser(UUID userId) {
        User user = User.builder()
                .id(userId)
                .email("user@mail.ru")
                .password("password")
                .firstName("First")
                .lastName("Last")
                .build();
        user.setRoles(Set.of(Role.from(RoleType.ROLE_USER, user)));
        return user;
    }
}