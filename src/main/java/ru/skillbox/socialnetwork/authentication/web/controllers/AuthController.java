package ru.skillbox.socialnetwork.authentication.web.controllers;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import ru.skillbox.socialnetwork.authentication.events.ChangedEmailEvent;
import ru.skillbox.socialnetwork.authentication.events.ChangedPasswordEvent;
import ru.skillbox.socialnetwork.authentication.exceptions.AlreadyExitsException;
import ru.skillbox.socialnetwork.authentication.repositories.UserRepository;
import ru.skillbox.socialnetwork.authentication.service.SecurityService;
import ru.skillbox.socialnetwork.authentication.web.model.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;

    private final SecurityService securityService;

    private final double v3Threshold = 0.5;

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/register")
    public Response registerUser(@RequestBody CreateUserRequest createUserRequest, HttpServletRequest request) {

        if (userRepository.existsByEmail(createUserRequest.getEmail())) {
            throw new AlreadyExitsException("Email already exists");
        }

        if (!createUserRequest.getPassword1().equals(createUserRequest.getPassword2())) {
            throw new RuntimeException("Passwords do not match");
        }

        //TODO: ADD CAPTCHA VALIDATION

        securityService.register(createUserRequest);
        return new Response(String.format("User %s %s registered successfully",
                createUserRequest.getFirstName(), createUserRequest.getLastName()));
    }

    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/refresh")
    public RefreshTokenResponse refreshToken(@RequestBody RefreshTokenRequest request) {
        return securityService.refreshToken(request);
    }

    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/password/recovery/")
    public Response recoveryPassword(@RequestBody RecoveryPassportRequest request) {
        return securityService.recoveryPassword(request);
    }

    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/logout")
    public Response logoutUser(@AuthenticationPrincipal UserDetails userDetails) {
        securityService.logout();
        return new Response("Logged out successfully, user: " + userDetails.getUsername());
    }

    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/login")
    public LoginResponse authUser(@RequestBody LoginRequest loginRequest) {
        return securityService.authenticateUser(loginRequest);
    }

    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/change-password-link")
    public Response changePassword(ChangedPasswordEvent event) {
        return securityService.changePassword(event);
    }

    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/change-email-link")
    public Response changeEmail(ChangedEmailEvent event) {
        return securityService.changeEmail(event);
    }

    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/validate")
    public Boolean validateToken(@RequestBody String token) {
        return securityService.validateToken(token);
    }

    //TODO: CREATE CAPTCHA METHOD
}