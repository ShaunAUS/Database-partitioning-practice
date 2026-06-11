package com.study.partition.repository;

import com.study.partition.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

// 주문 리포지토리 - created_at 범위 조회로 파티션 프루닝 활용
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
}
