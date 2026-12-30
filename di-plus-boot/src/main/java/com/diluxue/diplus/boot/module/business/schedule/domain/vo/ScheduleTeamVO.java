package com.diluxue.diplus.boot.module.business.schedule.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;

/**
 * 产线日容量与已授权班组人力对照，不暴露其他班组及产线的主键。
 * @param source 同日班组人力
 * @param target 同日生产线容量
 * @param linked 当前产线是否已使用该条日人力
 */
@FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.OUTPUT)
public record ScheduleTeamVO(@FieldProperty(resource = "personnelCapacity", value = "teamId") CapacityPlanVO source,
                             @FieldProperty("capacity") ScheduleCapacityVO target,
                             @FieldProperty("workers") boolean linked) {}
