package com.sealevel.iov.vehicle.infra;

public record TerminalOperationResult(
        String requestId,
        String terminalCode,
        String vin,
        String status,
        boolean replayed
) {
}
