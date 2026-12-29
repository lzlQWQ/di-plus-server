package com.diluxue.diplus.boot.module.business.partner.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 往来单位分类公共修改、移动、调序与删除请求基类（未注册至字段权限注册表）。
 *
 * <p>编辑、删除、移动上级与同级调序共用同一契约结构，各服务动作严格按白名单校验允许字段：
 * 普通编辑可按当前分类的修改权限变更编码，禁止修改上级分类。移动仅接收定位与 {@code parentId}。
 * 同级调序仅接收当前项与相邻项定位及方向；删除仅接收 {@code id} 与 {@code version}。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerCategoryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 分类主键 ID。 */
    @Schema(description = "分类主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "分类 ID 不能为空")
    @Positive(message = "分类 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本号不能为空")
    @PositiveOrZero(message = "乐观锁版本号不能小于 0")
    private Integer version;

    /** 目标上级分类 ID（仅移动端点允许，移至一级传 null）。 */
    @Schema(description = "目标上级分类 ID，移至一级传 null")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "上级分类 ID 必须为正数，移至一级请留空", groups = FieldAccess.Update.class)
    private Long parentId;

    /** 分类编码仅限普通编辑，沿用当前身份的编码权限。 */
    @Schema(description = "分类编码，同树唯一，省略则保持原值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "分类编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 64, message = "分类编码最多 64 个字符", groups = FieldAccess.Update.class)
    private String code;

    /** 分类名称（仅普通编辑端点允许）。 */
    @Schema(description = "分类名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "分类名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "分类名称最多 160 个字符", groups = FieldAccess.Update.class)
    private String name;

    /** 繁体中文名（仅普通编辑端点且启用多语言时允许）。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "繁体中文名最多 500 个字符", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 英文名（仅普通编辑端点且启用多语言时允许）。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文名最多 500 个字符", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 越南语名（仅普通编辑端点且启用多语言时允许）。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "越南语名最多 500 个字符", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名（仅普通编辑端点且启用多语言时允许）。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "日文名最多 500 个字符", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 外部 ERP 系统的分类标识（仅普通编辑端点允许）。 */
    @Schema(description = "ERP 分类标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "ERP 分类标识最多 50 个字符", groups = FieldAccess.Update.class)
    private String erpMappingId;

    /** 是否定制。 */
    @Schema(description = "是否定制")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean customized;

    /** 行业编码。 */
    @Schema(description = "行业编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, message = "行业编码最多 20 个字符", groups = FieldAccess.Update.class)
    private String industryCode;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备注最多 255 个字符", groups = FieldAccess.Update.class)
    private String remark;

    /** 同级排序号（仅普通编辑端点允许）。 */
    @Schema(description = "同级排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "排序号不能为空", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "排序号不能小于 0", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 相邻分类主键 ID（仅同级调序端点允许）。 */
    @Schema(description = "相邻分类主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Positive(message = "相邻分类 ID 必须为正数")
    private Long adjacentId;

    /** 相邻分类乐观锁版本号（仅同级调序端点允许）。 */
    @Schema(description = "相邻分类乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero(message = "相邻分类版本号不能小于 0")
    private Integer adjacentVersion;

    /** 同级调序方向（仅同级调序端点允许，支持 up 或 down）。 */
    @Schema(description = "调序方向（up 上移 / down 下移）")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Pattern(regexp = "up|down", message = "调序方向仅支持 up 或 down")
    private String direction;
}
