package com.diluxue.diplus.boot.module.business.process.operation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 工序档案持久化实体，映射表 {@code process_operation}。
 *
 * <p>完整承载 51 项开放业务字段（不含独立多对多表 {@code process_operation_part} 维护的关联部位）；
 * 通过数据库生成列 {@code active_code} 与 {@code active_group_last_key} 兜底全局编码唯一及同分类同组组末工序唯一。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("process_operation")
public class ProcessOperationEntity extends BaseEntity {

    /** 工序主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属工序分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 所属工序组 ID。 */
    @SerializeAsString
    private Long groupId;

    /** 工序编码（留空自动生成 PO 编号，未删除记录全局唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 工序名称。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 繁体名称。 */
    private String nameTw;

    /** 越南名称。 */
    private String nameVi;

    /** 日本名称。 */
    private String nameJa;

    /** 工序代码（原 wp_mark）。 */
    private String operationMark;

    /** 基准单价（非负，最多 4 位小数）。 */
    private BigDecimal benchmarkPrice;

    /** 工序单价（服务端按 benchmarkPrice * workHours 精确计算四舍五入保留 4 位，任一为空置 NULL，系统只读）。 */
    private BigDecimal operationPrice;

    /** 工价（非负，最多 4 位小数）。 */
    private BigDecimal price;

    /** 打单价（非负，最多 2 位小数）。 */
    private BigDecimal dozenPrice;

    /** 工时（非负，最多 6 位小数）。 */
    private BigDecimal workHours;

    /**
     * 工价录入方式（0 单价调整幅度、1 录入单价、2 单价调整比例、3 倍率；默认 1）。
     *
     * @see ProcessEnums.InputPriceType
     */
    private Integer inputPriceType;

    /** 工艺指示。 */
    private String craft;

    /** 工艺指示（英文）。 */
    private String craftEn;

    /** 工艺描述。 */
    private String processDesc;

    /** 前置工序 ID（指向另一条未删除工序，不可指向自身）。 */
    @SerializeAsString
    private Long preOperationId;

    /**
     * 交接点（3 车缝、4 外发加工、5 尾部）。
     *
     * @see ProcessEnums.OperationSendType
     */
    private Integer sendType;

    /**
     * 分组完工（zj 专机、zt 整烫、wc 尾查、bz 包装）。
     *
     * @see ProcessEnums.GroupCompletion
     */
    private String groupCompletion;

    /**
     * 数量来源（0 版单裤筒数量）。
     *
     * @see ProcessEnums.QtySource
     */
    private Integer qtySource;

    /** 止口（非负，最多 2 位小数）。 */
    private BigDecimal seamAllowance;

    /** 用针（非负整数）。 */
    private Integer usingNeedle;

    /** 针数。 */
    private String needleCount;

    /** 面线/底线。 */
    private String upperBottomThread;

    /** 组末工序（同分类同工序组未删除记录最多 1 条为 1）。 */
    private Integer isGroupLast;

    /** 检验工序。 */
    private Integer isInspect;

    /** 整床完工（与整单完工、大包工序、裁剪工序四互斥）。 */
    private Integer isWholeBedComplete;

    /** 整单完工（四标志互斥之一）。 */
    private Integer isWholeOrderComplete;

    /** 裁剪工序（四标志互斥之一）。 */
    private Integer isCut;

    /** 关键工序。 */
    private Integer isKeyOperation;

    /** 最末工序。 */
    private Integer isFinalOperation;

    /** 线外工序。 */
    private Integer isOffline;

    /** 配套裁剪。 */
    private Integer isMatchingCut;

    /** 默认工序（默认 1）。 */
    private Integer isDefaultOperation;

    /** 织造工序。 */
    private Integer isKnitting;

    /** 大包工序（四标志互斥之一）。 */
    private Integer isBigPackage;

    /** 上线工序。 */
    private Integer isOnline;

    /** 编辑单价（默认 1）。 */
    private Integer isEditPrice;

    /** 是否 GST 下发。 */
    private Integer isGstIssued;

    /** 是否有视频。 */
    private Integer hasVideo;

    /** 特殊工序。 */
    private Integer isSpecial;

    /** 生成面料出库单。 */
    private Integer isGenerateFabricOut;

    /** 分类内排序号（升序排列，非负整数）。 */
    private Integer sortOrder;

    /**
     * 启停状态（0 停用、1 启用；默认 1）。
     *
     * @see ProcessEnums.EnableStatus
     */
    private Integer status;

    /**
     * 审核状态（0 未审核、1 已审核；默认 0）。
     *
     * @see ProcessEnums.CheckState
     */
    private Integer checkState;

    /** 审核人用户 ID。 */
    @SerializeAsString
    private Long checkBy;

    /** 审核时间。 */
    private LocalDateTime checkTime;

    /** 备注。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标志（0 有效、1 已删除）。 */
    @TableLogic
    private Integer deleted;
}
