package com.sealevel.iov.terminal.api;

import com.sealevel.iov.terminal.domain.TerminalEntity;
import com.sealevel.iov.terminal.domain.TerminalStatus;

import java.time.Instant;

public record TerminalView(
        Long id,
        String code,
        String simCode,
        String model,
        String protocol,
        String status,
        String vehicleVin,
        int bindVehicleStatus,
        Instant updatedAt
) {
    public static TerminalView from(TerminalEntity entity) {
        return new TerminalView(
                entity.getId(),
                entity.getCode(),
                entity.getSimCode(),
                entity.getModel(),
                entity.getProtocol(),
                entity.getStatus().name(),
                entity.getVehicleVin(),
                entity.getStatus() == TerminalStatus.BOUND ? 1 : 0,
                entity.getUpdatedAt()
        );
    }
}
