package com.sealevel.iov.terminal;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.terminal.api.TerminalOperationResponse;
import com.sealevel.iov.terminal.application.TerminalBindingService;
import com.sealevel.iov.terminal.domain.TerminalOperationType;
import com.sealevel.iov.terminal.domain.TerminalStatus;
import com.sealevel.iov.terminal.infra.TerminalOperationRepository;
import com.sealevel.iov.terminal.infra.TerminalRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TerminalBindingServiceTest {

    @Autowired
    TerminalBindingService bindingService;

    @Autowired
    TerminalRepository terminalRepository;

    @Autowired
    TerminalOperationRepository operationRepository;

    @Test
    void bind_isIdempotentByRequestId() {
        TerminalOperationResponse first = bindingService.bind("T-1001", "req-bind-1", "VIN-TEST-01");
        assertThat(first.status()).isEqualTo("BOUND");
        assertThat(first.replayed()).isFalse();
        assertThat(terminalRepository.findByCode("T-1001").orElseThrow().getStatus())
                .isEqualTo(TerminalStatus.BOUND);

        TerminalOperationResponse replay = bindingService.bind("T-1001", "req-bind-1", "VIN-TEST-01");
        assertThat(replay.status()).isEqualTo("BOUND");
        assertThat(replay.replayed()).isTrue();
        assertThat(operationRepository.findByRequestId("req-bind-1")).isPresent();
    }

    @Test
    void bind_disabledTerminal_shouldFailWithT0409() {
        assertThatThrownBy(() -> bindingService.bind("T-1004", "req-disabled", "VIN-TEST-01"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.TERMINAL_UNAVAILABLE));
    }

    @Test
    void unbind_isIdempotentByRequestId() {
        TerminalOperationResponse first = bindingService.unbind("T-1003", "req-unbind-1", "VIN-DEMO-0003");
        assertThat(first.status()).isEqualTo("UNBOUND");
        assertThat(first.replayed()).isFalse();
        assertThat(terminalRepository.findByCode("T-1003").orElseThrow().getStatus())
                .isEqualTo(TerminalStatus.AVAILABLE);

        TerminalOperationResponse replay = bindingService.unbind("T-1003", "req-unbind-1", "VIN-DEMO-0003");
        assertThat(replay.replayed()).isTrue();
    }

    @Test
    void sameRequestIdForDifferentTerminal_shouldConflict() {
        bindingService.bind("T-1001", "req-reused", "VIN-TEST-01");
        assertThatThrownBy(() -> bindingService.bind("T-1002", "req-reused", "VIN-TEST-01"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.TERMINAL_BIND_CONFLICT));
        assertThat(operationRepository.findByRequestId("req-reused").orElseThrow().getOperation())
                .isEqualTo(TerminalOperationType.BIND);
    }
}
