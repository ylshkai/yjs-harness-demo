package com.sealevel.iov.vehicle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "vehicle")
public class VehicleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vin", nullable = false, unique = true, length = 32)
    private String vin;

    @Column(name = "machine_code", nullable = false, unique = true, length = 32)
    private String machineCode;

    @Column(name = "model", nullable = false, length = 64)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_status", nullable = false, length = 16)
    private SaleStatus saleStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_status", nullable = false, length = 16)
    private ServiceStatus serviceStatus;

    @Column(name = "terminal_code", length = 64)
    private String terminalCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "terminal_bind_status", nullable = false, length = 16)
    private VehicleTerminalStatus terminalBindStatus;

    @Column(name = "online_status", nullable = false)
    private int onlineStatus;

    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VehicleEntity() {
    }

    public Long getId() {
        return id;
    }

    public String getVin() {
        return vin;
    }

    public String getMachineCode() {
        return machineCode;
    }

    public String getModel() {
        return model;
    }

    public SaleStatus getSaleStatus() {
        return saleStatus;
    }

    public ServiceStatus getServiceStatus() {
        return serviceStatus;
    }

    public String getTerminalCode() {
        return terminalCode;
    }

    public VehicleTerminalStatus getTerminalBindStatus() {
        return terminalBindStatus;
    }

    public int getOnlineStatus() {
        return onlineStatus;
    }

    public long getVersion() {
        return version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static VehicleEntity create(String vin,
                                       String machineCode,
                                       String model,
                                       SaleStatus saleStatus,
                                       ServiceStatus serviceStatus,
                                       Instant now) {
        VehicleEntity vehicle = new VehicleEntity();
        vehicle.vin = vin;
        vehicle.machineCode = machineCode;
        vehicle.model = model;
        vehicle.saleStatus = saleStatus;
        vehicle.serviceStatus = serviceStatus;
        vehicle.terminalCode = null;
        vehicle.terminalBindStatus = VehicleTerminalStatus.UNBOUND;
        vehicle.onlineStatus = 0;
        vehicle.version = 0;
        vehicle.updatedAt = now;
        return vehicle;
    }
}
