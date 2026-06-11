package com.study.partition.api.dto;

import com.study.partition.domain.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 주문 응답 DTO
public record OrderResponse(
        Long id,
        Long customerId,
        BigDecimal amount,
        String status,
        LocalDateTime createdAt
) {
    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getCustomerId(), o.getAmount(), o.getStatus().name(), o.getCreatedAt());
    }
}
