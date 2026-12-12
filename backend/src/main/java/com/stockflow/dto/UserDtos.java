package com.stockflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

public final class UserDtos {
    private UserDtos() {}

    public record UserRequest(
            @NotBlank @Size(max = 60) String username,
            @NotBlank @Email @Size(max = 120) String email,
            @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            Set<String> roleNames,
            Boolean active) {}

    public record UserResponse(Long id, String username, String email,
                               String firstName, String lastName, boolean active,
                               Set<String> roles) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 100) String newPassword) {}
}
