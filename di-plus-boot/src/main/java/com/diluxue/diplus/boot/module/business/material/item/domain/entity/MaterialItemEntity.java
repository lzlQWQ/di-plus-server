package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 面辅料档案持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "material_item", autoResultMap = true)
public class MaterialItemEntity extends BaseEntity {
    /** 拟变更名称。 */
    private String changeName;
    /** 拟变更分类。 */
    @SerializeAsString
    private Long changeCategoryId;
    /** 变更原因。 */
    private String changeReason;
    /** 最近申请状态。 */
    private String changeState;
    /** 变更前名称。 */
    private String priorName;
    /** 变更前分类。 */
    @SerializeAsString
    private Long priorCategoryId;
    /** 审核落档版本。 */
    private Integer approvalVersion;
    /** 合并目标物料。 */
    @SerializeAsString
    private Long mergedIntoId;

    /** 凭证科目。 */
    @SerializeAsString
    private Long voucherSubjectId;

    /** 绑定款号。 */
    @SerializeAsString
    private Long bindItemId;

    /** 成衣分类。 */
    @SerializeAsString
    private Long clothingCategoryId;

    /** 适用客户。 */
    @TableField(exist = false)
    private List<String> customerIds;

    /** 原采购单位文本。 */
    private String purchaseUnitText;

    /** 原分类别名。 */
    private String categoryAlias;

    /** 原系统及来源标识。 */
    private String sourceId;

    /** 最近同步时间。 */
    private LocalDateTime lastSyncTime;

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档后不允许跨档案类型移动。 */
    private Boolean accessoryFlag;

    /** 物料编码。 */
    private String code;

    /** 当前编码是否由系统发放，手动改码后转为否。 */
    private Boolean autoCode;

    /** 物料图片。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> imageIds;

    /** 物料名称。 */
    private String name;

    /** 物料分类。 */
    @SerializeAsString
    private Long categoryId;

    /** 规格。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> specifications;

    /** 颜色及色号。 */
    @TableField(typeHandler = MaterialColorTypeHandler.class)
    private List<MaterialItemParts.Color> colors;

    /** 成分。 */
    private String composition;

    /** 克重（g/㎡）。 */
    private BigDecimal gramWeight;

    /** 幅宽（cm）。 */
    private BigDecimal fabricWidth;

    /** 经缩率（%）。 */
    private BigDecimal shrinkWarp;

    /** 纬缩率（%）。 */
    private BigDecimal shrinkWeft;

    /** 损耗率（%）。 */
    private BigDecimal lossRate;

    /** 采购单位。 */
    @SerializeAsString
    private Long purchaseUnitId;

    /** 工艺单位。 */
    @SerializeAsString
    private Long processUnitId;

    /** 关联供应商，未关联时保留手填名称。 */
    @SerializeAsString
    private Long supplierId;

    /** 供应商。 */
    private String supplierName;

    /** 供应商料号。 */
    private String supplierCode;

    /** 成本价。 */
    private BigDecimal costPrice;

    /** 含税采购价。 */
    private BigDecimal purchasePrice;

    /** 未税采购价。 */
    private BigDecimal netPrice;

    /** 起订量。 */
    private BigDecimal minOrder;

    /** 采购周期（天）。 */
    private Integer leadDays;

    /** 安全库存。 */
    private BigDecimal safetyStock;

    /** 附件。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> attachmentIds;

    /** 备注。 */
    private String remark;

    /** 停用。 */
    private Boolean disabledFlag;

    /** 建档部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
