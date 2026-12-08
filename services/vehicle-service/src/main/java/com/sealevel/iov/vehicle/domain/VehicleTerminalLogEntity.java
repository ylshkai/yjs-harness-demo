package com.sealevel.iov.vehicle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "vehicle_terminal_log")
public class VehicleTerminalLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vin", nullable = false, length = 32)
    private String vin;

    @Column(name = "terminal_code", nullable = false, length = 64)
    private String terminalCode;

    /**
     * 1 = bind, 2 = unbind. Kept as an int to match the existing iov-cloud log table.
     */
    @Column(name = "opt_type", nullable = false)
    private int optType;

    @Column(name = "description", length = 200)
    private String description;

    @Column(name = "opt_time", nullable = false)
    private Instant optTime;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    protected VehicleTerminalLogEntity() {
    }

    public VehicleTerminalLogEntity(String vin,
                                    String terminalCode,
                                    int optType,
                                    String description,
                                    Instant optTime,
                                    String idempotencyKey) {
        this.vin = vin;
        this.terminalCode = terminalCode;
        this.optType = optType;
        this.description = description;
        this.optTime = optTime;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getId() {
        return id;
    }

    public String getVin() {
        return vin;
    }

    public String getTerminalCode() {
        return terminalCode;
    }

    public int getOptType() {
        return optType;
    }

    public String getDescription() {
        return description;
    }

    public Instant getOptTime() {
        return optTime;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
