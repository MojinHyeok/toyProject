package com.finchain.dto;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 입금 요청 DTO
 * POST /api/deposit
 */
@Getter
@NoArgsConstructor
public class DepositRequest {

    @NotNull(message = "입금액은 필수입니다")
    @DecimalMin(value = "0.000000000000000001", message = "입금액은 0보다 커야 합니다")
    private BigDecimal amount;
}
