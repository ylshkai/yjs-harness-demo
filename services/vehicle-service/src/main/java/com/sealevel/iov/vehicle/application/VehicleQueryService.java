package com.sealevel.iov.vehicle.application;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.common.PageResponse;
import com.sealevel.iov.vehicle.api.TerminalChangeView;
import com.sealevel.iov.vehicle.api.VehicleView;
import com.sealevel.iov.vehicle.domain.ServiceStatus;
import com.sealevel.iov.vehicle.domain.VehicleEntity;
import com.sealevel.iov.vehicle.infra.VehicleRepository;
import com.sealevel.iov.vehicle.infra.VehicleTerminalLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class VehicleQueryService {

    private final VehicleRepository vehicleRepository;
    private final VehicleTerminalLogRepository logRepository;

    public VehicleQueryService(VehicleRepository vehicleRepository,
                               VehicleTerminalLogRepository logRepository) {
        this.vehicleRepository = vehicleRepository;
        this.logRepository = logRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<VehicleView> list(ServiceStatus serviceStatus, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "page 必须 >= 0，size 必须在 1..100");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "vin"));
        Page<VehicleEntity> result = serviceStatus == null
                ? vehicleRepository.findAll(pageable)
                : vehicleRepository.findByServiceStatus(serviceStatus, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(VehicleView::from).toList(),
                result.getTotalElements(),
                page,
                size
        );
    }

    @Transactional(readOnly = true)
    public VehicleView get(String vin) {
        return VehicleView.from(requireVehicle(vin));
    }

    @Transactional(readOnly = true)
    public List<TerminalChangeView> history(String vin) {
        requireVehicle(vin);
        return logRepository.findByVinOrderByOptTimeDesc(vin).stream()
                .map(TerminalChangeView::from)
                .toList();
    }

    private VehicleEntity requireVehicle(String vin) {
        return vehicleRepository.findByVin(vin)
                .orElseThrow(() -> new BusinessException(ErrorCode.VEHICLE_NOT_FOUND, "车辆不存在: " + vin));
    }
}
