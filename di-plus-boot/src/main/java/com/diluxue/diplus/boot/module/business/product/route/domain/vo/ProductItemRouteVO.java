package com.diluxue.diplus.boot.module.business.product.route.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 款工艺路线明细行展示视图对象，主定义 {@code productItemRoute} 字段权限目录。
 *
 * <p>{@code id}、{@code itemId}、{@code version} 为 {@code PLAIN}；19 项可写业务字段支持查看与修改；
 * 4 项审计字段仅可查看（另 3 项只读审核字段定义于 {@link ProductItemRouteHeaderVO}）；
 * 成衣颜色仅按 {@code productItemRoute.colorIds} 与 {@code productItem.colors} 授权，不依赖 {@code productColor}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_ITEM_ROUTE, name = "款工艺路线", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemRouteVO implements UserService.AuditRow, DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 工艺路线主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "路线主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属款号主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "所属款号 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long itemId;

    /** 行乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "行乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 套装子款号 ID（服务层同步校验 {@code productItem.parts} 与父子款数据范围）。 */
    @Schema(description = "子款号 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = true, order = 1)
    private Long subItemId;

    /** 套装子款号编码（跨资源复用 {@code productItem.code} 查看权）。 */
    @Schema(description = "子款号编码")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "code")
    private String subItemCode;

    /** 套装子款号名称（跨资源复用 {@code productItem.name} 查看权）。 */
    @Schema(description = "子款号名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "name")
    private String subItemName;

    /** 款内排序序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 2)
    private Integer sortOrder;

    /** 外发工序 ID。 */
    @Schema(description = "外发工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 3)
    private Long outsourceId;

    /** 外发工序编码（跨资源复用 {@code processOutsource.code} 查看权）。 */
    @Schema(description = "外发工序编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "code")
    private String outsourceCode;

    /** 外发工序名称（跨资源复用 {@code processOutsource.name} 查看权）。 */
    @Schema(description = "外发工序名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "name")
    private String outsourceName;

    /**
     * 外发工序加工类型编码（跨资源复用 {@code processOutsource.outsourceType} 查看权）。
     *
     * @see ProcessEnums.OutsourceType
     */
    @Schema(description = "外发工序加工类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "outsourceType")
    private Integer outsourceType;

    /** 加工厂 ID。 */
    @Schema(description = "加工厂 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 4)
    private Long factoryId;

    /** 加工厂编码（跨资源复用 {@code partnerFactory.code} 查看权）。 */
    @Schema(description = "加工厂编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = PartnerFactoryEnum.RESOURCE_FACTORY, value = "code")
    private String factoryCode;

    /** 加工厂名称（跨资源复用 {@code partnerFactory.name} 查看权）。 */
    @Schema(description = "加工厂名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = PartnerFactoryEnum.RESOURCE_FACTORY, value = "name")
    private String factoryName;

    /** 工序部位 ID。 */
    @Schema(description = "工序部位 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序部位", editable = true, order = 5)
    private Long partId;

    /** 工序部位编码（跨资源复用 {@code processPart.code} 查看权）。 */
    @Schema(description = "工序部位编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_PART, value = "code")
    private String partCode;

    /** 工序部位名称（跨资源复用 {@code processPart.name} 查看权）。 */
    @Schema(description = "工序部位名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_PART, value = "name")
    private String partName;

    /** 花型编码。 */
    @Schema(description = "花型编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "花型编码", editable = true, order = 6)
    private String patternCode;

    /** 花型名称。 */
    @Schema(description = "花型名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "花型名称", editable = true, order = 7)
    private String patternName;

    /** 币种 ID。 */
    @Schema(description = "币种 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 8)
    private Long currencyId;

    /** 币种编码（跨资源复用 {@code basicCurrency.code} 查看权）。 */
    @Schema(description = "币种编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "basicCurrency", value = "code")
    private String currencyCode;

    /** 币种名称（跨资源复用 {@code basicCurrency.name} 查看权）。 */
    @Schema(description = "币种名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "basicCurrency", value = "name")
    private String currencyName;

    /** 汇率（高精度 {@code decimal(24,10)}，全局序列化为 JSON 字符串）。 */
    @Schema(description = "汇率")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 9)
    private BigDecimal exchangeRate;

    /** 原币单价（最多 4 位小数，全局序列化为 JSON 字符串）。 */
    @Schema(description = "原币单价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币单价", editable = true, order = 10)
    private BigDecimal originalPrice;

    /** 本币工价（最多 4 位小数，全局序列化为 JSON 字符串）。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价", editable = true, order = 11)
    private BigDecimal price;

    /** 其他费用（最多 4 位小数，全局序列化为 JSON 字符串）。 */
    @Schema(description = "其他费用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 12)
    private BigDecimal otherCost;

    /** 成衣颜色（本款 {@code product_item_color.id} 有序列表；服务层同步校验 {@code productItem.colors}）。 */
    @Schema(description = "成衣颜色 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成衣颜色", editable = true, order = 13)
    private List<Long> colorIds;

    /** 成衣颜色展示名称有序列表（沿用 {@code colorIds} 与 {@code productItem.colors} 查看权）。 */
    @Schema(description = "成衣颜色名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorIds")
    private List<String> colorNames;

    /** 工艺说明。 */
    @Schema(description = "工艺说明")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 14)
    private String craftRemark;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 15)
    private String remark;

    /** 工艺图受保护文件 ID 有序列表。 */
    @Schema(description = "工艺图文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺图", editable = true, order = 16)
    private List<Long> imageFileIds;

    /** 工艺图轻量元数据列表（沿用 {@code imageFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "工艺图元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileIds")
    private List<FileItem> imageFiles;

    /** 颜色图示受保护文件 ID 有序列表。 */
    @Schema(description = "颜色图示文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色图示", editable = true, order = 17)
    private List<Long> colorImageFileIds;

    /** 颜色图示轻量元数据列表（沿用 {@code colorImageFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "颜色图示元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorImageFileIds")
    private List<FileItem> colorImageFiles;

    /** 位置图受保护文件 ID 有序列表。 */
    @Schema(description = "位置图文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "位置图", editable = true, order = 18)
    private List<Long> positionImageFileIds;

    /** 位置图轻量元数据列表（沿用 {@code positionImageFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "位置图元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "positionImageFileIds")
    private List<FileItem> positionImageFiles;

    /** 附件受保护文件 ID 有序列表。 */
    @Schema(description = "附件文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件", editable = true, order = 19)
    private List<Long> attachmentFileIds;

    /** 附件轻量元数据列表（沿用 {@code attachmentFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "附件元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentFileIds")
    private List<FileItem> attachmentFiles;

    /** 创建人用户 ID（系统只读；普通详情置空，仅超管详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 23)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 24)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通详情置空，仅超管详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 25)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 26)
    private LocalDateTime updateTime;

    /**
     * 受保护文件轻量元数据项（仅含基础展示信息，严禁暴露存储对象键与直链 URL）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class FileItem {

        /** 公共文件主键 ID。 */
        @Schema(description = "文件 ID")
        @SerializeAsString
        private Long id;

        /** 原始文件名。 */
        @Schema(description = "文件名")
        private String fileName;

        /** 文件扩展名或类型。 */
        @Schema(description = "文件类型")
        private String fileType;

        /** 文件大小（字节）。 */
        @Schema(description = "文件大小（字节）")
        private Long fileSize;
    }
}
