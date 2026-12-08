package com.sealevel.iov.vehicle.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.vehicle.api.VehicleView;
import com.sealevel.iov.vehicle.domain.BindingOperation;
import com.sealevel.iov.vehicle.domain.IdempotencyRecordEntity;
import com.sealevel.iov.vehicle.domain.IdempotencyStatus;
import com.sealevel.iov.vehicle.domain.VehicleEntity;
import com.sealevel.iov.vehicle.domain.VehicleTerminalLogEntity;
import com.sealevel.iov.vehicle.domain.VehicleTerminalStatus;
import com.sealevel.iov.vehicle.infra.IdempotencyRecordRepository;
import com.sealevel.iov.vehicle.infra.VehicleRepository;
import com.sealevel.iov.vehicle.infra.VehicleTerminalLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Local transaction boundary only. Remote calls must stay in VehicleBindingService,
 * outside these methods.
 */
@Service
public class VehicleBindingTxService {

    private final VehicleRepository vehicleRepository;
    private final IdempotencyRecordRepository idempotencyRepository;
    private final VehicleTerminalLogRepository logRepository;
    private final ObjectMapper objectMapper;

    public VehicleBindingTxService(VehicleRepository vehicleRepository,
                                   IdempotencyRecordRepository idempotencyRepository,
                                   VehicleTerminalLogRepository logRepository,
                                   ObjectMapper objectMapper) {
        this.vehicleRepository = vehicleRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.logRepository = logRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BindingPreparation beginBind(String vin, String terminalCode, String idempotencyKey) {
        String hash = requestHash(BindingOperation.BIND, vin, terminalCode);
        Optional<BindingPreparation> replay = replayIfSucceeded(idempotencyKey, BindingOperation.BIND, hash);
        if (replay.isPresent()) {
            return replay.get();
        }

        VehicleEntity vehicle = requireVehicle(vin);
        if (vehicle.getTerminalBindStatus() == VehicleTerminalStatus.BOUND) {
            throw new BusinessException(ErrorCode.VEHICLE_ALREADY_BOUND, "车辆已绑定终端: " + vin);
        }
        if (vehicle.getTerminalBindStatus() != VehicleTerminalStatus.UNBOUND) {
            throw new BusinessException(ErrorCode.VEHICLE_STATE_CONFLICT,
                    "车辆当前状态不允许绑定: " + vehicle.getTerminalBindStatus());
        }

        startIdempotency(idempotencyKey, BindingOperation.BIND, hash);
        int updated = vehicleRepository.startBind(vin, terminalCode, VehicleTerminalStatus.BINDING,
                VehicleTerminalStatus.UNBOUND, Instant.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.VEHICLE_STATE_CONFLICT, "车辆状态已被并发修改: " + vin);
        }
        return BindingPreparation.started(terminalCode, terminalRequestId("bind", vin, idempotencyKey));
    }

