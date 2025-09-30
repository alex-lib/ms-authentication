package ru.skillbox.socialnetwork.authentication.mappers;

import ru.skillbox.socialnetwork.authentication.entities.Role;
import ru.skillbox.socialnetwork.authentication.entities.User;
import ru.skillbox.socialnetwork.authentication.events.NewUserRegisteredEvent;

import java.util.stream.Collectors;

public abstract class UserMapperDelegate implements UserMapper {

    @Override
    public NewUserRegisteredEvent userToNewUserRegisteredEvent(User user) {
        return NewUserRegisteredEvent.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .roles(user.getRoles().stream().map(Role::getAuthority).collect(Collectors.toSet()))
                .password(user.getPassword())
                .build();
    }
}
