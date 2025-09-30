package ru.skillbox.socialnetwork.authentication.mappers;

import ru.skillbox.socialnetwork.authentication.entities.User;
import ru.skillbox.socialnetwork.authentication.events.NewUserRegisteredEvent;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    NewUserRegisteredEvent userToNewUserRegisteredEvent(User user);
}
