package com.sealevel.iov.terminal.application;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.terminal.api.TerminalOperationResponse;
import com.sealevel.iov.terminal.domain.TerminalEntity;
import com.sealevel.iov.terminal.domain.TerminalOperationEntity;
import com.sealevel.iov.terminal.domain.TerminalOperationStatus;
import com.sealevel.iov.terminal.domain.TerminalOperationType;
import com.sealevel.iov.terminal.domain.TerminalStatus;
import com.sealevel.iov.terminal.infra.TerminalOperationRepository;
import com.sealevel.iov.terminal.infra.TerminalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class TerminalBindingService {

    private final TerminalRepository terminalRepository;
    private final TerminalOperationRepository operationRepository;

    public TerminalBindingService(TerminalRepository terminalRepository,
                                  TerminalOperationRepository operationRepository) {
        this.terminalRepository = terminalRepository;
        this.operationRepository = operationRepository;
    }

    @Transactional
    public TerminalOperationResponse bind(String terminalCode, String requestId, String vin) {
        Optional<TerminalOperationEntity> replay = operationRepository.findByRequestId(requestId);
        if (replay.isPresent()) {
            return replay(replay.get(), TerminalOperationType.BIND, terminalCode, vin);
        }

        TerminalEntity terminal = terminalRepository.findByCode(terminalCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + terminalCode));

        if (terminal.getStatus() == TerminalStatus.BOUND && vin.equals(terminal.getVehicleVin())) {
            return record(requestId, TerminalOperationType.BIND, terminalCode, vin,
                    TerminalOperationStatus.BOUND, true);
        }
        if (terminal.getStatus() != TerminalStatus.AVAILABLE) {
            throw new BusinessException(ErrorCode.TERMINAL_UNAVAILABLE, "终端不可用: " + terminalCode);
        }

        int updated = terminalRepository.bindIfAvailable(
                terminalCode, vin, TerminalStatus.BOUND, TerminalStatus.AVAILABLE, Instant.now());
        if (updated == 0) {
            TerminalEntity current = terminalRepository.findByCode(terminalCode)
                    .orElseThrow(() -> new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + terminalCode));
            if (current.getStatus() == TerminalStatus.BOUND && vin.equals(current.getVehicleVin())) {
                return record(requestId, TerminalOperationType.BIND, terminalCode, vin,
                        TerminalOperationStatus.BOUND, true);
            }
            throw new BusinessException(ErrorCode.TERMINAL_UNAVAILABLE, "终端已被其他车辆占用: " + terminalCode);
        }
        return record(requestId, TerminalOperationType.BIND, terminalCode, vin,
                TerminalOperationStatus.BOUND, false);
    }

    @Transactional
    public TerminalOperationResponse unbind(String terminalCode, String requestId, String vin) {
        Optional<TerminalOperationEntity> replay = operationRepository.findByRequestId(requestId);
        if (replay.isPresent()) {
            return replay(replay.get(), TerminalOperationType.UNBIND, terminalCode, vin);
        }

        TerminalEntity terminal = terminalRepository.findByCode(terminalCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + terminalCode));

        if (terminal.getStatus() == TerminalStatus.AVAILABLE && terminal.getVehicleVin() == null) {
            return record(requestId, TerminalOperationType.UNBIND, terminalCode, vin,
                    TerminalOperationStatus.UNBOUND, true);
        }
        if (!vin.equals(terminal.getVehicleVin())) {
            throw new BusinessException(ErrorCode.TERMINAL_BIND_CONFLICT, "终端当前绑定的车辆不是 " + vin);
        }

        int updated = terminalRepository.unbindIfBoundTo(
                terminalCode, vin, TerminalStatus.BOUND, TerminalStatus.AVAILABLE, Instant.now());
        if (updated == 0) {
            TerminalEntity current = terminalRepository.findByCode(terminalCode)
                    .orElseThrow(() -> new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + terminalCode));
            if (current.getStatus() == TerminalStatus.AVAILABLE && current.getVehicleVin() == null) {
                return record(requestId, TerminalOperationType.UNBIND, terminalCode, vin,
                        TerminalOperationStatus.UNBOUND, true);
            }
            throw new BusinessException(ErrorCode.TERMINAL_BIND_CONFLICT, "终端解绑冲突: " + terminalCode);
        }
        return record(requestId, TerminalOperationType.UNBIND, terminalCode, vin,
                TerminalOperationStatus.UNBOUND, false);
    }

    private TerminalOperationResponse replay(TerminalOperationEntity operation,
                                             TerminalOperationType expectedType,
                                             String terminalCode,
                                             String vin) {
        if (operation.getOperation() != expectedType
                || !operation.getTerminalCode().equals(terminalCode)
                || !operation.getVin().equals(vin)) {
            throw new BusinessException(ErrorCode.TERMINAL_BIND_CONFLICT,
                    "相同 requestId 已用于不同的终端/车辆操作");
        }
        return new TerminalOperationResponse(
                operation.getRequestId(), operation.getTerminalCode(), operation.getVin(),
                operation.getResultStatus().name(), true);
    }

    private TerminalOperationResponse record(String requestId,
                                             TerminalOperationType operation,
                                             String terminalCode,
                                             String vin,
                                             TerminalOperationStatus status,
                                             boolean replayed) {
        operationRepository.save(new TerminalOperationEntity(
                requestId, operation, terminalCode, vin, status, Instant.now()));
        return new TerminalOperationResponse(requestId, terminalCode, vin, status.name(), replayed);
    }
}
