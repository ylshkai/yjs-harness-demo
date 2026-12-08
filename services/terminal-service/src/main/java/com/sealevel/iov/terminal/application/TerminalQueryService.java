package com.sealevel.iov.terminal.application;

import com.sealevel.iov.common.BusinessException;
import com.sealevel.iov.common.ErrorCode;
import com.sealevel.iov.common.PageResponse;
import com.sealevel.iov.terminal.api.TerminalView;
import com.sealevel.iov.terminal.domain.TerminalEntity;
import com.sealevel.iov.terminal.domain.TerminalStatus;
import com.sealevel.iov.terminal.infra.TerminalRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TerminalQueryService {

    private final TerminalRepository terminalRepository;

    public TerminalQueryService(TerminalRepository terminalRepository) {
        this.terminalRepository = terminalRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<TerminalView> list(TerminalStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "page 必须 >= 0，size 必须在 1..100");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "code"));
        Page<TerminalEntity> result = status == null
                ? terminalRepository.findAll(pageable)
                : terminalRepository.findByStatus(status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(TerminalView::from).toList(),
                result.getTotalElements(),
                page,
                size
        );
    }

    @Transactional(readOnly = true)
    public TerminalView get(String code) {
        return terminalRepository.findByCode(code)
                .map(TerminalView::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.TERMINAL_NOT_FOUND, "终端不存在: " + code));
    }
}
