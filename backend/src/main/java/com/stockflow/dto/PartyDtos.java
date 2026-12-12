package com.stockflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class PartyDtos {
    private PartyDtos() {}

    public record PartyRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 120) String contactName,
            @Email @Size(max = 120) String email,
            @Size(max = 30) String phone,
            @Size(max = 300) String address,
            Boolean active) {}

    public record PartyResponse(Long id, String code, String name, String contactName,
                                String email, String phone, String address, boolean active) {}
}
