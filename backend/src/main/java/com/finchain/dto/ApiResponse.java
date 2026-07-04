package com.finchain.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 공통 API 응답 래퍼
 *
 * 모든 API 응답을 통일된 형태로 반환:
 * {
 *   "success": true,
 *   "message": "송금이 완료되었습니다",
 *   "data": { ... }
 * }
 */
@Getter
@AllArgsConstructor
public class ApiResponse<T> {

    private boolean success;
    private String message;
    private T data;

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null);
    }
}
