package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import java.util.Map;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductProductionTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 款号主档展示模型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productItem", name = "款号主档", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemVO implements UserService.AuditRow, PageDesignService.Row {
    /** 扩展容器由页面服务按动态定义逐键裁剪与校验，禁止记录原值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;


    /** 主键 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 所属套装款号 ID，仅内建子款填写。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long ownerSetId;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String code;

    /** 当前款号是否由服务端发号。授权人工更正后由服务端置为否。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = true, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 英文名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameEn;

    /** 繁体中文名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameTw;

    /** 越南语名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameVi;

    /** 日文名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nameJa;

    /** 套装标记。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "套装标记", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean setFlag;

    /** 品牌分规格标记。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌分规格标记", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean splitBrandFlag;

    /** 款号分类 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类 ID", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long categoryId;

    /** 款式风格 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款式风格 ID", editable = true, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long styleId;

    /** 设计款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计款号", editable = true, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String designNo;

    /** 设计师。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师", editable = true, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String designer;

    /** 设计说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计说明", editable = true, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String designDescription;

    /** 计量单位字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位字典项 ID", editable = true, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long unitId;

    /** 产品年份。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产品年份", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer productYear;

    /** 季节字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节字典项 ID", editable = true, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long seasonId;

    /** 系列字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "系列字典项 ID", editable = true, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long seriesId;

    /** 波段字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段字典项 ID", editable = true, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long waveId;

    /** 适用性别字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用性别字典项 ID", editable = true, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long genderId;

    /** 主题。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主题", editable = true, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String theme;

    /** 样衣阶段字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣阶段字典项 ID", editable = true, order = 23)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sampleStageId;

    /** 选用的尺码组 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选用的尺码组 ID", editable = true, order = 24)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sizeGroupId;

    /** 生产类型，见 {@link ProductProductionTypeEnum}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产类型", editable = true, order = 25)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer productionType;

    /** 工艺师。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺师", editable = true, order = 26)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long technologistId;

    /** 工艺师的可见姓名，受员工范围和主档字段双重限制。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technologistId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String technologistName;

    /** 排版师。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排版师", editable = true, order = 27)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long markerMakerId;

    /** 排版师的可见姓名，受员工范围和主档字段双重限制。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "markerMakerId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String markerMakerName;

    /** 打版师。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打版师", editable = true, order = 28)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long patternMakerId;

    /** 打版师的可见姓名，受员工范围和主档字段双重限制。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "patternMakerId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String patternMakerName;

    /** 绘图师。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绘图师", editable = true, order = 29)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long draftsmanId;

    /** 绘图师的可见姓名，受员工范围和主档字段双重限制。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "draftsmanId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String draftsmanName;

    /** 生产工时（分钟/计量单位）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工时（分钟/计量单位）", editable = true, order = 30)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal productionMinutes;

    /** 面料系列字典项 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料系列字典项 ID", editable = true, order = 31)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long fabricSeriesId;

    /** 成分说明 1。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成分说明 1", editable = true, order = 32)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String composition1;

    /** 成分说明 2。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成分说明 2", editable = true, order = 33)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String composition2;

    /** 成分说明 3。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成分说明 3", editable = true, order = 34)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String composition3;

    /** 洗涤说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗涤说明", editable = true, order = 35)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String washing;

    /** 执行标准。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "执行标准", editable = true, order = 36)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String executionStandard;

    /** 安全类别。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "安全类别", editable = true, order = 37)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String safetyCategory;

    /** 款号说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号说明", editable = true, order = 38)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String description;

    /** 参考链接。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参考链接", editable = true, order = 39)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceUrl;

    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 40)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 吊牌价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价（元）", editable = true, order = 41)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal tagPrice;

    /** 出货价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货价（元）", editable = true, order = 42)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal outPrice;

    /** 成本价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价（元）", editable = true, order = 43)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal costPrice;

    /** 指定加工单价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定加工单价（元）", editable = true, order = 44)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal processingPrice;

    /** 开发核价（元，手填）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发核价（元，手填）", editable = true, order = 45)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal developmentPrice;

    /** 大货核价（元，手填）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "大货核价（元，手填）", editable = true, order = 46)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal bulkPrice;

    /** 款号体积。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号体积", editable = true, order = 120)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal volume;

    /** 审核状态仅由独立动作产生。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "套装组成审核状态", editable = false, order = 121)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean partsApprovedFlag;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款图审核状态", editable = false, order = 122)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean imagesApprovedFlag;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "技术附件审核状态", editable = false, order = 123)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean attachmentsApprovedFlag;

    /** 审核状态只读，按组独立授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸表审核状态", editable = false, order = 129)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @io.swagger.v3.oas.annotations.media.Schema(accessMode = io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY)
    private Boolean measurementsApprovedFlag;

    /** 工艺说明审核不锁定二次工艺。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明审核状态", editable = false, order = 130)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @io.swagger.v3.oas.annotations.media.Schema(accessMode = io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY)
    private Boolean craftsApprovedFlag;

    /** 停用状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 47)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;

    /** 创建人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 51)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;

    /** 更新人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 52)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 53)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;

    /** 由本款号持有的面辅料快照。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号面辅料", editable = true, order = 106)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductMaterialVO> materials;

    /** 由本款号指定的加工厂。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定加工厂", editable = true, order = 107)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemFactoryVO> factories;

    /** 款号客户明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号客户", editable = true, order = 108)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemCustomerVO> customers;

    /** 款号品牌明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号品牌明细", editable = true, order = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemBrandVO> brands;

    /** 款色明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色明细", editable = true, order = 101)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemColorVO> colors;

    /** 款码明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码明细", editable = true, order = 102)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemSizeVO> sizes;

    /** 款号图片明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号图片明细", editable = true, order = 103)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductItemImageVO> images;

    /** 套装组成明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "套装组成明细", editable = true, order = 104)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductSetPartVO> parts;

    /** 货品规格明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格明细", editable = true, order = 105)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductSkuVO> skus;

    /** 管理端详情的兼容标记，缺少标记时不得向旧服务发送局部范围写入。 */
    @io.swagger.v3.oas.annotations.media.Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean skuScopeSupported;

    /** 套装规格对照明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "套装规格对照明细", editable = true, order = 106)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductSetSkuVO> mappings;
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸表", editable = true, order = 110)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductTechDTO.Measurement> measurements;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 111)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductTechDTO.Craft> crafts;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "二次工艺", editable = true, order = 112)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ProductTechDTO.Operation> operations;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "技术附件", editable = true, order = 113)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<String> attachments;
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachments")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<FileVO> attachmentFiles;

    /** 只读附件行审核信息，文件身份与附件正文一致。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachments")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @io.swagger.v3.oas.annotations.media.Schema(accessMode = io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY)
    private List<ProductItemAttachmentVO> attachmentReviews;

    /** 建档时确定初始阶段，已存款号通过独立流转变更。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计款", editable = false, order = 124)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean designFlag;

    /** 最近一次转正时间，未发生转正或历史时间不明时为空。 */
    @Schema(description = "转正时间", accessMode = Schema.AccessMode.READ_ONLY)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "转正时间", editable = false, order = 129)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime formalTime;

    /** 款号审核由状态流转产生。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号审核", editable = false, order = 125)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approvedFlag;

    /** 报价送审由状态流转产生。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价送审", editable = false, order = 126)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean quoteSubmittedFlag;

    /** 款号是否允许下单，只读且不参与普通表单提交。 */
    @Schema(description = "允许下单", accessMode = Schema.AccessMode.READ_ONLY)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许下单", editable = false, order = 127)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean orderAllowedFlag;

    /** 当前下单许可的授予时间，取消下单后为空。 */
    @Schema(description = "允许下单时间", accessMode = Schema.AccessMode.READ_ONLY)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许下单时间", editable = false, order = 128)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime orderAllowedTime;
}
