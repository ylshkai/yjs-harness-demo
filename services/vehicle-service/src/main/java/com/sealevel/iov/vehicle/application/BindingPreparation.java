package com.sealevel.iov.vehicle.application;

import com.sealevel.iov.vehicle.api.VehicleView;

public record BindingPreparation(
        boolean replayed,
        VehicleView replayView,
        String terminalCode,
        String terminalRequestId
) {
    public static BindingPreparation replayed(VehicleView view) {
        return new BindingPreparation(true, view, null, null);
    }

    public static BindingPreparation started(String terminalCode, String terminalRequestId) {
        return new BindingPreparation(false, null, terminalCode, terminalRequestId);
    }
}
