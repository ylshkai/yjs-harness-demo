package com.sealevel.iov.terminal.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TerminalOperationRequest(
        @NotBlank @Size(max = 128) String requestId,
        @NotBlank @Size(max = 32) String vin
) {
}
