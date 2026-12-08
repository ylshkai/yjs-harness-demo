package com.sealevel.iov.vehicle;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.vehicle.api.VehicleView;
import com.sealevel.iov.vehicle.application.VehicleBindingService;
import com.sealevel.iov.vehicle.domain.IdempotencyStatus;
import com.sealevel.iov.vehicle.domain.VehicleTerminalStatus;
import com.sealevel.iov.vehicle.infra.IdempotencyRecordRepository;
import com.sealevel.iov.vehicle.infra.VehicleRepository;
import com.sealevel.iov.vehicle.infra.VehicleTerminalLogRepository;
import com.sealevel.iov.vehicle.support.FakeTerminalClient;
import com.sealevel.iov.vehicle.support.FakeTerminalConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(FakeTerminalConfig.class)
@Sql(statements = {
        "UPDATE vehicle SET terminal_code = NULL, terminal_bind_status = 'UNBOUND', version = 0 WHERE vin = 'VIN-DEMO-0001'",
        "DELETE FROM vehicle_terminal_log WHERE vin = 'VIN-DEMO-0001'",
        "DELETE FROM idempotency_record"
}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class VehicleBindingServiceTest {

    @Autowired
    VehicleBindingService bindingService;

    @Autowired
    VehicleRepository vehicleRepository;

    @Autowired
    VehicleTerminalLogRepository logRepository;

    @Autowired
    IdempotencyRecordRepository idempotencyRepository;

    @Autowired
    FakeTerminalClient terminalClient;

    @BeforeEach
    void resetFake() {
        terminalClient.reset();
    }

    @Test
    void bind_isIdempotentByKey() {
        VehicleView view = bindingService.bind("VIN-DEMO-0001", "T-1001", "bind-key-1");
        assertThat(view.terminalBindStatus()).isEqualTo("BOUND");
        assertThat(view.terminalCode()).isEqualTo("T-1001");
        assertThat(vehicleRepository.findByVin("VIN-DEMO-0001").orElseThrow().getTerminalBindStatus())
                .isEqualTo(VehicleTerminalStatus.BOUND);
        assertThat(logRepository.findByVinOrderByOptTimeDesc("VIN-DEMO-0001")).hasSize(1);

        VehicleView replay = bindingService.bind("VIN-DEMO-0001", "T-1001", "bind-key-1");
        assertThat(replay.terminalBindStatus()).isEqualTo("BOUND");
        assertThat(terminalClient.bindCalls).isEqualTo(1);
        assertThat(idempotencyRepository.findByIdempotencyKey("bind-key-1").orElseThrow().getStatus())
                .isEqualTo(IdempotencyStatus.SUCCEEDED);
    }

    @Test
    void bind_remoteFailure_revertsToUnboundAndAllowsRetry() {
        terminalClient.bindFailure = new BusinessException(ErrorCode.TERMINAL_UNAVAILABLE, "terminal unavailable");

        assertThatThrownBy(() -> bindingService.bind("VIN-DEMO-0001", "T-1001", "retry-key"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.TERMINAL_UNAVAILABLE));

        assertThat(vehicleRepository.findByVin("VIN-DEMO-0001").orElseThrow().getTerminalBindStatus())
                .isEqualTo(VehicleTerminalStatus.UNBOUND);
        assertThat(idempotencyRepository.findByIdempotencyKey("retry-key").orElseThrow().getStatus())
                .isEqualTo(IdempotencyStatus.FAILED);

        terminalClient.bindFailure = null;
        VehicleView retry = bindingService.bind("VIN-DEMO-0001", "T-1001", "retry-key");
        assertThat(retry.terminalBindStatus()).isEqualTo("BOUND");
    }

    @Test
    void unbind_releasesTerminalAndWritesHistory() {
        VehicleView view = bindingService.unbind("VIN-DEMO-0003", "unbind-key-1");
        assertThat(view.terminalBindStatus()).isEqualTo("UNBOUND");
        assertThat(view.terminalCode()).isNull();
        assertThat(vehicleRepository.findByVin("VIN-DEMO-0003").orElseThrow().getTerminalBindStatus())
                .isEqualTo(VehicleTerminalStatus.UNBOUND);
        assertThat(logRepository.findByVinOrderByOptTimeDesc("VIN-DEMO-0003")).hasSize(2);
        assertThat(terminalClient.unbindCalls).isEqualTo(1);
    }

    @Test
    void blankIdempotencyKey_shouldFailValidation() {
        assertThatThrownBy(() -> bindingService.bind("VIN-DEMO-0001", "T-1001", " "))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.INVALID_PARAM));
    }
}
