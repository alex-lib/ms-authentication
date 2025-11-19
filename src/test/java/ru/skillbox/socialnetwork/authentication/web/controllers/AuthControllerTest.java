package ru.skillbox.socialnetwork.authentication.web.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.skillbox.socialnetwork.authentication.repositories.UserRepository;
import ru.skillbox.socialnetwork.authentication.security.jwt.JwtTokenFilter;
import ru.skillbox.socialnetwork.authentication.security.jwt.JwtUtils;
import ru.skillbox.socialnetwork.authentication.services.CaptchaService;
import ru.skillbox.socialnetwork.authentication.services.SecurityService;
import ru.skillbox.socialnetwork.authentication.web.models.*;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@SuppressWarnings("removal")
class AuthControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private SecurityService securityService;

    @MockBean
    private CaptchaService captchaService;

    @MockBean
    private JwtTokenFilter jwtTokenFilter;

    @MockBean
    private JwtUtils jwtUtils;

    @Test
    void registerUser_returnsCreatedResponse() throws Exception {
        CreateUserRequest request = CreateUserRequest.builder()
                .email("user@mail.ru")
                .password1("password123")
                .password2("password123")
                .firstName("User")
                .lastName("Userov")
                .captchaCode("captcha-ans")
                .build();
        when(userRepository.existsByEmail("user@mail.ru")).thenReturn(false);
        when(captchaService.validateCaptcha("captcha-secret", "captcha-ans")).thenReturn(true);
        doNothing().when(securityService).register(any(CreateUserRequest.class));

        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(new Cookie("CAPTCHA_SECRET", "captcha-secret"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("User User Userov registered successfully"));
    }

    @Test
    void refreshToken_returnsAccessAndRefreshTokens() throws Exception {
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("refresh-token")
                .build();
        when(securityService.refreshToken(any(RefreshTokenRequest.class)))
                .thenReturn(new RefreshTokenResponse("new-access", "new-refresh"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh"));
    }

    @Test
    void captchaEndpoint_setsHttpOnlyCookie() throws Exception {
        CaptchaDto captchaDto = CaptchaDto.builder()
                .secret("secret")
                .image("image-data")
                .build();
        when(captchaService.generateCaptcha()).thenReturn(captchaDto);

        mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").value("secret"))
                .andExpect(jsonPath("$.image").value("image-data"))
                .andExpect(cookie().exists("CAPTCHA_SECRET"));
    }

    @Test
    void validateToken_returnsBooleanFromService() throws Exception {
        when(securityService.validateToken("token")).thenReturn(true);

        mockMvc.perform(get("/api/v1/auth/validate")
                        .param("token", "token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));
    }
}