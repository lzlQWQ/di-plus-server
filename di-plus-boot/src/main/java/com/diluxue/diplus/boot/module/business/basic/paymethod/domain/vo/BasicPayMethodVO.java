package com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.Map;
import java.util.List;
import lombok.Data;

/**
 * 付款方式列表与详情投影。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicPayMethod", purpose = FieldResource.Purpose.OUTPUT, name = "付款方式")
public class BasicPayMethodVO implements UserService.AuditRow, PageDesignService.Row {

    /** 服务按当前记录与已授权动态字段批量投影。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 2)
    private String code;

    /** 自动编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean autoCode;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 4)
    private String name;

    /** 分类节点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类节点", editable = false, order = 5)
    private Boolean category;

    /** 上级分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 6)
    private Long parentId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 7)
    private Integer sortOrder;

    /** NC 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "NC 编码", editable = true, order = 8)
    private String ncCode;

    /** NC 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "NC 名称", editable = true, order = 9)
    private String ncName;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 上级名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 13)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 15)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 独立新增字段目录。 */
    @FieldResource(value = "basicPayMethodCreate", purpose = FieldResource.Purpose.OUTPUT, name = "付款方式·新增")
    public static class Creation {
        /** 编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 101)
        private Boolean code;

        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 102)
        private Boolean name;

        /** 分类节点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类节点", editable = true, order = 103)
        private Boolean category;

        /** 上级分类。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 104)
        private Boolean parentId;

        /** 排序号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 105)
        private Boolean sortOrder;

        /** NC 编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "NC 编码", editable = true, order = 106)
        private Boolean ncCode;

        /** NC 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "NC 名称", editable = true, order = 107)
        private Boolean ncName;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 108)
        private Boolean remark;
    }

    /** 审计历史只投影动作及时间，不返回受限字段与操作人标识。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
