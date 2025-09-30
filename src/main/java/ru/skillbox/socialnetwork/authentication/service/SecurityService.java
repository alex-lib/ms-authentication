package ru.skillbox.socialnetwork.authentication.service;

import ru.skillbox.socialnetwork.authentication.events.ChangedEmailEvent;
import ru.skillbox.socialnetwork.authentication.events.ChangedPasswordEvent;
import ru.skillbox.socialnetwork.authentication.web.model.*;

public interface SecurityService {

    void register(CreateUserRequest createUserRequest);

    RefreshTokenResponse refreshToken(RefreshTokenRequest request);

    void logout();

    LoginResponse authenticateUser(LoginRequest loginRequest);

    Boolean validateToken(String authHeader);

    Response changePassword(ChangedPasswordEvent event);

    Response changeEmail(ChangedEmailEvent event);

    Response recoveryPassword(RecoveryPassportRequest request);
}
