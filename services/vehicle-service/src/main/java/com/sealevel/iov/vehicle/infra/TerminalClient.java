package com.sealevel.iov.vehicle.infra;

public interface TerminalClient {

    TerminalOperationResult bind(String terminalCode, String requestId, String vin);

    TerminalOperationResult unbind(String terminalCode, String requestId, String vin);
}
