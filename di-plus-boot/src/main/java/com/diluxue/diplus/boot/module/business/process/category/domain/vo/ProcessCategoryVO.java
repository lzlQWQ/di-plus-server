package com.diluxue.diplus.boot.module.business.process.category.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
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
 * 工序分类树与详情共用视图对象，定义 {@code processCategory} 字段权限目录。
 *
 * <p>仅 {@code id}、{@code version} 与树子节点容器 {@code children} 为 {@code PLAIN}，
 * 10 项开放业务字段可查看与修改，4 项审计字段仅查看；关联款号/款号分类展示名称跨资源沿用来源模块查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_CATEGORY, name = "工序分类", purpose = FieldResource.Purpose.OUTPUT)
public class ProcessCategoryVO implements UserService.AuditRow {

    /** 工序分类主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 上级分类 ID（0 表示顶级无虚拟根）。 */
    @Schema(description = "上级分类 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 1)
    private Long parentId;

    /** 分类编码（留空自动发 PC 码并锁定）。 */
    @Schema(description = "分类编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 2)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code processCategory.code} 查看权返回）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 分类名称（同上级唯一必填）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 3)
    private String name;

    /** 同级排序号（非负整数）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 4)
    private Integer sortOrder;

    /**
     * 是否样衣工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否样衣工序", editable = true, order = 5)
    private Integer isSampleIe;

    /**
     * 是否样衣额外工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣额外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否样衣额外工序", editable = true, order = 6)
    private Integer isSampleAddIe;

    /** 关联部门 ID 有序数组（前端接收为字符串数组）。 */
    @Schema(description = "关联部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联部门", editable = true, order = 7)
    private List<Long> departmentIds;

    /** 关联部门名称列表（共用 {@code departmentIds} 查看权，服务层另校 {@code system:department:query}）。 */
    @Schema(description = "关联部门名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentIds")
    private List<String> departmentNames;

    /** 关联款号 ID 有序数组（全局独占，前端接收为字符串数组）。 */
    @Schema(description = "关联款号 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联款号", editable = true, order = 8)
    private List<Long> itemIds;

    /** 关联款号名称列表（跨资源映射 {@code productItem.name}，服务层另校 {@code product:item:query} 与数据范围）。 */
    @Schema(description = "关联款号名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "name")
    private List<String> itemNames;

    /** 关联款号分类 ID 有序数组（前端接收为字符串数组）。 */
    @Schema(description = "关联款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联款号分类", editable = true, order = 9)
    private List<Long> itemCategoryIds;

    /** 关联款号分类名称列表（跨资源映射 {@code productCategory.name}，服务层另校 {@code product:category:query} 与数据范围）。 */
    @Schema(description = "关联款号分类名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productCategory", value = "name")
    private List<String> itemCategoryNames;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 创建人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 11)
    private Long createBy;

    /** 创建人姓名（按 {@code processCategory.createBy} 审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 12)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 13)
    private Long updateBy;

    /** 更新人姓名（按 {@code processCategory.updateBy} 审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 14)
    private LocalDateTime updateTime;

    /** 子分类树节点列表（仅树形结构承载容器，内部节点仍按字段权限裁剪）。 */
    @Schema(description = "子分类列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<ProcessCategoryVO> children;
}
