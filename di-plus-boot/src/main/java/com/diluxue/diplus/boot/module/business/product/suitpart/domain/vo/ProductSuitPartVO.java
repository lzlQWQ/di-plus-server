package com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 套装部位档案列表与详情共用视图对象，定义 {@code productSuitPart} 字段权限目录。
 *
 * <p>仅 {@code id} 与 {@code version} 为 {@code PLAIN}，{@code autoCode} 随 {@code code} 查看权返回；
 * 7 项业务字段支持查看与修改，4 项审计字段仅支持查看。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SUIT_PART, name = "套装部位档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSuitPartVO implements UserService.AuditRow {

    /** 主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 套装部位编码（留空自动生成 SP 编号，手填编码可修改）。 */
    @Schema(description = "套装部位编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 1)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code productSuitPart.code} 查看权返回）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 套装部位名称（必填）。 */
    @Schema(description = "套装部位名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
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

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
    private String remark;

    /** 创建人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 8)
    private Long createBy;

    /** 创建人姓名（沿用 {@code productSuitPart.createBy} 审计查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 9)
    private LocalDateTime createTime;

    /** 更新人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 10)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code productSuitPart.updateBy} 审计查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 11)
    private LocalDateTime updateTime;
}
