package com.diluxue.diplus.boot.module.business.schedule.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;

/**
 * 同一条有权排产记录的加工厂、生产线名称。仅供批量投影使用。
 * @author Codex
 * @since 2026/12/28
 */
@Data
public class ScheduleLineBO {
    /** 原排产记录主键。 */
    @SerializeAsString
    private Long id;
    /** 读取标签时的工厂，供并发修改时核对。 */
    @SerializeAsString
    private Long factoryId;
    /** 读取标签时的生产线。 */
    @SerializeAsString
    private Long lineId;
    /** 仍符合原选择条件的加工厂名称。 */
    private String factoryName;
    /** 仅当产线归属匹配且未删除时可用。 */
    private String lineName;
}
