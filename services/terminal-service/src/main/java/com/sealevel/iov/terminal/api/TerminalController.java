package com.sealevel.iov.terminal.api;

import com.sealevel.iov.common.ApiResponse;
import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.common.PageResponse;
import com.sealevel.iov.terminal.application.TerminalQueryService;
import com.sealevel.iov.terminal.domain.TerminalStatus;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/terminals")
public class TerminalController {

    private final TerminalQueryService queryService;

    public TerminalController(TerminalQueryService queryService) {
        this.queryService = queryService;
    }

    @Operation(operationId = "listTerminals")
    @GetMapping
    public ApiResponse<PageResponse<TerminalView>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(queryService.list(parseStatus(status), page, size));
    }

    @Operation(operationId = "getTerminal")
    @GetMapping("/{code}")
    public ApiResponse<TerminalView> get(@PathVariable String code) {
        return ApiResponse.ok(queryService.get(code));
    }

    private TerminalStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return TerminalStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.INVALID_PARAM,
                    "status must be one of AVAILABLE / BOUND / DISABLED");
        }
    }
}
