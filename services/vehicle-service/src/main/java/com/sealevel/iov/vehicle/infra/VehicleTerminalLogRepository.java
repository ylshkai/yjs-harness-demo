package com.sealevel.iov.vehicle.infra;

import com.sealevel.iov.vehicle.domain.VehicleTerminalLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleTerminalLogRepository extends JpaRepository<VehicleTerminalLogEntity, Long> {

    List<VehicleTerminalLogEntity> findByVinOrderByOptTimeDesc(String vin);
}
