package ru.skillbox.socialnetwork.authentication.web.models;

import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
public class LogoutRequest {
    private String refreshToken;
}