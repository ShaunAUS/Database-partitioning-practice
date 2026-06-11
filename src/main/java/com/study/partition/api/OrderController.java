package com.study.partition.api;

import com.study.partition.api.dto.CreateOrderRequest;
import com.study.partition.api.dto.OrderResponse;
import com.study.partition.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

// 주문 REST 컨트롤러 - RANGE 파티션 조회/생성
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // 주문 생성 - created_at으로 파티션 결정
    @PostMapping
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest r) {
        return orderService.create(r);
    }

    // 날짜 범위로 주문 조회 - 파티션 프루닝 발생
    @GetMapping
    public List<OrderResponse> range(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return orderService.findByRange(from, to);
    }
}
