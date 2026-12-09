package com.sealevel.iov.vehicle.application;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.vehicle.api.CreateVehicleRequest;
import com.sealevel.iov.vehicle.api.VehicleView;
import com.sealevel.iov.vehicle.domain.SaleStatus;
import com.sealevel.iov.vehicle.domain.ServiceStatus;
import com.sealevel.iov.vehicle.domain.VehicleEntity;
import com.sealevel.iov.vehicle.infra.VehicleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

@Service
public class VehicleCommandService {

    private final VehicleRepository vehicleRepository;

    public VehicleCommandService(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    /**
     * PUT semantics: the VIN is the resource id, so repeating the same payload
     * returns the same vehicle instead of creating a duplicate.
     */
    @Transactional
    public VehicleCreateResult createOrGet(String vin, CreateVehicleRequest request) {
        String normalizedVin = vin.strip().toUpperCase(Locale.ROOT);
        if (normalizedVin.isEmpty() || normalizedVin.length() > 32) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "VIN length must be 1..32");
        }
        String normalizedMachineCode = request.machineCode().strip().toUpperCase(Locale.ROOT);
        String normalizedModel = request.model().strip();

        Optional<VehicleEntity> existing = vehicleRepository.findByVin(normalizedVin);
        if (existing.isPresent()) {
            VehicleEntity vehicle = existing.get();
            if (sameVehicle(vehicle, normalizedMachineCode, normalizedModel,
                    request.saleStatus(), request.serviceStatus())) {
                return new VehicleCreateResult(VehicleView.from(vehicle), false);
            }
            throw new BusinessException(ErrorCode.VEHICLE_ALREADY_EXISTS,
                    "vehicle exists with different data: " + normalizedVin);
        }

        if (vehicleRepository.existsByMachineCode(normalizedMachineCode)) {
            throw new BusinessException(ErrorCode.VEHICLE_ALREADY_EXISTS,
                    "machineCode already exists: " + normalizedMachineCode);
        }

        VehicleEntity vehicle = VehicleEntity.create(
                normalizedVin,
                normalizedMachineCode,
                normalizedModel,
                request.saleStatus(),
                request.serviceStatus(),
                Instant.now()
        );

        try {
            vehicleRepository.saveAndFlush(vehicle);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(ErrorCode.VEHICLE_ALREADY_EXISTS,
                    "vehicle or machineCode already exists: " + normalizedVin);
        }

        return new VehicleCreateResult(VehicleView.from(vehicle), true);
    }

    private boolean sameVehicle(VehicleEntity vehicle,
                                String machineCode,
                                String model,
                                SaleStatus saleStatus,
                                ServiceStatus serviceStatus) {
        return vehicle.getMachineCode().equals(machineCode)
                && vehicle.getModel().equals(model)
                && vehicle.getSaleStatus() == saleStatus
                && vehicle.getServiceStatus() == serviceStatus;
    }
}
