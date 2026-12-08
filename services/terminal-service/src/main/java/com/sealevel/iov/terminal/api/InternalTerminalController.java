package com.sealevel.iov.terminal.api;

import com.sealevel.iov.common.ApiResponse;
import com.sealevel.iov.terminal.application.TerminalBindingService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal endpoints are only reachable from the service network.
 * Idempotency is carried by requestId in the body.
 */
@RestController
@RequestMapping("/internal/v1/terminals")
public class InternalTerminalController {

    private final TerminalBindingService bindingService;

    public InternalTerminalController(TerminalBindingService bindingService) {
        this.bindingService = bindingService;
    }

    @Operation(operationId = "bindTerminalInternal")
    @PostMapping("/{code}/bind")
    public ApiResponse<TerminalOperationResponse> bind(@PathVariable String code,
                                                       @Valid @RequestBody TerminalOperationRequest request) {
        return ApiResponse.ok(bindingService.bind(code, request.requestId(), request.vin()));
    }

    @Operation(operationId = "unbindTerminalInternal")
    @PostMapping("/{code}/unbind")
    public ApiResponse<TerminalOperationResponse> unbind(@PathVariable String code,
                                                         @Valid @RequestBody TerminalOperationRequest request) {
        return ApiResponse.ok(bindingService.unbind(code, request.requestId(), request.vin()));
    }
}
