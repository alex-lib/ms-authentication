package ru.project.socialnetwork.authentication.services;

import ru.project.socialnetwork.authentication.web.models.CaptchaDto;

public interface CaptchaService {

    CaptchaDto generateCaptcha();

    boolean validateCaptcha(String secret, String answer);
}