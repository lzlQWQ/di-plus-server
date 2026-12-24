package com.diluxue.diplus.boot.module.business.process.operation.domain.vo;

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
 * 工序档案列表与详情共用视图对象，定义 {@code processOperation} 字段权限目录。
 *
 * <p>仅 {@code id} 与 {@code version} 为 {@code PLAIN}；{@code operationPrice}、审核字段与 4 项审计字段为只读
 * （{@code editable = false}）；其余 47 项开放业务字段支持查看与修改；跨资源关联码名沿用来源查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, name = "工序档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProcessOperationVO implements UserService.AuditRow {

    /** 工序主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 所属工序分类 ID。 */
    @Schema(description = "所属工序分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属分类", editable = true, order = 1)
    private Long categoryId;

    /** 所属分类编码（跨资源映射 {@code processCategory.code}）。 */
    @Schema(description = "所属分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_CATEGORY, value = "code")
    private String categoryCode;

    /** 所属分类名称（跨资源映射 {@code processCategory.name}）。 */
    @Schema(description = "所属分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_CATEGORY, value = "name")
    private String categoryName;

    /** 所属工序组 ID。 */
    @Schema(description = "所属工序组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属工序组", editable = true, order = 2)
    private Long groupId;

    /** 所属工序组编码（跨资源映射 {@code processGroup.code}）。 */
    @Schema(description = "所属工序组编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "code")
    private String groupCode;

    /** 所属工序组名称（跨资源映射 {@code processGroup.name}）。 */
    @Schema(description = "所属工序组名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "name")
    private String groupName;

    /** 工序编码（留空自动发 PO 码并锁定）。 */
    @Schema(description = "工序编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序编码", editable = true, order = 3)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code processOperation.code} 查看权返回）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 工序名称。 */
    @Schema(description = "工序名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 4)
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 5)
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 6)
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南名称", editable = true, order = 7)
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日本名称", editable = true, order = 8)
    private String nameJa;

    /** 工序代码（原 wp_mark）。 */
    @Schema(description = "工序代码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序代码", editable = true, order = 9)
    private String operationMark;

    /** 关联部位有序 ID 列表（源于唯一事实源 {@code process_operation_part}）。 */
    @Schema(description = "关联部位 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联部位", editable = true, order = 10)
    private List<Long> partIds;

    /** 关联部位有序展示项列表（复用 {@code partIds} 查看权，子属性跨资源映射 {@code processPart}）。 */
    @Schema(description = "关联部位明细列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "partIds")
    private List<ProcessOperationPartItemVO> partItems;

    /** 关联部位名称有序列表（跨资源映射 {@code processPart.name}）。 */
    @Schema(description = "关联部位名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_PART, value = "name")
    private List<String> partNames;

    /** 基准单价（经全局序列化输出为字符串）。 */
    @Schema(description = "基准单价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准单价", editable = true, order = 11)
    private BigDecimal benchmarkPrice;

    /** 工序单价（服务端按基准单价×工时计算，系统只读）。 */
    @Schema(description = "工序单价（只读计算）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序单价", editable = false, order = 12)
    private BigDecimal operationPrice;

    /** 工价。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价", editable = true, order = 13)
    private BigDecimal price;

    /** 打单价。 */
    @Schema(description = "打单价")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打单价", editable = true, order = 14)
    private BigDecimal dozenPrice;

    /** 工时。 */
    @Schema(description = "工时")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 15)
    private BigDecimal workHours;

    /**
     * 工价录入方式（0 单价调整幅度、1 录入单价、2 单价调整比例、3 倍率）。
     *
     * @see ProcessEnums.InputPriceType
     */
    @Schema(description = "工价录入方式：0调整幅度、1录入单价、2调整比例、3倍率")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价录入方式", editable = true, order = 16)
    private Integer inputPriceType;

    /** 工艺指示。 */
    @Schema(description = "工艺指示")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺指示", editable = true, order = 17)
    private String craft;

    /** 工艺指示（英文）。 */
    @Schema(description = "工艺指示（英文）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺指示(英文)", editable = true, order = 18)
    private String craftEn;

    /** 工艺描述。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺描述", editable = true, order = 19)
    private String processDesc;

    /** 前置工序 ID。 */
    @Schema(description = "前置工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前置工序", editable = true, order = 20)
    private Long preOperationId;

    /** 前置工序编码（复用 {@code processOperation.code} 查看权，服务层同步核验 {@code preOperationId} 查看权）。 */
    @Schema(description = "前置工序编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String preOperationCode;

    /** 前置工序名称（复用 {@code processOperation.name} 查看权，服务层同步核验 {@code preOperationId} 查看权）。 */
    @Schema(description = "前置工序名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String preOperationName;

    /**
     * 交接点（3 车缝、4 外发加工、5 尾部）。
     *
     * @see ProcessEnums.OperationSendType
     */
    @Schema(description = "交接点：3车缝、4外发加工、5尾部")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接点", editable = true, order = 21)
    private Integer sendType;

    /**
     * 分组完工（zj 专机、zt 整烫、wc 尾查、bz 包装）。
     *
     * @see ProcessEnums.GroupCompletion
     */
    @Schema(description = "分组完工：zj专机、zt整烫、wc尾查、bz包装")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分组完工", editable = true, order = 22)
    private String groupCompletion;

    /**
     * 数量来源（0 版单裤筒数量）。
     *
     * @see ProcessEnums.QtySource
     */
    @Schema(description = "数量来源：0版单裤筒数量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量来源", editable = true, order = 23)
    private Integer qtySource;

    /** 止口。 */
    @Schema(description = "止口")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "止口", editable = true, order = 24)
    private BigDecimal seamAllowance;

    /** 用针。 */
    @Schema(description = "用针")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用针", editable = true, order = 25)
    private Integer usingNeedle;

    /** 针数。 */
    @Schema(description = "针数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "针数", editable = true, order = 26)
    private String needleCount;

    /** 面线/底线。 */
    @Schema(description = "面线/底线")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面线/底线", editable = true, order = 27)
    private String upperBottomThread;

    /** 组末工序（0 否、1 是）。 */
    @Schema(description = "组末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "组末工序", editable = true, order = 28)
    private Integer isGroupLast;

    /** 检验工序（0 否、1 是）。 */
    @Schema(description = "检验工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验工序", editable = true, order = 29)
    private Integer isInspect;

    /** 整床完工（0 否、1 是）。 */
    @Schema(description = "整床完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整床完工", editable = true, order = 30)
    private Integer isWholeBedComplete;

    /** 整单完工（0 否、1 是）。 */
    @Schema(description = "整单完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整单完工", editable = true, order = 31)
    private Integer isWholeOrderComplete;

    /** 裁剪工序（0 否、1 是）。 */
    @Schema(description = "裁剪工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪工序", editable = true, order = 32)
    private Integer isCut;

    /** 关键工序（0 否、1 是）。 */
    @Schema(description = "关键工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关键工序", editable = true, order = 33)
    private Integer isKeyOperation;

    /** 最末工序（0 否、1 是）。 */
    @Schema(description = "最末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最末工序", editable = true, order = 34)
    private Integer isFinalOperation;

    /** 线外工序（0 否、1 是）。 */
    @Schema(description = "线外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "线外工序", editable = true, order = 35)
    private Integer isOffline;

    /** 配套裁剪（0 否、1 是）。 */
    @Schema(description = "配套裁剪：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配套裁剪", editable = true, order = 36)
    private Integer isMatchingCut;

    /** 默认工序（0 否、1 是）。 */
    @Schema(description = "默认工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认工序", editable = true, order = 37)
    private Integer isDefaultOperation;

    /** 织造工序（0 否、1 是）。 */
    @Schema(description = "织造工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "织造工序", editable = true, order = 38)
    private Integer isKnitting;

    /** 大包工序（0 否、1 是）。 */
    @Schema(description = "大包工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "大包工序", editable = true, order = 39)
    private Integer isBigPackage;

    /** 上线工序（0 否、1 是）。 */
    @Schema(description = "上线工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上线工序", editable = true, order = 40)
    private Integer isOnline;

    /** 编辑单价（0 否、1 是）。 */
    @Schema(description = "编辑单价：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编辑单价", editable = true, order = 41)
    private Integer isEditPrice;

    /** 是否 GST 下发（0 否、1 是）。 */
    @Schema(description = "是否 GST 下发：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否GST下发", editable = true, order = 42)
    private Integer isGstIssued;

    /** 是否有视频（0 否、1 是）。 */
    @Schema(description = "是否有视频：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否有视频", editable = true, order = 43)
    private Integer hasVideo;

    /** 特殊工序（0 否、1 是）。 */
    @Schema(description = "特殊工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊工序", editable = true, order = 44)
    private Integer isSpecial;

    /** 生成面料出库单（0 否、1 是）。 */
    @Schema(description = "生成面料出库单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生成面料出库单", editable = true, order = 45)
    private Integer isGenerateFabricOut;

    /** 分类内排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 46)
    private Integer sortOrder;

    /**
     * 启停状态（0 停用、1 启用；仅经启停专用动作写入）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 47)
    private Integer status;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 48)
    private String remark;

    /**
     * 审核状态（0 未审核、1 已审核；系统只读）。
     *
     * @see ProcessEnums.CheckState
     */
    @Schema(description = "审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 49)
    private Integer checkState;

    /** 审核人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "审核人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 50)
    private Long checkBy;

    /** 审核人姓名（按 {@code processOperation.checkBy} 审计字段授权）。 */
    @Schema(description = "审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间（系统只读）。 */
    @Schema(description = "审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 51)
    private LocalDateTime checkTime;

    /** 创建人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    private Long createBy;

    /** 创建人姓名（按 {@code processOperation.createBy} 审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    private Long updateBy;

    /** 更新人姓名（按 {@code processOperation.updateBy} 审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;
}
