package ru.skillbox.socialnetwork.authentication.configurations;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ru.skillbox.socialnetwork.authentication.security.UserDetailsServiceImpl;
import ru.skillbox.socialnetwork.authentication.security.jwt.JwtAuthenticationEntryPoint;
import ru.skillbox.socialnetwork.authentication.security.jwt.JwtTokenFilter;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SecurityConfigurationTest {
    private final JwtAuthenticationEntryPoint entryPoint = mock(JwtAuthenticationEntryPoint.class);
    private final UserDetailsServiceImpl userDetailsService = mock(UserDetailsServiceImpl.class);
    private final JwtTokenFilter jwtTokenFilter = mock(JwtTokenFilter.class);

    private final SecurityConfiguration configuration =
            new SecurityConfiguration(entryPoint, userDetailsService, jwtTokenFilter);

    @Test
    void passwordEncoder_isBCrypt() {
        PasswordEncoder encoder = configuration.passwordEncoder();
        assertThat(encoder).isInstanceOf(BCryptPasswordEncoder.class);
    }

    @Test
    void authenticationProvider_isConfiguredCorrectly() {
        DaoAuthenticationProvider provider = configuration.authenticationProvider();

        assertThat(provider).isNotNull();

        Object actualUserDetailsService = ReflectionTestUtils.getField(provider, "userDetailsService");
        assertThat(actualUserDetailsService).isSameAs(userDetailsService);

        PasswordEncoder encoder = configuration.passwordEncoder();
        assertThat(encoder.matches("123", encoder.encode("123"))).isTrue();
    }
}