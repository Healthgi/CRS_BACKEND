package com.example.crs.dto;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActivityReportPageResponseDTO {
    private List<Map<String, Object>> content;
    private long totalElements;
    private int totalPages;
    private int page;
    private int size;
}
