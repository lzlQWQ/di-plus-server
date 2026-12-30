package com.diluxue.diplus.boot.module.business.material.development.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDate;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 面料开发单和已授权来源投影。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "materialDevelopment", name = "面料开发单", purpose = FieldResource.Purpose.OUTPUT)
public class DevelopmentVO implements UserService.AuditRow, PageDesignService.Row {
    /** 开发单主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 原单版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 开发面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发面料", editable = true, order = 1)
    private String name;
    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 2)
    private LocalDate fillDate;
    /** 关联面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联面料", editable = true, order = 3)
    private Long materialId;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质成分", editable = true, order = 4)
    private String composition;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 5)
    private String spec;
    /** 纱支。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱支", editable = true, order = 6)
    private String yarnCount;
    /** 密度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "密度", editable = true, order = 7)
    private String density;
    /** 克重说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "克重说明", editable = true, order = 8)
    private String weight;
    /** 工艺要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺要求", editable = true, order = 9)
    private String technique;
    /** 开发需求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发需求", editable = true, order = 10)
    private String demand;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
    private String remark;
    /** 开发单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发单号", editable = false, order = 12)
    private String number;
    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 13)
    private String status;
    /** 可撤审提示，归档后不返回具体关联或拒绝原因。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "status")
    private Boolean revokeAllowed;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    private Long createBy;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 16)
    private Long updateBy;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    private LocalDateTime updateTime;
    /** 面料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;
    /** 面料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 已保存的开发行，按父组及各来源字段分别授权。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发面料明细", editable = true, order = 18)
    private List<DevelopmentLineVO> lines;
    /** 授权扩展字段值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 不回显操作人主键或原单内容。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /**
     * 预览只包含来源与开发单共同授权的资料，不返回正式面料的其他字段。
     * @author Codex
     * @since 2026/12/30
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.OUTPUT)
    public static class Source {
        /** 有权选取的面料主键。 */
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materialId")
        private Long materialId;
        /** 选择后保存时由服务端复核。 */
        @FieldProperty(value = "materialId")
        private Integer materialVersion;
        /** 已授权的来源编码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materialId")
        private String materialCode;
        /** 来源全名不因开发名称长度限制而截断。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materialId")
        private String materialName;
        /** 可选择带入的名称，过长时仅展示来源全名。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty
        private String name;
        /** 原档案可见且开发单可维护的成分。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty
        private String composition;
        /** 来源授权克重，含单位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty
        private String weight;
        /** 仅当默认标记可见时给出建议值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty
        private String spec;
        /** 由选料人挑选，缺省不代入任何一项。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "spec")
        private List<String> specifications;
    }

    /** 新增时可填写的字段独立于日后编辑授权。 */
    @FieldResource(value = "materialDevelopmentCreate", name = "面料开发单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 开发面料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发面料", editable = true, order = 1)
        private Boolean name;
        /** 开单日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 2)
        private Boolean fillDate;
        /** 关联面料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联面料", editable = true, order = 3)
        private Boolean materialId;
        /** 材质成分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质成分", editable = true, order = 4)
        private Boolean composition;
        /** 规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 5)
        private Boolean spec;
        /** 纱支。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱支", editable = true, order = 6)
        private Boolean yarnCount;
        /** 密度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "密度", editable = true, order = 7)
        private Boolean density;
        /** 克重说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "克重说明", editable = true, order = 8)
        private Boolean weight;
        /** 工艺要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺要求", editable = true, order = 9)
        private Boolean technique;
        /** 开发需求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发需求", editable = true, order = 10)
        private Boolean demand;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
        private Boolean remark;
        /** 是否可在新建时勾选临时面料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发面料明细", editable = true, order = 12)
        private Boolean lines;
    }
}
