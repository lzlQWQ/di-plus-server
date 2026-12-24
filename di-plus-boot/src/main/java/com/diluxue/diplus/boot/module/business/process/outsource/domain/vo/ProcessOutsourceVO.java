package com.diluxue.diplus.boot.module.business.process.outsource.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 外发工序展示视图对象（列表与详情共用），统一定义 {@code processOutsource} 字段权限目录。
 *
 * <p>仅主键与乐观锁版本号为 {@code PLAIN}，4 项审计列及姓名仅可授予查看，其余 21 项开放业务字段
 * 均允许授予查看与修改；关联工序组与关联工序的展示名称跨资源复用来源档案查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, name = "外发工序", purpose = FieldResource.Purpose.OUTPUT)
public class ProcessOutsourceVO implements UserService.AuditRow {

    /** 主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /**
     * 加工类型编码（2 裁片加工、4 外发加工、6 面料加工）。
     *
     * @see ProcessEnums.OutsourceType
     */
    @Schema(description = "加工类型：2裁片加工、4外发加工、6面料加工")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工类型", editable = true, order = 1)
    private Integer outsourceType;

    /** 外发工序编码（同加工类型内唯一，留空自动发 OW 码）。 */
    @Schema(description = "编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 2)
    private String code;

    /**
     * 是否系统自动编号（0 手工填写，1 系统自动生成；随 {@code code} 查看权返回）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 外发工序名称。 */
    @Schema(description = "名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
    private String name;

    /** 加工厂分类字典项 ID（关联专管字典 {@code partner_factory_type}）。 */
    @Schema(description = "加工厂分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂分类", editable = true, order = 4)
    private Long factoryTypeId;

    /** 加工厂分类名称（与 {@code factoryTypeId} 共用查看权）。 */
    @Schema(description = "加工厂分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryTypeId")
    private String factoryTypeName;

    /**
     * 交接点编码（1 裁床、2 裁片加工、3 车缝、4 外发加工、5 尾部、6 面料加工）。
     *
     * @see ProcessEnums.OutsourceSendType
     */
    @Schema(description = "交接点：1裁床、2裁片加工、3车缝、4外发加工、5尾部、6面料加工")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接点", editable = true, order = 5)
    private Integer sendType;

    /** 工价。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价", editable = true, order = 6)
    private BigDecimal price;

    /**
     * 业务类型编码（1 印花、2 绣花、3 水洗、4 特殊工艺、5 生成生产订单、6 生成面料生产订单）。
     *
     * @see ProcessEnums.OutsourceBusinessType
     */
    @Schema(description = "业务类型：1印花、2绣花、3水洗、4特殊工艺、5生成生产订单、6生成面料生产订单")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 7)
    private Integer businessType;

    /**
     * 特殊工艺类型编码（1 印花档案、2 绣花档案、3 水洗档案、4 其他加工档案；仅业务类型为 4 时有效）。
     *
     * @see ProcessEnums.SpecialProcessType
     */
    @Schema(description = "特殊工艺类型：1印花档案、2绣花档案、3水洗档案、4其他加工档案")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊工艺类型", editable = true, order = 8)
    private Integer specialProcessType;

    /** 有序关联工序组 ID 列表。 */
    @Schema(description = "关联工序组 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联工序组", editable = true, order = 9)
    private List<Long> groupIds;

    /** 有序关联工序组名称列表（跨资源复用 {@code processGroup.name} 查看权，服务层另校工序组查询权）。 */
    @Schema(description = "关联工序组名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "name")
    private List<String> groupNames;

    /** 有序关联工序组明细项（随 {@code groupIds} 授权，内部编码/名称由服务层逐项按工序组查看权裁剪）。 */
    @Schema(description = "关联工序组明细列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "groupIds")
    private List<RelatedItemVO> groupItems;

    /** 有序关联工序 ID 列表。 */
    @Schema(description = "关联工序 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联工序", editable = true, order = 10)
    private List<Long> operationIds;

    /** 有序关联工序名称列表（跨资源复用 {@code processOperation.name} 查看权，停用项带停用标注）。 */
    @Schema(description = "关联工序名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "name")
    private List<String> operationNames;

    /** 有序关联工序明细项（随 {@code operationIds} 授权，内部码/名/状态由服务层逐项按工序查看权裁剪）。 */
    @Schema(description = "关联工序明细列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationIds")
    private List<RelatedItemVO> operationItems;

    /**
     * 启停状态（0 停用，1 启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 11)
    private Integer status;

    /**
     * 是否外厂裁剪（0 否，1 是；仅外发加工类型有效）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否外厂裁剪：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否外厂裁剪", editable = true, order = 12)
    private Integer isOutsourceCut;

    /**
     * 是否整件缝制（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否整件缝制：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否整件缝制", editable = true, order = 13)
    private Integer isWholeSew;

    /**
     * 是否整件外发（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否整件外发：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否整件外发", editable = true, order = 14)
    private Integer isWholeOutsource;

    /**
     * 按二次发卡回收（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "按二次发卡回收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "按二次发卡回收", editable = true, order = 15)
    private Integer backBySecondCard;

    /**
     * 是否外协入库（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否外协入库：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否外协入库", editable = true, order = 16)
    private Integer isOutsourcingIn;

    /**
     * 是否扫码入库时过滤（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否扫码入库时过滤：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否扫码入库时过滤", editable = true, order = 17)
    private Integer isScanInFilter;

    /**
     * 默认报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认报价单", editable = true, order = 18)
    private Integer defaultQuote;

    /**
     * 默认款号报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认款号报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认款号报价单", editable = true, order = 19)
    private Integer defaultItemQuote;

    /**
     * 默认订单报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认订单报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认订单报价单", editable = true, order = 20)
    private Integer defaultOrderQuote;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 21)
    private String remark;

    /** 创建人用户 ID（系统只读；普通用户置空，仅超管详情可见）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 22)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 审计查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 23)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通用户置空，仅超管详情可见）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 24)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 审计查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 25)
    private LocalDateTime updateTime;

    /**
     * 外发工序关联的工序组或工序轻量只读展示项。
     *
     * <p>字段由服务层按来源档案查看权逐项赋值，无查看权的字段保持 {@code null} 并省略输出。</p>
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class RelatedItemVO {

        /** 关联档案主键 ID。 */
        @Schema(description = "关联主键 ID")
        @SerializeAsString
        private Long id;

        /** 关联档案编码（无来源编码查看权时省略）。 */
        @Schema(description = "关联编码")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String code;

        /** 关联档案名称（无来源名称查看权时省略）。 */
        @Schema(description = "关联名称")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String name;

        /**
         * 关联档案启停状态（仅工序档案有值，工序组恒为 {@code null}；无状态查看权时省略）。
         *
         * @see ProcessEnums.EnableStatus
         */
        @Schema(description = "启停状态：0停用、1启用")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Integer status;
    }
}
