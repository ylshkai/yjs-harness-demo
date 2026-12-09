package com.sealevel.iov.vehicle;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.vehicle.api.CreateVehicleRequest;
import com.sealevel.iov.vehicle.application.VehicleCommandService;
import com.sealevel.iov.vehicle.application.VehicleCreateResult;
import com.sealevel.iov.vehicle.domain.SaleStatus;
import com.sealevel.iov.vehicle.domain.ServiceStatus;
import com.sealevel.iov.vehicle.domain.VehicleTerminalStatus;
import com.sealevel.iov.vehicle.infra.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class VehicleCommandServiceTest {

    @Autowired
    VehicleCommandService commandService;

    @Autowired
    VehicleRepository vehicleRepository;

    private CreateVehicleRequest request(String machineCode, String model) {
        return new CreateVehicleRequest(machineCode, model, SaleStatus.SOLD, ServiceStatus.NOT_OPEN);
    }

    @Test
    void create_newVehicle_returnsCreatedViewWithDefaults() {
        VehicleCreateResult result = commandService.createOrGet(
                "VIN-SERVICE-0001", request("MC-SERVICE-0001", "轻卡 4.5T"));

        assertThat(result.created()).isTrue();
        assertThat(result.view().vin()).isEqualTo("VIN-SERVICE-0001");
        assertThat(result.view().terminalBindStatus()).isEqualTo("UNBOUND");
        assertThat(result.view().terminalCode()).isNull();
        assertThat(result.view().onlineStatus()).isZero();
        assertThat(vehicleRepository.findByVin("VIN-SERVICE-0001")).isPresent();
    }

    @Test
    void create_samePayloadTwice_returnsReplay() {
        VehicleCreateResult first = commandService.createOrGet(
                "VIN-SERVICE-0002", request("MC-SERVICE-0002", "冷藏车 6.8T"));
        VehicleCreateResult second = commandService.createOrGet(
                "VIN-SERVICE-0002", request("MC-SERVICE-0002", "冷藏车 6.8T"));

        assertThat(first.created()).isTrue();
        assertThat(second.created()).isFalse();
        assertThat(second.view().id()).isEqualTo(first.view().id());
    }

    @Test
    void create_differentPayloadForSameVin_conflicts() {
        commandService.createOrGet("VIN-SERVICE-0003", request("MC-SERVICE-0003", "牵引车 49T"));

        assertThatThrownBy(() -> commandService.createOrGet(
                "VIN-SERVICE-0003", request("MC-SERVICE-0003", "另一个车型")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.VEHICLE_ALREADY_EXISTS));
    }

    @Test
    void create_duplicateMachineCode_conflicts() {
        commandService.createOrGet("VIN-SERVICE-0004", request("MC-SERVICE-0004", "自卸车 31T"));

        assertThatThrownBy(() -> commandService.createOrGet(
                "VIN-SERVICE-0005", request("MC-SERVICE-0004", "自卸车 31T")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.VEHICLE_ALREADY_EXISTS));
    }

    @Test
    void create_emptyVin_isRejected() {
        assertThatThrownBy(() -> commandService.createOrGet(
                " ", request("MC-SERVICE-0006", "轻卡 4.5T")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAM));
    }
}
