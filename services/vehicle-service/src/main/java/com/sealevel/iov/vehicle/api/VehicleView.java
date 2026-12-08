package com.sealevel.iov.vehicle.api;

import com.sealevel.iov.vehicle.domain.VehicleEntity;

import java.time.Instant;

public record VehicleView(
        Long id,
        String vin,
        String machineCode,
        String model,
        String saleStatus,
        String serviceStatus,
        String terminalCode,
        String terminalBindStatus,
        int onlineStatus,
        Instant updatedAt
) {
    public static VehicleView from(VehicleEntity entity) {
        return new VehicleView(
                entity.getId(),
                entity.getVin(),
                entity.getMachineCode(),
                entity.getModel(),
                entity.getSaleStatus().name(),
                entity.getServiceStatus().name(),
                entity.getTerminalCode(),
                entity.getTerminalBindStatus().name(),
                entity.getOnlineStatus(),
                entity.getUpdatedAt()
        );
    }
}
