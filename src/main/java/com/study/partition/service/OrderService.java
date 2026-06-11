package com.study.partition.service;

import com.study.partition.api.dto.CreateOrderRequest;
import com.study.partition.api.dto.OrderResponse;
import com.study.partition.domain.Order;
import com.study.partition.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// 주문 서비스 - RANGE 파티션 조회 및 생성
@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    // 주문 생성 - PostgreSQL이 created_at 기준으로 파티션 라우팅
    @Transactional
    public OrderResponse create(CreateOrderRequest r) {
        Order saved = orderRepository.save(
                new Order(r.customerId(), r.amount(), r.status(), r.createdAt())
        );
        return OrderResponse.from(saved);
    }

    // 날짜 범위 조회 - 파티션 프루닝으로 해당 파티션만 스캔
    @Transactional(readOnly = true)
    public List<OrderResponse> findByRange(LocalDateTime from, LocalDateTime to) {
        return orderRepository.findByCreatedAtBetween(from, to)
                .stream()
                .map(OrderResponse::from)
                .toList();
    }
}
