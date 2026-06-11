package com.study.partition.service;

import com.study.partition.api.dto.PartitionCount;
import com.study.partition.domain.Event;
import com.study.partition.domain.Metric;
import com.study.partition.domain.Order;
import com.study.partition.domain.OrderStatus;
import com.study.partition.repository.EventRepository;
import com.study.partition.repository.MetricRepository;
import com.study.partition.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 데모 서비스 - 시드 데이터 생성, 파티션 분포 조회, EXPLAIN 실행
@Service
public class DemoService {

    private final OrderRepository orderRepository;
    private final EventRepository eventRepository;
    private final MetricRepository metricRepository;

    @PersistenceContext
    private EntityManager em;

    public DemoService(OrderRepository orderRepository,
                       EventRepository eventRepository,
                       MetricRepository metricRepository) {
        this.orderRepository = orderRepository;
        this.eventRepository = eventRepository;
        this.metricRepository = metricRepository;
    }

    // count개의 샘플 데이터 삽입 - 각 파티션에 고루 분포
    @Transactional
    public Map<String, Integer> seed(int count) {
        for (int i = 0; i < count; i++) {
            // orders: month 7 -> orders_default (정의된 범위 밖)
            int month = (i % 50 == 0) ? 7 : (i % 6) + 1;
            LocalDateTime createdAt = LocalDateTime.of(2024, month, (i % 27) + 1, 10, 0);
            long customerId = (i % 1000) + 1;
            BigDecimal amount = BigDecimal.valueOf(10 + (i % 100));
            OrderStatus status = OrderStatus.values()[i % 4];
            orderRepository.save(new Order(customerId, amount, status, createdAt));

            // events: JP -> events_default
            String region = (i % 7 == 0) ? "JP" : new String[]{"KR", "US", "EU"}[i % 3];
            String type = new String[]{"CLICK", "VIEW", "BUY"}[i % 3];
            LocalDateTime evtCreatedAt = LocalDateTime.of(2024, 1, 1, 0, 0).plusMinutes(i);
            eventRepository.save(new Event(region, type, "evt-" + i, evtCreatedAt));

            // metrics: device_id를 hash해서 4개 파티션 중 하나로 라우팅
            long deviceId = (long) ((i * 7) % 10000);
            double v = (double) (i % 500);
            metricRepository.save(new Metric(deviceId, v, createdAt));
        }
        return Map.of("orders", count, "events", count, "metrics", count);
    }

    // 테이블별 파티션 행 분포 조회 (tableoid::regclass 활용)
    @Transactional(readOnly = true)
    public List<PartitionCount> distribution(String table) {
        if (!Set.of("orders", "events", "metrics").contains(table)) {
            throw new IllegalArgumentException("unknown table: " + table);
        }
        String sql = "SELECT tableoid::regclass::text AS partition, count(*) AS cnt FROM " + table + " GROUP BY 1 ORDER BY 1";
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery(sql).getResultList();
        return rows.stream()
                .map(r -> new PartitionCount((String) r[0], ((Number) r[1]).longValue()))
                .toList();
    }

    // EXPLAIN - created_at 범위 조건 -> 파티션 프루닝 (일부 파티션만 스캔)
    @Transactional(readOnly = true)
    public List<String> explainPruned(LocalDateTime from, LocalDateTime to) {
        String sql = "EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM orders WHERE created_at BETWEEN ?1 AND ?2";
        @SuppressWarnings("unchecked")
        List<String> rows = em.createNativeQuery(sql)
                .setParameter(1, from)
                .setParameter(2, to)
                .getResultList();
        return rows;
    }

    // EXPLAIN - customer_id 조건 -> 파티션 키가 아니므로 전체 파티션 스캔
    @Transactional(readOnly = true)
    public List<String> explainFull(Long customerId) {
        String sql = "EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM orders WHERE customer_id = ?1";
        @SuppressWarnings("unchecked")
        List<String> rows = em.createNativeQuery(sql)
                .setParameter(1, customerId)
                .getResultList();
        return rows;
    }

    // EXPLAIN - id 단독 조건 -> id는 PK 일부지만 파티션 키가 아니므로 전체 파티션 스캔.
    // JPA findById(), Hibernate가 생성하는 UPDATE/DELETE ... WHERE id=? 와 동일한 패턴.
    @Transactional(readOnly = true)
    public List<String> explainById(Long id) {
        String sql = "EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM orders WHERE id = ?1";
        @SuppressWarnings("unchecked")
        List<String> rows = em.createNativeQuery(sql)
                .setParameter(1, id)
                .getResultList();
        return rows;
    }
}
