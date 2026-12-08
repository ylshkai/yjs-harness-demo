package com.sealevel.iov.terminal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "terminal_operation",
        uniqueConstraints = @UniqueConstraint(name = "uk_terminal_operation_request", columnNames = "request_id"))
public class TerminalOperationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, length = 128)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false, length = 16)
    private TerminalOperationType operation;

    @Column(name = "terminal_code", nullable = false, length = 64)
    private String terminalCode;

    @Column(name = "vin", nullable = false, length = 32)
    private String vin;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", nullable = false, length = 16)
    private TerminalOperationStatus resultStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TerminalOperationEntity() {
    }

    public TerminalOperationEntity(String requestId,
                                   TerminalOperationType operation,
                                   String terminalCode,
                                   String vin,
                                   TerminalOperationStatus resultStatus,
                                   Instant createdAt) {
        this.requestId = requestId;
        this.operation = operation;
        this.terminalCode = terminalCode;
        this.vin = vin;
        this.resultStatus = resultStatus;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getRequestId() {
        return requestId;
    }

    public TerminalOperationType getOperation() {
        return operation;
    }

    public String getTerminalCode() {
        return terminalCode;
    }

    public String getVin() {
        return vin;
    }

    public TerminalOperationStatus getResultStatus() {
        return resultStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
