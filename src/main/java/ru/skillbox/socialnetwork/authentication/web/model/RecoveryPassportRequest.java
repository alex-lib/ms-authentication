package ru.skillbox.socialnetwork.authentication.web.model;

import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
public class RecoveryPassportRequest {

    private String email;
}
