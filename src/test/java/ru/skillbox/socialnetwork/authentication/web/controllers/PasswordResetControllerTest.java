package ru.skillbox.socialnetwork.authentication.web.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import ru.skillbox.socialnetwork.authentication.entities.PasswordResetToken;
import ru.skillbox.socialnetwork.authentication.entities.user.User;
import ru.skillbox.socialnetwork.authentication.repositories.UserRepository;
import ru.skillbox.socialnetwork.authentication.services.PasswordResetTokenService;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PasswordResetController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "ru\\.skillbox\\.socialnetwork\\.authentication\\.security\\..*"))
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("removal")
class PasswordResetControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PasswordResetTokenService tokenService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private PasswordEncoder passwordEncoder;

    @Test
    void showResetPage_returnsResetView_whenTokenValid() throws Exception {
        PasswordResetToken token = PasswordResetToken.builder()
                .id(UUID.randomUUID())
                .token("token")
                .userId(UUID.randomUUID())
                .expiryDate(Instant.now().plusSeconds(3600))
                .build();
        when(tokenService.validateToken("token")).thenReturn(Optional.of(token));

        mockMvc.perform(get("/api/v1/auth/password/reset").param("token", "token"))
                .andExpect(status().isOk())
                .andExpect(view().name("reset-password"))
                .andExpect(model().attribute("token", "token"));
    }

    @Test
    void showResetPage_returnsError_whenTokenInvalid() throws Exception {
        when(tokenService.validateToken("invalid")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/auth/password/reset").param("token", "invalid"))
                .andExpect(status().isOk())
                .andExpect(view().name("error"))
                .andExpect(model().attributeExists("error"));
    }

    @Test
    void handleReset_updatesPasswordAndDeletesToken() throws Exception {
        UUID userId = UUID.randomUUID();
        PasswordResetToken token = PasswordResetToken.builder()
                .id(UUID.randomUUID())
                .token("token")
                .userId(userId)
                .expiryDate(Instant.now().plusSeconds(3600))
                .build();
        when(tokenService.validateToken("token")).thenReturn(Optional.of(token));
        User user = User.builder()
                .id(userId)
                .email("user@mail.ru")
                .password("old")
                .firstName("First")
                .lastName("Last")
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("newPass")).thenReturn("encoded");

        mockMvc.perform(post("/api/v1/auth/password/reset/submit")
                        .param("token", "token")
                        .param("password", "newPass"))
                .andExpect(status().isOk())
                .andExpect(view().name("success"))
                .andExpect(model().attributeExists("message"));

        verify(passwordEncoder).encode("newPass");
        verify(userRepository).save(any(User.class));
        verify(tokenService).deleteToken("token");
    }

    @TestConfiguration
    static class ViewResolverConfiguration {
        @Bean
        ViewResolver viewResolver() {
            InternalResourceViewResolver resolver = new InternalResourceViewResolver();
            resolver.setPrefix("/templates/");
            resolver.setSuffix(".html");
            return resolver;
        }
    }
}