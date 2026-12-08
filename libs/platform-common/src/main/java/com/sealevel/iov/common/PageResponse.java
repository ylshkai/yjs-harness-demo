package com.sealevel.iov.common;

import java.util.List;

/**
 * List endpoints always return a page object, never a bare array.
 */
public record PageResponse<T>(
        List<T> content,
        long total,
        int page,
        int size
) {
}
