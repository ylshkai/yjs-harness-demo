package com.sealevel.iov.vehicle.api;

import com.sealevel.iov.common.ApiResponse;
import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.common.PageResponse;
import com.sealevel.iov.vehicle.application.VehicleBindingService;
import com.sealevel.iov.vehicle.application.VehicleCommandService;
import com.sealevel.iov.vehicle.application.VehicleCreateResult;
import com.sealevel.iov.vehicle.application.VehicleQueryService;
import com.sealevel.iov.vehicle.domain.ServiceStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/vehicles")
public class VehicleController {

    private final VehicleQueryService queryService;
    private final VehicleBindingService bindingService;
    private final VehicleCommandService commandService;

    public VehicleController(VehicleQueryService queryService,
                             VehicleBindingService bindingService,
                             VehicleCommandService commandService) {
        this.queryService = queryService;
        this.bindingService = bindingService;
        this.commandService = commandService;
    }

    @Operation(operationId = "listVehicles")
    @GetMapping
    public ApiResponse<PageResponse<VehicleView>> list(
            @RequestParam(required = false) String serviceStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(queryService.list(parseServiceStatus(serviceStatus), page, size));
    }

    @Operation(operationId = "getVehicle")
    @GetMapping("/{vin}")
    public ApiResponse<VehicleView> get(@PathVariable String vin) {
        return ApiResponse.ok(queryService.get(vin));
    }

    @Operation(operationId = "createVehicle")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201", description = "Vehicle created"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "Vehicle already exists with the same data")
    })
    @PutMapping("/{vin}")
    public ResponseEntity<ApiResponse<VehicleView>> createOrGet(
            @PathVariable String vin,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateVehicleRequest request) {
        if (idempotencyKey.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "Idempotency-Key must not be blank");
        }
        VehicleCreateResult result = commandService.createOrGet(vin, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.ok(result.view()));
    }

    @Operation(operationId = "listTerminalHistory")
    @GetMapping("/{vin}/terminal-history")
    public ApiResponse<List<TerminalChangeView>> history(@PathVariable String vin) {
        return ApiResponse.ok(queryService.history(vin));
    }

    @Operation(operationId = "bindTerminal")
    @PutMapping("/{vin}/terminal")
    public ApiResponse<VehicleView> bind(@PathVariable String vin,
                                         @RequestHeader("Idempotency-Key") String idempotencyKey,
                                         @Valid @RequestBody BindTerminalRequest request) {
        return ApiResponse.ok(bindingService.bind(vin, request.terminalCode(), idempotencyKey));
    }

    @Operation(operationId = "unbindTerminal")
    @DeleteMapping("/{vin}/terminal")
    public ApiResponse<VehicleView> unbind(@PathVariable String vin,
                                           @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ApiResponse.ok(bindingService.unbind(vin, idempotencyKey));
    }

    private ServiceStatus parseServiceStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ServiceStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.INVALID_PARAM,
                    "serviceStatus must be one of NOT_OPEN / HAS_OPENED / SUSPENDED / EXPIRE");
        }
    }
}
