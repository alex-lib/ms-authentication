package ru.project.socialnetwork.authentication.services;

import ru.project.socialnetwork.authentication.events.ChangedEmailEvent;
import ru.project.socialnetwork.authentication.events.ChangedPasswordEvent;
import ru.project.socialnetwork.authentication.web.models.*;

public interface SecurityService {

    void register(CreateUserRequest createUserRequest);

    RefreshTokenResponse refreshToken(RefreshTokenRequest request);

    void logout();

    LoginResponse authenticateUser(LoginRequest loginRequest);

    Boolean validateToken(String token);

    Response changePassword(ChangedPasswordEvent event);

    Response changeEmail(ChangedEmailEvent event);

    Response recoveryPassword(RecoveryPassportRequest request);
}
