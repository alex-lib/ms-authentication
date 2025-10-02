package ru.skillbox.socialnetwork.authentication.service;

import ru.skillbox.socialnetwork.authentication.web.model.CaptchaDto;

public interface CaptchaService {

    CaptchaDto generateCaptcha();

    boolean validateCaptcha(String secret, String answer);
}