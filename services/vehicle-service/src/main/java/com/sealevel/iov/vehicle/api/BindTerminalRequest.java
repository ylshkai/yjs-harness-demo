package com.sealevel.iov.vehicle.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BindTerminalRequest(
        @NotBlank @Size(max = 64) String terminalCode
) {
}
