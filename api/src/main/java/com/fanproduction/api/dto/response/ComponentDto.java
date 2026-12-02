package com.fanproduction.api.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComponentDto {
    private Long id;
    private Long classId;
    private String className;
    private String name;
    private String designation;
    /** Внутренний артикул: CMP-/MAT- (US10.7.15). */
    private String article;

    private String vendorCode;
    private Long unitId;
    private String unitCode;
    private String unitName;
    private String description;
    private Map<String, Object> technicalSpecs;
    private Double weightKg;
    private String material;
    private LocalDateTime createdAt;
    private String createdBy;
}
