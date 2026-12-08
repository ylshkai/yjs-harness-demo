package com.sealevel.iov.terminal.infra;

import com.sealevel.iov.terminal.domain.TerminalEntity;
import com.sealevel.iov.terminal.domain.TerminalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface TerminalRepository extends JpaRepository<TerminalEntity, Long> {

    Optional<TerminalEntity> findByCode(String code);

    Page<TerminalEntity> findByStatus(TerminalStatus status, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TerminalEntity t
               set t.status = :bound,
                   t.vehicleVin = :vin,
                   t.updatedAt = :now,
                   t.version = t.version + 1
             where t.code = :code
               and t.status = :available
            """)
    int bindIfAvailable(@Param("code") String code,
                        @Param("vin") String vin,
                        @Param("bound") TerminalStatus bound,
                        @Param("available") TerminalStatus available,
                        @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TerminalEntity t
               set t.status = :available,
                   t.vehicleVin = null,
                   t.updatedAt = :now,
                   t.version = t.version + 1
             where t.code = :code
               and t.status = :bound
               and t.vehicleVin = :vin
            """)
    int unbindIfBoundTo(@Param("code") String code,
                        @Param("vin") String vin,
                        @Param("bound") TerminalStatus bound,
                        @Param("available") TerminalStatus available,
                        @Param("now") Instant now);
}
