package com.study.partition.api.dto;

// 파티션별 행 수 DTO
public record PartitionCount(
        String partition,
        long rowCount
) {}
