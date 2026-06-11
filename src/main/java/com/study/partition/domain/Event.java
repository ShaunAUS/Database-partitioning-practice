package com.study.partition.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

// 이벤트 엔티티 - LIST 파티셔닝 (region 기준)
@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "eventsSeq")
    @SequenceGenerator(name = "eventsSeq", sequenceName = "events_id_seq", allocationSize = 1)
    private Long id;

    // 지역 코드 - 파티션 키
    @Column(nullable = false, length = 10)
    private String region;

    // 이벤트 유형
    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    // 이벤트 페이로드
    @Column(length = 500)
    private String payload;

    // 생성일시
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 필수 기본 생성자
    protected Event() {}

    public Event(String region, String eventType, String payload, LocalDateTime createdAt) {
        this.region = region;
        this.eventType = eventType;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getRegion() { return region; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
