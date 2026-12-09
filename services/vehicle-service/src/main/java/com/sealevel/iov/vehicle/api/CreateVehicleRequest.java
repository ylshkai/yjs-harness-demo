package com.sealevel.iov.vehicle.api;

import com.sealevel.iov.vehicle.domain.SaleStatus;
import com.sealevel.iov.vehicle.domain.ServiceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateVehicleRequest(
        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "^[A-Z0-9-]+$")
        String machineCode,

        @NotBlank
        @Size(max = 64)
        String model,

        @NotNull
        SaleStatus saleStatus,

        @NotNull
        ServiceStatus serviceStatus
) {
}