package com.study.partition.api;

import com.study.partition.api.dto.PartitionCount;
import com.study.partition.service.DemoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// 데모 REST 컨트롤러 - 시드/분포/EXPLAIN 엔드포인트
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoService demoService;

    public DemoController(DemoService demoService) {
        this.demoService = demoService;
    }

    // 샘플 데이터 삽입
    @PostMapping("/seed")
    public Map<String, Integer> seed(@RequestParam(defaultValue = "300") int count) {
        return demoService.seed(count);
    }

    // 파티션별 행 분포 조회
    @GetMapping("/distribution/{table}")
    public List<PartitionCount> distribution(@PathVariable String table) {
        return demoService.distribution(table);
    }

    // EXPLAIN: created_at 범위 -> 파티션 프루닝 (일부만 스캔)
    @GetMapping("/explain/pruned")
    public List<String> pruned(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return demoService.explainPruned(from, to);
    }

    // EXPLAIN: customer_id 조건 -> 파티션 키 아님, 전체 파티션 풀스캔
    @GetMapping("/explain/full")
    public List<String> full(@RequestParam(defaultValue = "1") Long customerId) {
        return demoService.explainFull(customerId);
    }

    // EXPLAIN: id 단독 조건 -> PK 일부여도 파티션 키 아님, 전체 파티션 스캔 (JPA findById의 함정)
    @GetMapping("/explain/by-id")
    public List<String> byId(@RequestParam(defaultValue = "1") Long id) {
        return demoService.explainById(id);
    }
}
