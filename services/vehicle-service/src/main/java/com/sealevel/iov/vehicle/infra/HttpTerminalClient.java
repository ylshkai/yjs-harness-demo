package com.sealevel.iov.vehicle.infra;

import com.sealevel.iov.common.ApiResponse;
import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.common.TraceContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpTerminalClient implements TerminalClient {

    private static final ParameterizedTypeReference<ApiResponse<TerminalOperationResult>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public HttpTerminalClient(RestClient terminalRestClient) {
        this.restClient = terminalRestClient;
    }

    @Override
    public TerminalOperationResult bind(String terminalCode, String requestId, String vin) {
        return call("/internal/v1/terminals/{code}/bind", terminalCode,
                new TerminalOperationPayload(requestId, vin), "bind");
    }

    @Override
    public TerminalOperationResult unbind(String terminalCode, String requestId, String vin) {
        return call("/internal/v1/terminals/{code}/unbind", terminalCode,
                new TerminalOperationPayload(requestId, vin), "unbind");
    }

    private TerminalOperationResult call(String path,
                                         String terminalCode,
                                         TerminalOperationPayload payload,
                                         String operation) {
        try {
            ApiResponse<TerminalOperationResult> response = restClient.post()
                    .uri(path, terminalCode)
                    .header("X-Request-Id", TraceContext.current())
                    .body(payload)
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !"0".equals(response.code()) || response.data() == null) {
                throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE,
                        "终端服务返回非法响应: " + operation);
            }
            return response.data();
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 404) {
                throw new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + terminalCode);
            }
            if (status == 409) {
                throw new BusinessException(ErrorCode.TERMINAL_UNAVAILABLE, "终端不可用: " + terminalCode);
            }
            throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE,
                    "终端服务调用失败(" + status + "): " + terminalCode);
        } catch (ResourceAccessException ex) {
            throw new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE,
                    "终端服务连接失败: " + terminalCode);
        }
    }

    private record TerminalOperationPayload(String requestId, String vin) {
    }
}
