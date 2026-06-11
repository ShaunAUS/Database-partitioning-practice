package com.study.partition.repository;

import com.study.partition.domain.Event;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 이벤트 리포지토리 - region별 LIST 파티션 조회
public interface EventRepository extends JpaRepository<Event, Long> {

    List<Event> findByRegion(String region);
}
