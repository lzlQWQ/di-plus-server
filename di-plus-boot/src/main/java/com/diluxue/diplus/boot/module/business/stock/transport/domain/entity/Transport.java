package com.diluxue.diplus.boot.module.business.stock.transport.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存管理 · 预约与装运任务
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_transport")
public class Transport extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    private Long id;
    /** 调运单号。 */
    private String number;
    /** 建档部门。 */
    private Long departmentId;
    /** 任务类型，持久化 {@link TransportService.Kind} 代码。 */
    private String kind;
    /** 流程状态，持久化 {@link TransportService.State} 代码。 */
    private String status;
    /** 计划日期。 */
    private LocalDate date;
    /** 成品仓库。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long warehouseId;
    /** 作业地点或目的地。 */
    private String destination;
    /** 预约号、柜号或航班。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reference;
    /** 作业班次与设备。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String crew;
    /** 空运附件。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long fileId;
    /** 作业说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 已转入库单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long stockDocumentId;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;
    /** 仅经页面设计服务保存的动态值。 */
    @TableField(exist = false)
    private Map<String, List<String>> extensions;
    /** 明细工作簿只使用已复核单头下的行。 */
    @TableField(exist = false)
    private List<TransportLine> lines;
}
