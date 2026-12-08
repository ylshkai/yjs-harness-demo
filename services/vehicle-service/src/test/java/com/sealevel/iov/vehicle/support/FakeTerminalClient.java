package com.sealevel.iov.vehicle.support;

import com.sealevel.iov.vehicle.infra.TerminalClient;
import com.sealevel.iov.vehicle.infra.TerminalOperationResult;

/**
 * A hand-written fake instead of Mockito. The JDK/agent setup in the demo
 * environment cannot self-attach the inline mock maker, and a real fake is
 * easier to read anyway.
 */
public class FakeTerminalClient implements TerminalClient {

    public int bindCalls;
    public int unbindCalls;
    public RuntimeException bindFailure;
    public RuntimeException unbindFailure;
    public String bindStatus = "BOUND";
    public String unbindStatus = "UNBOUND";

    public void reset() {
        bindCalls = 0;
        unbindCalls = 0;
        bindFailure = null;
        unbindFailure = null;
        bindStatus = "BOUND";
        unbindStatus = "UNBOUND";
    }

    @Override
    public TerminalOperationResult bind(String terminalCode, String requestId, String vin) {
        bindCalls++;
        if (bindFailure != null) {
            throw bindFailure;
        }
        return new TerminalOperationResult(requestId, terminalCode, vin, bindStatus, false);
    }

    @Override
    public TerminalOperationResult unbind(String terminalCode, String requestId, String vin) {
        unbindCalls++;
        if (unbindFailure != null) {
            throw unbindFailure;
        }
        return new TerminalOperationResult(requestId, terminalCode, vin, unbindStatus, false);
    }
}
