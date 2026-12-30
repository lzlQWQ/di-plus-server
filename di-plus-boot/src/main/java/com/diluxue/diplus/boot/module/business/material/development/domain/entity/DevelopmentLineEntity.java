package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 开发单独占明细，来源只能由待开发列表转入，同一临时档案对应唯一明细。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_development_line")
public class DevelopmentLineEntity extends BaseEntity {
    /** 供逐行操作及动态列引用的稳定主键。 */
    @TableId
    private Long id;
    /** 开发单归属，不允许跨单替换。 */
    private Long developmentId;
    /** 临时档案主键。 */
    private Long temporaryId;
    /** 用户勾选转单顺序。 */
    private Integer sortOrder;
    /** 质量决策，见 {@link DevelopmentDecision}。 */
    private String qualityState;
    /** 质量驳回意见，通过后清空。 */
    private String qualityReason;
    /** 质量通过人，驳回时不保留。 */
    private Long qualityBy;
    /** 质量通过时间，按系统业务时区记录。 */
    private LocalDateTime qualityTime;
    /** 颜色决策，见 {@link DevelopmentDecision}。 */
    private String colorState;
    /** 颜色驳回意见，通过后清空。 */
    private String colorReason;
    /** 颜色通过人，驳回时不保留。 */
    private Long colorBy;
    /** 颜色通过时间，按系统业务时区记录。 */
    private LocalDateTime colorTime;
    /** 价格决策，见 {@link DevelopmentDecision}。 */
    private String priceState;
    /** 价格驳回意见，通过后清空。 */
    private String priceReason;
    /** 价格通过人，驳回时不保留。 */
    private Long priceBy;
    /** 价格通过时间，按系统业务时区记录。 */
    private LocalDateTime priceTime;
    /** 经原面料服务创建的正式档案，未建档时为空。 */
    private Long materialId;
    /** 逐行审批、驳回和正式建档的并发校验。 */
    @Version
    private Integer version;
    /** 批量复核后的原始资料，仅供本次业务调用。 */
    @TableField(exist = false)
    private DevelopmentTemporaryEntity source;
    /** 已按正式面料范围复核的当前关联，未转正时为空。 */
    @TableField(exist = false)
    private MaterialItemEntity material;
}
