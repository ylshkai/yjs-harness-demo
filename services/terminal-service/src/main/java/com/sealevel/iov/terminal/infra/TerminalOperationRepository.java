package com.sealevel.iov.terminal.infra;

import com.sealevel.iov.terminal.domain.TerminalOperationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TerminalOperationRepository extends JpaRepository<TerminalOperationEntity, Long> {

    Optional<TerminalOperationEntity> findByRequestId(String requestId);
}
