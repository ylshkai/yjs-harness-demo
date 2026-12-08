package com.sealevel.iov.terminal.api;

public record TerminalOperationResponse(
        String requestId,
        String terminalCode,
        String vin,
        String status,
        boolean replayed
) {
}
