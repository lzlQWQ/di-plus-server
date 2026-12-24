package com.diluxue.diplus.boot.module.business.process.part.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 部位档案树表与详情共用视图对象，定义 {@code processPart} 字段权限目录。
 *
 * <p>仅 {@code id}、{@code version} 与树容器 {@code children} 为 {@code PLAIN}；15 项业务字段支持查看与修改，
 * 4 项审计字段仅查看；默认工序码名跨资源沿用 {@code processOperation.code}/{@code name} 查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_PART, name = "部位档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProcessPartVO implements UserService.AuditRow {

    /** 部位主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /**
     * 部位类型（1 裁床部位、2 工序部位、3 来料部位、5 整件部位）。
     *
     * @see ProcessEnums.PartType
     */
    @Schema(description = "部位类型：1裁床部位、2工序部位、3来料部位、5整件部位")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位类型", editable = true, order = 1)
    private Integer partType;

    /** 上级部位 ID（同类型树，0 为顶级）。 */
    @Schema(description = "上级部位 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级部位", editable = true, order = 2)
    private Long parentId;

    /** 部位编码（留空自动发 PT 码并锁定）。 */
    @Schema(description = "部位编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位编码", editable = true, order = 3)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code processPart.code} 查看权返回）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 编码简称。 */
    @Schema(description = "编码简称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码简称", editable = true, order = 4)
    private String shortCode;

    /** 部位名称。 */
    @Schema(description = "部位名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位名称", editable = true, order = 5)
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 6)
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 7)
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南名称", editable = true, order = 8)
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日本名称", editable = true, order = 9)
    private String nameJa;

    /** 默认工序 ID（仅推荐属性，不反向写关联表）。 */
    @Schema(description = "默认工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认工序", editable = true, order = 10)
    private Long defaultOperationId;

    /** 默认工序编码（跨资源映射 {@code processOperation.code}）。 */
    @Schema(description = "默认工序编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "code")
    private String defaultOperationCode;

    /** 默认工序名称（跨资源映射 {@code processOperation.name}）。 */
    @Schema(description = "默认工序名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "name")
    private String defaultOperationName;

    /**
     * 是否为辅料 BOM 默认部位（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否为辅料BOM默认部位：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否为辅料BOM默认部位", editable = true, order = 11)
    private Integer isAccessoryBomPart;

    /**
     * 部位标识（1 数码印、2 素片）。
     *
     * @see ProcessEnums.PartIdentification
     */
    @Schema(description = "部位标识：1数码印、2素片")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位标识", editable = true, order = 12)
    private Integer partIdentification;

    /** 同级排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 13)
    private Integer sortOrder;

    /**
     * 启停状态（0 停用、1 启用；仅经启停专用动作写入）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 14)
    private Integer status;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 15)
    private String remark;

    /** 创建人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 16)
    private Long createBy;

    /** 创建人姓名（按 {@code processPart.createBy} 审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 17)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 18)
    private Long updateBy;

    /** 更新人姓名（按 {@code processPart.updateBy} 审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 19)
    private LocalDateTime updateTime;

    /** 子部位树节点列表（仅树结构承载容器）。 */
    @Schema(description = "子部位列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<ProcessPartVO> children;
}
