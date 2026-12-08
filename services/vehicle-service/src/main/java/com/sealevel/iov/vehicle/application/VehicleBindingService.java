package com.sealevel.iov.vehicle.application;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.vehicle.api.VehicleView;
import com.sealevel.iov.vehicle.infra.TerminalClient;
import com.sealevel.iov.vehicle.infra.TerminalOperationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class VehicleBindingService {

    private static final Logger log = LoggerFactory.getLogger(VehicleBindingService.class);

    private final VehicleBindingTxService txService;
    private final TerminalClient terminalClient;

    public VehicleBindingService(VehicleBindingTxService txService, TerminalClient terminalClient) {
        this.txService = txService;
        this.terminalClient = terminalClient;
    }

    /**
     * The remote call is deliberately outside a database transaction.
     * State machine: UNBOUND -> BINDING -> BOUND, with failure reverting BINDING -> UNBOUND.
     */
    public VehicleView bind(String vin, String terminalCode, String idempotencyKey) {
        requireIdempotencyKey(idempotencyKey);
        BindingPreparation preparation = txService.beginBind(vin, terminalCode, idempotencyKey);
        if (preparation.replayed()) {
            return preparation.replayView();
        }

        try {
            TerminalOperationResult result = terminalClient.bind(
                    preparation.terminalCode(), preparation.terminalRequestId(), vin);
            requireStatus(result, "BOUND");
            return txService.confirmBind(preparation, vin, idempotencyKey);
        } catch (BusinessException ex) {
            cleanupBind(preparation, vin, idempotencyKey);
            throw ex;
        } catch (RuntimeException ex) {
            cleanupBind(preparation, vin, idempotencyKey);
            throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE, "绑定终端失败");
        }
    }

    /**
     * State machine: BOUND -> UNBINDING -> UNBOUND, reentrant while the terminal release is retried.
     */
    public VehicleView unbind(String vin, String idempotencyKey) {
        requireIdempotencyKey(idempotencyKey);
        BindingPreparation preparation = txService.beginUnbind(vin, idempotencyKey);
        if (preparation.replayed()) {
            return preparation.replayView();
        }

        try {
            TerminalOperationResult result = terminalClient.unbind(
                    preparation.terminalCode(), preparation.terminalRequestId(), vin);
            requireStatus(result, "UNBOUND");
            return txService.confirmUnbind(preparation, vin, idempotencyKey);
        } catch (BusinessException ex) {
            cleanupUnbind(preparation, vin, idempotencyKey);
            throw ex;
        } catch (RuntimeException ex) {
            cleanupUnbind(preparation, vin, idempotencyKey);
            throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE, "解绑终端失败");
        }
    }

    private void cleanupBind(BindingPreparation preparation, String vin, String key) {
        try {
            txService.failBind(preparation, vin, key);
        } catch (RuntimeException cleanupError) {
            log.error("failed to revert bind state vin={} terminal={}", vin, preparation.terminalCode(), cleanupError);
        }
    }

    private void cleanupUnbind(BindingPreparation preparation, String vin, String key) {
        try {
            txService.failUnbind(preparation, vin, key);
        } catch (RuntimeException cleanupError) {
            log.error("failed to revert unbind state vin={} terminal={}", vin, preparation.terminalCode(), cleanupError);
        }
    }

    private void requireStatus(TerminalOperationResult result, String expected) {
        if (result == null || !expected.equals(result.status())) {
            throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE,
                    "终端服务返回状态异常，期望 " + expected);
        }
    }

    private void requireIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "Idempotency-Key 必填且长度不能超过 64");
        }
    }
}
