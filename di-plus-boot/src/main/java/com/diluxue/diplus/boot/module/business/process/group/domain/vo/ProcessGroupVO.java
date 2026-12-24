package com.diluxue.diplus.boot.module.business.process.group.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工序组档案列表与详情共用视图对象，定义 {@code processGroup} 字段权限目录。
 *
 * <p>仅 {@code id} 与 {@code version} 标记为 {@code PLAIN}，{@code autoCode} 随 {@code code} 查看权返回，
 * 13 项开放业务字段支持查看与修改，4 项通用审计字段仅支持查看。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_GROUP, name = "工序组档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProcessGroupVO implements UserService.AuditRow {

    /** 主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 工序组编码（留空自动生成 PG 编号，手工编码可修改）。 */
    @Schema(description = "工序组编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组编码", editable = true, order = 1)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code processGroup.code} 查看权返回）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 工序组名称（全局唯一必填）。 */
    @Schema(description = "工序组名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组名称", editable = true, order = 2)
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 3)
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 4)
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南名称", editable = true, order = 5)
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日本名称", editable = true, order = 6)
    private String nameJa;

    /**
     * 工序组类型（1 裁剪、2 车缝、3 尾部；不含洗水）。
     *
     * @see ProcessEnums.GroupType
     */
    @Schema(description = "工序组类型：1裁剪、2车缝、3尾部")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序组类型", editable = true, order = 7)
    private Integer type;

    /** 列表排序号（非负整数）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 8)
    private Integer sortOrder;

    /**
     * 是否吊挂（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否吊挂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否吊挂", editable = true, order = 9)
    private Integer isHanging;

    /**
     * 默认工序组默认工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认工序组默认工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认工序组默认工序", editable = true, order = 10)
    private Integer isDefaultGroupDefaultOp;

    /**
     * 物流点（0 模板、1 零部件、2 充绒、3 无线外、4 压标、5 组装）。
     *
     * @see ProcessEnums.LogisticsPoint
     */
    @Schema(description = "物流点：0模板、1零部件、2充绒、3无线外、4压标、5组装")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物流点", editable = true, order = 11)
    private Integer logisticsPoint;

    /**
     * 是否产量计划车缝价（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否产量计划车缝价：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否产量计划车缝价", editable = true, order = 12)
    private Integer isSewingPrice;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
    private String remark;

    /** 创建人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    private Long createBy;

    /** 创建人姓名（按 {@code processGroup.createBy} 审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 16)
    private Long updateBy;

    /** 更新人姓名（按 {@code processGroup.updateBy} 审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    private LocalDateTime updateTime;
}
