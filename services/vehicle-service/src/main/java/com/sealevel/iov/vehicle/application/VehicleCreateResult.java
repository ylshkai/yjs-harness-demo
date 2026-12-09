package com.sealevel.iov.vehicle.application;

import com.sealevel.iov.vehicle.api.VehicleView;

public record VehicleCreateResult(
        VehicleView view,
        boolean created
) {
}