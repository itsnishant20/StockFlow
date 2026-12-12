package com.stockflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class WarehouseDtos {
    private WarehouseDtos() {}

    public record WarehouseRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 300) String address,
            @Size(max = 100) String city,
            @Size(max = 120) String managerName,
            Boolean active) {}

    public record WarehouseResponse(Long id, String code, String name, String address,
                                    String city, String managerName, boolean active) {}
}
