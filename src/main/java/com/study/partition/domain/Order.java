package com.study.partition.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

// 주문 엔티티 - RANGE 파티셔닝 (created_at 기준 월별)
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ordersSeq")
    @SequenceGenerator(name = "ordersSeq", sequenceName = "orders_id_seq", allocationSize = 1)
    private Long id;

    // 고객 ID
    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    // 주문 금액
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    // 주문 상태
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    // 생성일시 - 파티션 키
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 필수 기본 생성자
    protected Order() {}

    public Order(Long customerId, BigDecimal amount, OrderStatus status, LocalDateTime createdAt) {
        this.customerId = customerId;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public OrderStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
