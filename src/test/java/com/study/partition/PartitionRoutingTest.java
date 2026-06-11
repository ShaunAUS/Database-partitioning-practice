package com.study.partition;

import com.study.partition.domain.Event;
import com.study.partition.domain.Metric;
import com.study.partition.domain.Order;
import com.study.partition.domain.OrderStatus;
import com.study.partition.repository.EventRepository;
import com.study.partition.repository.MetricRepository;
import com.study.partition.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PostgreSQL 선언적 파티셔닝 라우팅 통합 테스트.
 * tableoid::regclass::text 를 통해 실제 물리 파티션을 확인한다.
 *
 * 의도적으로 @Transactional 을 생략 — 실제 커밋 흐름 그대로 검증한다.
 * (네이티브 쿼리 실행 전 auto-flush 가 일어나므로 같은 트랜잭션 안에서도
 * tableoid 조회 자체는 가능하지만, 여기서는 커밋까지 포함해 검증한다.)
 * 따라서 테스트 간 데이터가 누적되며, 단언은 누적에 내성 있게 작성되어 있다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PartitionRoutingTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private MetricRepository metricRepository;

    @PersistenceContext
    private EntityManager em;

    // -----------------------------------------------------------------------
    // RANGE 파티셔닝: created_at 기준 월별 파티션
    // -----------------------------------------------------------------------
    @Test
    void rangeRouting() {
        // 2024-02 -> orders_2024_02
        Order feb = orderRepository.save(
                new Order(1L, BigDecimal.valueOf(100), OrderStatus.NEW,
                        LocalDateTime.of(2024, 2, 15, 10, 0)));
        String febPartition = (String) em
                .createNativeQuery("SELECT tableoid::regclass::text FROM orders WHERE id = ?1")
                .setParameter(1, feb.getId())
                .getSingleResult();
        assertThat(febPartition).endsWith("orders_2024_02");

        // 2024-05 -> orders_2024_05
        Order may = orderRepository.save(
                new Order(2L, BigDecimal.valueOf(200), OrderStatus.PAID,
                        LocalDateTime.of(2024, 5, 20, 10, 0)));
        String mayPartition = (String) em
                .createNativeQuery("SELECT tableoid::regclass::text FROM orders WHERE id = ?1")
                .setParameter(1, may.getId())
                .getSingleResult();
        assertThat(mayPartition).endsWith("orders_2024_05");

        // 2024-07 -> 정의된 범위 밖 -> orders_default
        Order jul = orderRepository.save(
                new Order(3L, BigDecimal.valueOf(300), OrderStatus.SHIPPED,
                        LocalDateTime.of(2024, 7, 10, 10, 0)));
        String julPartition = (String) em
                .createNativeQuery("SELECT tableoid::regclass::text FROM orders WHERE id = ?1")
                .setParameter(1, jul.getId())
                .getSingleResult();
        assertThat(julPartition).endsWith("orders_default");
    }

    // -----------------------------------------------------------------------
    // LIST 파티셔닝: region 기준
    // -----------------------------------------------------------------------
    @Test
    void listRouting() {
        // KR -> events_kr
        Event kr = eventRepository.save(
                new Event("KR", "CLICK", "kr-payload",
                        LocalDateTime.of(2024, 1, 1, 0, 0)));
        String krPartition = (String) em
                .createNativeQuery("SELECT tableoid::regclass::text FROM events WHERE id = ?1")
                .setParameter(1, kr.getId())
                .getSingleResult();
        assertThat(krPartition).endsWith("events_kr");

        // JP -> 정의되지 않은 region -> events_default
        Event jp = eventRepository.save(
                new Event("JP", "VIEW", "jp-payload",
                        LocalDateTime.of(2024, 1, 2, 0, 0)));
        String jpPartition = (String) em
                .createNativeQuery("SELECT tableoid::regclass::text FROM events WHERE id = ?1")
                .setParameter(1, jp.getId())
                .getSingleResult();
        assertThat(jpPartition).endsWith("events_default");
    }

    // -----------------------------------------------------------------------
    // HASH 파티셔닝: device_id 기준, MODULUS 4
    // -----------------------------------------------------------------------
    @Test
    void hashRouting() {
        // device_id 1~20 을 저장하면 4개 파티션에 분산되어야 한다
        for (int i = 1; i <= 20; i++) {
            metricRepository.save(new Metric((long) i, (double) i * 1.5,
                    LocalDateTime.of(2024, 1, 1, 0, 0)));
        }

        @SuppressWarnings("unchecked")
        List<String> partitions = em
                .createNativeQuery("SELECT DISTINCT tableoid::regclass::text FROM metrics")
                .getResultList();

        // 모든 파티션 이름은 metrics_p0 / p1 / p2 / p3 중 하나여야 한다
        assertThat(partitions).allSatisfy(p ->
                assertThat(p).matches(".*(metrics_p0|metrics_p1|metrics_p2|metrics_p3)")
        );

        // 20개 행이 최소 2개 이상의 파티션에 분산되어야 한다
        assertThat(partitions.size()).isGreaterThanOrEqualTo(2);

        // 저장된 총 행 수 확인
        assertThat(metricRepository.count()).isGreaterThanOrEqualTo(20);
    }
}
