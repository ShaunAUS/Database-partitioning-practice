package com.study.partition.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

// 메트릭 엔티티 - HASH 파티셔닝 (device_id 기준, modulus 4)
@Entity
@Table(name = "metrics")
public class Metric {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "metricsSeq")
    @SequenceGenerator(name = "metricsSeq", sequenceName = "metrics_id_seq", allocationSize = 1)
    private Long id;

    // 디바이스 ID - 파티션 키
    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    // 측정값
    @Column(name = "metric_value", nullable = false)
    private double metricValue;

    // 생성일시
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 필수 기본 생성자
    protected Metric() {}

    public Metric(Long deviceId, double metricValue, LocalDateTime createdAt) {
        this.deviceId = deviceId;
        this.metricValue = metricValue;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getDeviceId() { return deviceId; }
    public double getMetricValue() { return metricValue; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
