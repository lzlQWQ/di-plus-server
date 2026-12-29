package com.diluxue.diplus.boot.module.business.aps.node.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产节点列表、详情与引用共用视图对象，定义 {@code apsNode} 完整字段权限目录。
 *
 * <p>包含 40 项可写字段、4 项只读审计字段及跨资源关联回显名称；
 * 仅主键 {@code id}、乐观锁 {@code version} 与动态字段容器 {@code extensions} 为普通定位属性。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsNodeEntity.RESOURCE, name = "生产节点", purpose = FieldResource.Purpose.OUTPUT)
public class ApsNodeVO implements UserService.AuditRow, PageDesignService.Row {

    /** 加工厂资源标识（用于跨资源复用加工厂名称查看权）。 */
    private static final String RESOURCE_PARTNER_FACTORY = "partnerFactory";

    /** 物料分类资源标识（用于跨资源复用物料分类名称查看权）。 */
    private static final String RESOURCE_MATERIAL_CATEGORY = "materialCategory";

    /** 主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 已授权动态字段值映射（不单独作为固定字段登记）。 */
    @Schema(description = "动态字段值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 节点名称（必填，公司内唯一）。 */
    @Schema(description = "节点名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "节点名称", editable = true, order = 1)
    private String name;

    /** 节点简称。 */
    @Schema(description = "简称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 2)
    private String shortName;

    /** 外部ID（普通整数，允许负值）。 */
    @Schema(description = "外部ID")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部ID", editable = true, order = 3)
    private Integer externalId;

    /**
     * 节点类型（可空，0–8）。
     *
     * @see ApsNodeEntity.NodeType
     */
    @Schema(description = "节点类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "节点类型", editable = true, order = 4)
    private Integer nodeType;

    /**
     * 适用订单类型（NULL 通用、0 订单、1 板单）。
     *
     * @see ApsNodeEntity.OrderType
     */
    @Schema(description = "适用订单类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用订单类型", editable = true, order = 5)
    private Integer orderType;

    /** 序号（升序排列）。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 6)
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
    private String remark;

    /**
     * 数据来源（53 种来源编码：1～51、1401、1402）。
     *
     * @see ApsNodeEntity.SourceType
     */
    @Schema(description = "数据来源")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数据来源", editable = true, order = 8)
    private Integer sourceType;

    /**
     * 日期类型（1 最早、2 最晚、6 明细日期仅限来源 23）。
     *
     * @see ApsNodeEntity.DateType
     */
    @Schema(description = "日期类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期类型", editable = true, order = 9)
    private Integer dateType;

    /**
     * 日期来源（1～12）。
     *
     * @see ApsNodeEntity.DateSource
     */
    @Schema(description = "日期来源")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期来源", editable = true, order = 10)
    private Integer dateSource;

    /**
     * 期限类型（1 前期物料、2 中期物料、3 后期物料）。
     *
     * @see ApsNodeEntity.TermType
     */
    @Schema(description = "期限类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期限类型", editable = true, order = 11)
    private Integer termType;

    /**
     * 物料来源（1 采购、3 客供）。
     *
     * @see ApsNodeEntity.MaterialSource
     */
    @Schema(description = "物料来源")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料来源", editable = true, order = 12)
    private Integer materialSource;

    /**
     * 主料范围（仅来源 11/12/13/14：0 全部、1 主料）。
     *
     * @see ApsNodeEntity.MainMaterialFlag
     */
    @Schema(description = "主料范围")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主料或全部", editable = true, order = 13)
    private Integer mainMaterialFlag;

    /**
     * 待办结案取需求数量（仅来源 11/12：0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "结案取需求数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结案取需求数", editable = true, order = 14)
    private Integer closeNeedQtyFlag;

    /**
     * 工序组类型（仅来源 3：1 裁床、2 车缝、3 尾部）。
     *
     * @see ApsNodeEntity.ProcessGroupType
     */
    @Schema(description = "工序组类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组类型", editable = true, order = 15)
    private Integer processGroupType;

    /** 工序组主键 ID（仅来源 3）。 */
    @Schema(description = "工序组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组", editable = true, order = 16)
    private Long processGroupId;

    /** 工序组名称回显（跨资源复用 {@code processGroup.name} 查看权，服务层同步核对本字段与查询权）。 */
    @Schema(description = "工序组名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "name")
    private String processGroupName;

    /**
     * 车间交接点（仅来源 4：1～7）。
     *
     * @see ApsNodeEntity.SendType
     */
    @Schema(description = "车间交接点")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接点", editable = true, order = 17)
    private Integer sendType;

    /** 单选加工工序主键 ID（外发工序，仅来源 3/4/6/18/20/21）。 */
    @Schema(description = "单选加工工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单选加工工序", editable = true, order = 18)
    private Long externalProcessId;

    /** 单选加工工序名称回显（跨资源复用 {@code processOutsource.name} 查看权）。 */
    @Schema(description = "单选加工工序名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "name")
    private String externalProcessName;

    /** 多选加工工序主键 ID 列表（仅来源 40 工艺路线）。 */
    @Schema(description = "多选加工工序 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "多选加工工序", editable = true, order = 19)
    private List<Long> externalProcessIds;

    /** 多选加工工序名称回显列表（跨资源复用 {@code processOutsource.name} 查看权）。 */
    @Schema(description = "多选加工工序名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "name")
    private List<String> externalProcessNames;

    /** 生产工序主键 ID（仅来源 3/32）。 */
    @Schema(description = "生产工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序", editable = true, order = 20)
    private Long processId;

    /** 生产工序编码回显（跨资源复用 {@code processOperation.code} 查看权）。 */
    @Schema(description = "生产工序编码")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "code")
    private String processCode;

    /** 生产工序名称回显（跨资源复用 {@code processOperation.name} 查看权）。 */
    @Schema(description = "生产工序名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "name")
    private String processName;

    /**
     * 生产工序匹配方式（仅来源 3/32：0 编号、1 名称）。
     *
     * @see ApsNodeEntity.ProcessMatchType
     */
    @Schema(description = "生产工序匹配方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序匹配方式", editable = true, order = 21)
    private Integer processMatchType;

    /**
     * 上线工序标志（0 否、1 是；仅来源 3 允许为 1）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "上线工序")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上线工序", editable = true, order = 22)
    private Integer onlineFlag;

    /** 发出部门 ID 列表（加工厂多选，仅来源 4）。 */
    @Schema(description = "发出部门 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发出部门", editable = true, order = 23)
    private List<Long> sendFactoryIds;

    /** 发出部门名称列表（跨资源复用 {@code partnerFactory.name} 查看权）。 */
    @Schema(description = "发出部门名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = RESOURCE_PARTNER_FACTORY, value = "name")
    private List<String> sendFactoryNames;

    /** 接收部门 ID 列表（加工厂多选，仅来源 4）。 */
    @Schema(description = "接收部门 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收部门", editable = true, order = 24)
    private List<Long> receiveFactoryIds;

    /** 接收部门名称列表（跨资源复用 {@code partnerFactory.name} 查看权）。 */
    @Schema(description = "接收部门名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = RESOURCE_PARTNER_FACTORY, value = "name")
    private List<String> receiveFactoryNames;

    /** 归属部门 ID 列表（加工厂多选，通用）。 */
    @Schema(description = "归属部门 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归属部门", editable = true, order = 25)
    private List<Long> belongFactoryIds;

    /** 归属部门名称列表（跨资源复用 {@code partnerFactory.name} 查看权）。 */
    @Schema(description = "归属部门名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = RESOURCE_PARTNER_FACTORY, value = "name")
    private List<String> belongFactoryNames;

    /** 物料分类 ID 列表（13/36 面料、14/37 辅料）。 */
    @Schema(description = "物料分类 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 26)
    private List<Long> materialCategoryIds;

    /** 物料分类名称列表（跨资源复用 {@code materialCategory.name} 查看权）。 */
    @Schema(description = "物料分类名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = RESOURCE_MATERIAL_CATEGORY, value = "name")
    private List<String> materialCategoryNames;

    /** 订单或样板上报节点编码（来源 19 取 order_report_node，来源 20 取 sample_node）。 */
    @Schema(description = "上报节点编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单或样板节点", editable = true, order = 27)
    private String reportNodeCode;

    /** 上报节点名称回显（与 {@code reportNodeCode} 共用查看权）。 */
    @Schema(description = "上报节点名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reportNodeCode")
    private String reportNodeName;

    /** 达成率百分比（0～100，最多 2 位小数）。 */
    @Schema(description = "达成率%")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "达成率%", editable = true, order = 28)
    private BigDecimal reachRate;

    /** 当天产能全算的占比下限。 */
    @Schema(description = "产能全算")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产能全算", editable = true, order = 29)
    private BigDecimal fullCapacityRate;

    /** 产能计入前一天的占比上限。 */
    @Schema(description = "产能算前一天")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产能算前一天", editable = true, order = 30)
    private BigDecimal previousDayRate;

    /**
     * 实际完成率类型（0 订单数、1 裁剪数、2 成品入库数、3 成品出库数）。
     *
     * @see ApsNodeEntity.FinishPercentType
     */
    @Schema(description = "实际完成率类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际完成率类型", editable = true, order = 31)
    private Integer finishPercentType;

    /**
     * 数量来源（仅来源 40：0～7）。
     *
     * @see ApsNodeEntity.QtySource
     */
    @Schema(description = "数量来源")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量来源", editable = true, order = 32)
    private Integer qtySource;

    /**
     * 实际达成率类型（仅来源 5/17：1 订单数、2 裁剪数）。
     *
     * @see ApsNodeEntity.ActualRateType
     */
    @Schema(description = "实际达成率类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际达成率类型", editable = true, order = 33)
    private Integer actualRateType;

    /**
     * 交接数量口径（仅来源 4：0 片数、1 件数）。
     *
     * @see ApsNodeEntity.HandoverQtyType
     */
    @Schema(description = "交接数量口径")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接数量口径", editable = true, order = 34)
    private Integer handoverQtyType;

    /**
     * 手填完成数标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "手填完成数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手填完成数", editable = true, order = 35)
    private Integer manualFinishFlag;

    /**
     * 订单结案标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "订单结案")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单结案", editable = true, order = 36)
    private Integer orderClosedFlag;

    /**
     * 按款/单合并标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "按款/单")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "按款/单", editable = true, order = 37)
    private Integer mergeFlag;

    /**
     * 当前进度是否考虑完工数量标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "当前进度是否考虑完工数量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当前进度是否考虑完工数量", editable = true, order = 38)
    private Integer byFinishQtyFlag;

    /**
     * 采集时分秒标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "采集时分秒")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采集时分秒", editable = true, order = 39)
    private Integer preciseTimeFlag;

    /**
     * 库存释放方式（0 面辅料、1 面料、2 辅料）。
     *
     * @see ApsNodeEntity.ReleaseStockType
     */
    @Schema(description = "库存释放方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存释放方式", editable = true, order = 40)
    private Integer releaseStockType;

    /** 创建人用户 ID（系统只读；仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名（沿用 {@code apsNode.createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 42)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 43)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code apsNode.updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 44)
    private LocalDateTime updateTime;
}
