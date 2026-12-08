package com.sealevel.iov.vehicle.api;

import com.sealevel.iov.vehicle.domain.VehicleTerminalLogEntity;

import java.time.Instant;

public record TerminalChangeView(
        Long id,
        String terminalCode,
        int optType,
        String description,
        Instant optTime
) {
    public static TerminalChangeView from(VehicleTerminalLogEntity entity) {
        return new TerminalChangeView(
                entity.getId(),
                entity.getTerminalCode(),
                entity.getOptType(),
                entity.getDescription(),
                entity.getOptTime()
        );
    }
}
