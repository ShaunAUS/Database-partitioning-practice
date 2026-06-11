package com.study.partition.repository;

import com.study.partition.domain.Metric;
import org.springframework.data.jpa.repository.JpaRepository;

// 메트릭 리포지토리 - HASH 파티션, 기본 CRUD만 사용
public interface MetricRepository extends JpaRepository<Metric, Long> {
}
