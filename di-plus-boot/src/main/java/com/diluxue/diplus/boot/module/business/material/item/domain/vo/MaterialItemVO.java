package com.diluxue.diplus.boot.module.business.material.item.domain.vo;

import java.util.Map;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 面辅料档案授权输出。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialItem", purpose = FieldResource.Purpose.OUTPUT, name = "面料档案")
public class MaterialItemVO implements UserService.AuditRow, PageDesignService.Row {
    /** 拟变更名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更名称", editable = true, order = 120)
    private String changeName;
    /** 拟变更分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更分类", editable = true, order = 121)
    private Long changeCategoryId;
    /** 变更原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更原因", editable = true, order = 122)
    private String changeReason;
    /** 最近申请状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最近申请状态", editable = false, order = 123)
    private String changeState;
    /** 合并目标物料。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合并目标物料", editable = false, order = 124)
    private Long mergedIntoId;
    /** 仅当目标档案在来源范围内且名称可见时展示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mergedIntoId")
    private String mergedIntoName;
    /** 规格条码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格条码", editable = false, order = 125)
    private List<com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO.Barcode> barcodes;
    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 110)
    @SerializeAsString
    private Long voucherSubjectId;

    /** 凭证科目编码及名称，来源不可读时整组隐藏。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectName;

    /** 绑定款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绑定款号", editable = true, order = 111)
    @SerializeAsString
    private Long bindItemId;

    /** 绑定款号编码及名称，来源不可读时整组隐藏。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bindItemId")
    private String bindItemName;

    /** 成衣分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣分类", editable = true, order = 112)
    @SerializeAsString
    private Long clothingCategoryId;

    /** 成衣分类编码及名称，来源不可读时整组隐藏。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "clothingCategoryId")
    private String clothingCategoryName;

    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用客户", editable = true, order = 113)
    private List<String> customerIds;

    /** 适用客户编码及名称，来源不可读时整组隐藏。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerIds")
    private List<String> customerNames;

    /** 新增、复制与 Excel 导入使用独立的填写权限。 */
    @FieldResource(value = "materialItemCreate", name = "面料档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        /** 拟变更名称的申请填写权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更名称", editable = true, order = 120)
        private Boolean changeName;
        /** 拟变更分类的申请填写权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更分类", editable = true, order = 121)
        private Boolean changeCategoryId;
        /** 变更原因的申请填写权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更原因", editable = true, order = 122)
        private Boolean changeReason;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 110)
        private Boolean voucherSubjectId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绑定款号", editable = true, order = 111)
        private Boolean bindItemId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣分类", editable = true, order = 112)
        private Boolean clothingCategoryId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用客户", editable = true, order = 113)
        private Boolean customerIds;
    }

    /** 扩展容器由页面服务按动态定义逐键裁剪与校验，禁止记录原值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;


    /** 明细组与各列同时鉴权。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = true, order = 90)
    private List<MaterialItemParts.LocationView> locations;

    /** 仅汇总可查仓库里的可见库位名称。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "locations")
    private String locationNames;

    /** 规格明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "specifications")
    private List<MaterialItemParts.SpecView> specs;

    /** 多单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "多单位", editable = true, order = 34)
    private List<MaterialItemParts.UnitView> units;

    /** 适用年份季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用年份季节", editable = true, order = 35)
    private List<MaterialItemParts.Season> seasons;

    /** 成分明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    private List<MaterialItemParts.Element> elements;

    /** 扩展属性。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扩展属性", editable = true, order = 27)
    private List<MaterialItemParts.Attribute> attributes;

    /** 风险评估。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "风险评估", editable = true, order = 28)
    private List<MaterialItemParts.Risk> risks;

    /** 图档说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageIds")
    private List<MaterialItemParts.FileNote> imageNotes;

    /** 图档说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    private List<MaterialItemParts.FileNote> attachmentNotes;

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = true, order = 2)
    private String code;

    /** 当前编码是否由系统发放，手动改码后转为否。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 物料图片。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料图片", editable = true, order = 3)
    private List<String> imageIds;

    /** 物料图片的文件管理回显，与文件编号共用权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageIds")
    private List<FileVO> imageFiles;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = true, order = 4)
    private String name;

    /** 原采购单位文本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原采购单位文本", editable = false, order = 130)
    private String purchaseUnitText;

    /** 原分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原分类别名", editable = false, order = 131)
    private String categoryAlias;

    /** 原系统及来源标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原系统及来源标识", editable = false, order = 132)
    private String sourceId;

    /** 最近同步时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最近同步时间", editable = false, order = 133)
    private LocalDateTime lastSyncTime;

    /** 待整理原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待整理原因", editable = false, order = 134)
    private String normalizeIssue;

    /** 规范二级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "categoryId")
    @SerializeAsString
    private Long srmCategoryId;

    /** 规范二级名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "categoryId")
    private String srmCategoryName;

    /** 规范一级名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "categoryId")
    private String firstName;

    /** 规范主分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "categoryId")
    private String mainName;

    /** 当前供方档案编码，区别于供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    private String supplierArchiveCode;

    /** 供方档案当前名称，原绑定名称快照不变。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    private String supplierArchiveName;

    /** 物料分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 5)
    private Long categoryId;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 6)
    private List<String> specifications;

    /** 颜色及色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色及色号", editable = true, order = 7)
    private List<MaterialItemParts.Color> colors;

    /** 成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成分", editable = true, order = 8)
    private String composition;

    /** 克重（g/㎡）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "克重（g/㎡）", editable = true, order = 9)
    private BigDecimal gramWeight;

    /** 幅宽（cm）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "幅宽（cm）", editable = true, order = 10)
    private BigDecimal fabricWidth;

    /** 经缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "经缩率（%）", editable = true, order = 11)
    private BigDecimal shrinkWarp;

    /** 纬缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纬缩率（%）", editable = true, order = 12)
    private BigDecimal shrinkWeft;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 13)
    private BigDecimal lossRate;

    /** 采购单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购单位", editable = true, order = 14)
    private Long purchaseUnitId;

    /** 工艺单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺单位", editable = true, order = 15)
    private Long processUnitId;

    /** 关联供应商，未关联时保留手填名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    @SerializeAsString
    private Long supplierId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 16)
    private String supplierName;

    /** 供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商料号", editable = true, order = 17)
    private String supplierCode;

    /** 成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价", editable = true, order = 18)
    private BigDecimal costPrice;

    /** 含税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "含税采购价", editable = true, order = 19)
    private BigDecimal purchasePrice;

    /** 未税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未税采购价", editable = true, order = 20)
    private BigDecimal netPrice;

    /** 起订量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起订量", editable = true, order = 21)
    private BigDecimal minOrder;

    /** 采购周期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购周期（天）", editable = true, order = 22)
    private Integer leadDays;

    /** 安全库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "安全库存", editable = true, order = 23)
    private BigDecimal safetyStock;

    /** 附件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件", editable = true, order = 24)
    private List<String> attachmentIds;

    /** 附件的文件管理回显，与文件编号共用权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    private List<FileVO> attachmentFiles;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 25)
    private String remark;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 26)
    private Boolean disabledFlag;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 30)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 31)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 32)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 33)
    private LocalDateTime updateTime;
}
