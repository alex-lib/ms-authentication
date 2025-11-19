package ru.skillbox.socialnetwork.authentication.services.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ru.skillbox.socialnetwork.authentication.entities.RefreshToken;
import ru.skillbox.socialnetwork.authentication.entities.user.Role;
import ru.skillbox.socialnetwork.authentication.entities.user.RoleType;
import ru.skillbox.socialnetwork.authentication.entities.user.User;
import ru.skillbox.socialnetwork.authentication.events.NewUserRegisteredEvent;
import ru.skillbox.socialnetwork.authentication.mappers.UserMapper;
import ru.skillbox.socialnetwork.authentication.repositories.UserRepository;
import ru.skillbox.socialnetwork.authentication.security.AppUserDetails;
import ru.skillbox.socialnetwork.authentication.security.jwt.JwtUtils;
import ru.skillbox.socialnetwork.authentication.services.PasswordResetTokenService;
import ru.skillbox.socialnetwork.authentication.services.RefreshTokenService;
import ru.skillbox.socialnetwork.authentication.web.models.LoginRequest;
import ru.skillbox.socialnetwork.authentication.web.models.LoginResponse;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityServiceImplTest {
    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private PasswordResetTokenService passwordResetTokenService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private KafkaTemplate<String, NewUserRegisteredEvent> kafkaTemplate;

    @Mock
    private UserMapper userMapper;

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private SecurityServiceImpl securityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(securityService, "senderEmail", "no-reply@test");
        ReflectionTestUtils.setField(securityService, "topicName", "users");
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void logout_removesRefreshTokenForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        AppUserDetails userDetails = new AppUserDetails(buildUser(userId));

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities());

        SecurityContextHolder.getContext().setAuthentication(authentication);
        securityService.logout();
        verify(refreshTokenService).deleteByUserId(userId);
    }

    @Test
    void authenticateUser_returnsTokensFromJwtAndRefreshServices() {
        UUID userId = UUID.randomUUID();
        AppUserDetails userDetails = new AppUserDetails(buildUser(userId));
        Authentication authentication = mock(Authentication.class);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
        RefreshToken refreshToken = RefreshToken.builder()
                .id(1L)
                .userId(userId)
                .token("refresh-token")
                .expiryDate(Instant.now().plusSeconds(3600))
                .build();
        when(refreshTokenService.createRefreshToken(userId)).thenReturn(refreshToken);
        when(jwtUtils.generateJwtToken(userDetails)).thenReturn("access-token");

        LoginRequest request = LoginRequest.builder()
                .email("user@mail.ru")
                .password("password")
                .build();

        LoginResponse response = securityService.authenticateUser(request);

        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-token");
        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor = ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getPrincipal()).isEqualTo("user@mail.ru");
        assertThat(captor.getValue().getCredentials()).isEqualTo("password");
    }

    @Test
    void validateToken_delegatesToJwtUtils() {
        when(jwtUtils.validate("token")).thenReturn(true);

        Boolean result = securityService.validateToken("token");

        assertThat(result).isTrue();
        verify(jwtUtils).validate("token");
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