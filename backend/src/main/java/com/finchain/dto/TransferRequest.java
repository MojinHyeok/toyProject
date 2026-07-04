package com.finchain.dto;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 송금 요청 DTO
 * POST /api/transfer
 */
@Getter
@NoArgsConstructor
public class TransferRequest {

    @NotBlank(message = "수신자 주소는 필수입니다")
    @Pattern(regexp = "^0x[0-9a-fA-F]{40}$", message = "올바른 이더리움 주소 형식이 아닙니다")
    private String toAddress;

    @NotNull(message = "송금액은 필수입니다")
    @DecimalMin(value = "0.000000000000000001", message = "송금액은 0보다 커야 합니다")
    private BigDecimal amount;
}
