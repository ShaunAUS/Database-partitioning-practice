package com.study.partition.api.dto;

import com.study.partition.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 주문 생성 요청 DTO
public record CreateOrderRequest(
        @NotNull Long customerId,
        @NotNull @Positive BigDecimal amount,
        @NotNull OrderStatus status,
        @NotNull LocalDateTime createdAt
) {}
