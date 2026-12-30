package com.diluxue.diplus.boot.module.business.basic.trade.domain.vo;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 港口与进出口费用授权输出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicTrade", purpose = FieldResource.Purpose.OUTPUT, name = "港口与进出口费用")
public class BasicTradeVO implements UserService.AuditRow, PageDesignService.Row {

    /** 仅原档列表和详情返回当前可见扩展，禁止参与日志及对象比较。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @Schema(hidden = true)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 项目名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = true, order = 2)
    private String name;

    /** 项目类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目类别", editable = true, order = 3)
    private String tradeKind;

    /** 上级项目。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级项目", editable = true, order = 4)
    private Long parentId;

    /** 已授权的上级项目名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 运输方式。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 5)
    private Long transportId;

    /** 已授权的运输方式名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    private String transportName;

    /** 费用单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用单价", editable = true, order = 6)
    private BigDecimal price;

    /** 计价单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价单位", editable = true, order = 7)
    private String unit;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 8)
    private String nameEn;

    /** 同级顺序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同级顺序", editable = true, order = 9)
    private Integer sortOrder;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 11)
    private Boolean disabledFlag;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;

    /** 新增专用字段授权目录。查询与编辑使用主视图的字段，导入与复制走新增授权。 */
    @FieldResource(value = "basicTradeCreate", purpose = FieldResource.Purpose.OUTPUT, name = "港口与进出口费用·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = true, order = 101)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目类别", editable = true, order = 102)
        private Boolean tradeKind;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级项目", editable = true, order = 103)
        private Boolean parentId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 104)
        private Boolean transportId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用单价", editable = true, order = 105)
        private Boolean price;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价单位", editable = true, order = 106)
        private Boolean unit;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 107)
        private Boolean nameEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同级顺序", editable = true, order = 108)
        private Boolean sortOrder;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 109)
        private Boolean remark;

    }
}
