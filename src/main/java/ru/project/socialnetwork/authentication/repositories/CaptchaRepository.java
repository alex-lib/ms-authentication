package ru.project.socialnetwork.authentication.repositories;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import ru.project.socialnetwork.authentication.entities.Captcha;

@Repository
public interface CaptchaRepository extends MongoRepository<Captcha, String> {
}