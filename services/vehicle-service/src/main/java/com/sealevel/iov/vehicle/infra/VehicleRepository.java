package com.sealevel.iov.vehicle.infra;

import com.sealevel.iov.vehicle.domain.ServiceStatus;
import com.sealevel.iov.vehicle.domain.VehicleEntity;
import com.sealevel.iov.vehicle.domain.VehicleTerminalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<VehicleEntity, Long> {

    Optional<VehicleEntity> findByVin(String vin);

    Page<VehicleEntity> findByServiceStatus(ServiceStatus status, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalCode = :terminalCode,
                   v.terminalBindStatus = :binding,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalBindStatus = :unbound
               and v.terminalCode is null
            """)
    int startBind(@Param("vin") String vin,
                  @Param("terminalCode") String terminalCode,
                  @Param("binding") VehicleTerminalStatus binding,
                  @Param("unbound") VehicleTerminalStatus unbound,
                  @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalBindStatus = :bound,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalCode = :terminalCode
               and v.terminalBindStatus = :binding
            """)
    int confirmBind(@Param("vin") String vin,
                    @Param("terminalCode") String terminalCode,
                    @Param("bound") VehicleTerminalStatus bound,
                    @Param("binding") VehicleTerminalStatus binding,
                    @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalCode = null,
                   v.terminalBindStatus = :unbound,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalCode = :terminalCode
               and v.terminalBindStatus = :binding
            """)
    int cancelBind(@Param("vin") String vin,
                   @Param("terminalCode") String terminalCode,
                   @Param("unbound") VehicleTerminalStatus unbound,
                   @Param("binding") VehicleTerminalStatus binding,
                   @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalBindStatus = :unbinding,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalBindStatus = :bound
               and v.terminalCode is not null
            """)
    int startUnbind(@Param("vin") String vin,
                    @Param("unbinding") VehicleTerminalStatus unbinding,
                    @Param("bound") VehicleTerminalStatus bound,
                    @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalCode = null,
                   v.terminalBindStatus = :unbound,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalBindStatus = :unbinding
            """)
    int confirmUnbind(@Param("vin") String vin,
                      @Param("unbound") VehicleTerminalStatus unbound,
                      @Param("unbinding") VehicleTerminalStatus unbinding,
                      @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update VehicleEntity v
               set v.terminalBindStatus = :bound,
                   v.updatedAt = :now,
                   v.version = v.version + 1
             where v.vin = :vin
               and v.terminalBindStatus = :unbinding
            """)
    int cancelUnbind(@Param("vin") String vin,
                     @Param("bound") VehicleTerminalStatus bound,
                     @Param("unbinding") VehicleTerminalStatus unbinding,
                     @Param("now") Instant now);

    boolean existsByVin(String vin);

    boolean existsByMachineCode(String machineCode);
}
