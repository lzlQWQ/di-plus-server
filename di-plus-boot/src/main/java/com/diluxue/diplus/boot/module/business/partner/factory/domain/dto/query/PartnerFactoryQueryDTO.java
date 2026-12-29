package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 加工厂档案分页与当前页导出共用查询参数。
 *
 * <p>表头筛选与表头排序受 {@link PageParam.Headers} 白名单和实时字段查看权限双重约束；
 * 分类筛选在服务层解析为本树有效子树 ID 列表后交由 XML 存在性子查询过滤。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = PartnerFactoryEnum.RESOURCE_FACTORY,
        value = {
                "code",
                "covenantName:covenantId",
                "currencyName:currencyId",
                "exchangeRate",
                "orderCompanyNames:orderCompanyIds",
                "payCompanyName:payCompanyId",
                "externalCode",
                "name",
                "shortName",
                "typeNames:typeIds",
                "categoryNames:categoryIds",
                "handoverPoint",
                "status",
                "email",
                "contactName",
                "contactPhone",
                "address",
                "countryRegion",
                "payee",
                "bankName1",
                "bankAccount1",
                "bankName2",
                "bankAccount2",
                "taxNumber",
                "payTypeName:payTypeId",
                "invoiceTypeName:invoiceTypeId",
                "produceEfficiency",
                "scheduleCount",
                "apsIdx",
                "dailyQty",
                "produceUnit",
                "workLineQty",
                "totalStaffQty",
                "isAutoAps",
                "sendRefuse",
                "returnRefuse",
                "isGroupSchedule",
                "isFactorySchedule",
                "isGenCustomer",
                "outsourceType",
                "trade",
                "payTaxType",
                "extendStr1",
                "extendStr2",
                "extendStr3",
                "remark",
                "createByName:createBy",
                "updateByName:updateBy",
                "createTime",
                "updateTime"
        }
)
public class PartnerFactoryQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 综合模糊搜索词（匹配编码、名称、简称、外部编码）。 */
    @Schema(description = "关键字")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "关键字最多 200 字符")
    private String keyword;

    /** 加工厂编码模糊筛选。 */
    @Schema(description = "编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "编码筛选最多 64 字符")
    private String code;

    /** 加工厂名称模糊筛选。 */
    @Schema(description = "名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "名称筛选最多 160 字符")
    private String name;

    /** 外部编码模糊筛选。 */
    @Schema(description = "外部编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "外部编码筛选最多 100 字符")
    private String externalCode;

    /**
     * 启停状态筛选，0 表示停用，1 表示启用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "启停状态：0停用、1启用")
    @Min(value = 0, message = "启停状态取值不合法")
    @Max(value = 1, message = "启停状态取值不合法")
    private Integer status;

    /** 左侧所选加工类型字典项 ID（匹配多选关系中任意顺序位置）。 */
    @Schema(description = "加工类型 ID")
    @Positive(message = "加工类型 ID 必须为正数")
    @SerializeAsString
    private Long typeId;

    /** 左侧所选加工厂分类 ID（服务层展开当前分类及全部有效下级子树）。 */
    @Schema(description = "加工厂分类 ID")
    @Positive(message = "加工厂分类 ID 必须为正数")
    @SerializeAsString
    private Long categoryId;

    /** 外发工序 ID 筛选（匹配 {@code partner_factory.process_ids} 中包含该外发工序的加工厂）。 */
    @Schema(description = "外发工序 ID")
    @Positive(message = "外发工序 ID 必须为正数")
    @SerializeAsString
    private Long processId;

    /** 生产节点 ID 反查筛选（匹配 {@code partner_factory_node} 中存在有效关联的加工厂）。 */
    @Schema(description = "生产节点 ID")
    @Positive(message = "生产节点 ID 必须为正数")
    @SerializeAsString
    private Long nodeId;

    /**
     * 集团排产工厂筛选，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否集团排产工厂：0否、1是")
    @Min(value = 0, message = "集团排产筛选取值不合法")
    @Max(value = 1, message = "集团排产筛选取值不合法")
    private Integer isGroupSchedule;

    /**
     * 交接点筛选编码。
     *
     * @see PartnerFactoryEnum.HandoverPoint
     */
    @Schema(description = "交接点")
    @Min(value = 1, message = "交接点取值不合法")
    @Max(value = 8, message = "交接点取值不合法")
    private Integer handoverPoint;

    /** 服务端内部展开后的分类子树主键列表，禁止由客户端直接提交。 */
    @JsonIgnore
    @SerializeElementsAsString
    private List<Long> categorySubtreeIds;

    /** 服务端标记所选分类不存在或不属于加工厂树，用于短路返回空分页。 */
    @JsonIgnore
    private boolean categoryNotFound;
}