    @Transactional
    public BindingPreparation beginUnbind(String vin, String idempotencyKey) {
        String hash = requestHash(BindingOperation.UNBIND, vin, "");
        Optional<BindingPreparation> replay = replayIfSucceeded(idempotencyKey, BindingOperation.UNBIND, hash);
        if (replay.isPresent()) {
            return replay.get();
        }

        VehicleEntity vehicle = requireVehicle(vin);
        if (vehicle.getTerminalBindStatus() == VehicleTerminalStatus.UNBOUND) {
            VehicleView view = VehicleView.from(vehicle);
            startIdempotency(idempotencyKey, BindingOperation.UNBIND, hash);
            complete(idempotencyKey, view);
            return BindingPreparation.replayed(view);
        }
        if (vehicle.getTerminalBindStatus() != VehicleTerminalStatus.BOUND || vehicle.getTerminalCode() == null) {
            throw new BusinessException(ErrorCode.VEHICLE_NOT_BOUND,
                    "车辆未处于可解绑状态: " + vehicle.getTerminalBindStatus());
        }

        startIdempotency(idempotencyKey, BindingOperation.UNBIND, hash);
        int updated = vehicleRepository.startUnbind(vin, VehicleTerminalStatus.UNBINDING,
                VehicleTerminalStatus.BOUND, Instant.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.VEHICLE_STATE_CONFLICT, "车辆状态已被并发修改: " + vin);
        }
        return BindingPreparation.started(vehicle.getTerminalCode(),
                terminalRequestId("unbind", vin, idempotencyKey));
    }

    @Transactional
    public VehicleView confirmBind(BindingPreparation preparation, String vin, String idempotencyKey) {
        int updated = vehicleRepository.confirmBind(vin, preparation.terminalCode(),
                VehicleTerminalStatus.BOUND, VehicleTerminalStatus.BINDING, Instant.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.VEHICLE_STATE_CONFLICT, "确认绑定时车辆状态已变化: " + vin);
        }
        VehicleView view = currentView(vin);
        logRepository.save(new VehicleTerminalLogEntity(
                vin, preparation.terminalCode(), 1, "绑定终端", Instant.now(), idempotencyKey));
        complete(idempotencyKey, view);
        return view;
    }

    @Transactional
    public VehicleView confirmUnbind(BindingPreparation preparation, String vin, String idempotencyKey) {
        int updated = vehicleRepository.confirmUnbind(vin, VehicleTerminalStatus.UNBOUND,
                VehicleTerminalStatus.UNBINDING, Instant.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.VEHICLE_STATE_CONFLICT, "确认解绑时车辆状态已变化: " + vin);
        }
        VehicleView view = currentView(vin);
        logRepository.save(new VehicleTerminalLogEntity(
                vin, preparation.terminalCode(), 2, "解绑终端", Instant.now(), idempotencyKey));
        complete(idempotencyKey, view);
        return view;
    }

    @Transactional
    public void failBind(BindingPreparation preparation, String vin, String idempotencyKey) {
        vehicleRepository.cancelBind(vin, preparation.terminalCode(), VehicleTerminalStatus.UNBOUND,
                VehicleTerminalStatus.BINDING, Instant.now());
        failIdempotency(idempotencyKey);
    }

    @Transactional
    public void failUnbind(BindingPreparation preparation, String vin, String idempotencyKey) {
        vehicleRepository.cancelUnbind(vin, VehicleTerminalStatus.BOUND,
                VehicleTerminalStatus.UNBINDING, Instant.now());
        failIdempotency(idempotencyKey);
    }

    private Optional<BindingPreparation> replayIfSucceeded(String idempotencyKey,
                                                           BindingOperation operation,
                                                           String hash) {
        Optional<IdempotencyRecordEntity> existing = idempotencyRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        IdempotencyRecordEntity record = existing.get();
        if (record.getOperation() != operation || !record.getRequestHash().equals(hash)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED, "幂等键已用于不同请求: " + idempotencyKey);
        }
        if (record.getStatus() == IdempotencyStatus.IN_PROGRESS) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_IN_PROGRESS, "请求处理中，请勿重复提交");
        }
        if (record.getStatus() == IdempotencyStatus.FAILED) {
            idempotencyRepository.delete(record);
            idempotencyRepository.flush();
            return Optional.empty();
        }
        return Optional.of(BindingPreparation.replayed(readView(record.getResponseJson())));
    }

    private void startIdempotency(String key, BindingOperation operation, String hash) {
        idempotencyRepository.saveAndFlush(new IdempotencyRecordEntity(
                key, operation, hash, Instant.now()));
    }

    private void complete(String key, VehicleView view) {
        IdempotencyRecordEntity record = idempotencyRepository.findByIdempotencyKey(key)
                .orElseThrow(() -> new BusinessException(ErrorCode.INTERNAL_ERROR, "幂等记录丢失: " + key));
        try {
            record.succeed(objectMapper.writeValueAsString(view), Instant.now());
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "幂等响应序列化失败");
        }
        idempotencyRepository.save(record);
    }

    private void failIdempotency(String key) {
        idempotencyRepository.findByIdempotencyKey(key).ifPresent(record -> {
            record.fail(Instant.now());
            idempotencyRepository.save(record);
        });
    }

    private VehicleView readView(String json) {
        try {
            return objectMapper.readValue(json, VehicleView.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "幂等响应反序列化失败");
        }
    }

    private VehicleView currentView(String vin) {
        return VehicleView.from(requireVehicle(vin));
    }

    private VehicleEntity requireVehicle(String vin) {
        return vehicleRepository.findByVin(vin)
                .orElseThrow(() -> new BusinessException(ErrorCode.VEHICLE_NOT_FOUND, "车辆不存在: " + vin));
    }

    private String requestHash(BindingOperation operation, String vin, String terminalCode) {
        return operation.name() + "|" + vin + "|" + terminalCode;
    }

    private String terminalRequestId(String operation, String vin, String idempotencyKey) {
        return operation + ":" + vin + ":" + idempotencyKey;
    }
}
