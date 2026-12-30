package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 已建档日人力的只读预览。当前班组标准只在工时继承预览返回。
 * @param id 日人力主键
 * @param version 日人力版本
 * @param teamVersion 班组版本
 * @param workDate 工作日期
 * @param people 基础人数
 * @param hours 已保存的每人工时
 * @param inheritHours 当前是否继承
 * @param extraPeople 增员
 * @param extraHours 每人加时
 * @param personHours 已保存的总人时
 * @param teamHours 当前班组标准日工时
 */
@FieldResource(value = "personnelCapacity", purpose = FieldResource.Purpose.OUTPUT, plain = {"id", "version", "teamVersion"})
public record CapacityPlanVO(@SerializeAsString Long id, Integer version, Integer teamVersion,
                             @FieldProperty LocalDate workDate, @FieldProperty Integer people,
                             @FieldProperty @Schema(type = "string") BigDecimal hours,
                             @FieldProperty("hours") Boolean inheritHours,
                             @FieldProperty Integer extraPeople,
                             @FieldProperty @Schema(type = "string") BigDecimal extraHours,
                             @FieldProperty @Schema(type = "string") BigDecimal personHours,
                             @JsonInclude(JsonInclude.Include.NON_NULL)
                             @FieldProperty(resource = "personnelTeam", value = "hours")
                             @Schema(type = "string") BigDecimal teamHours) {}
