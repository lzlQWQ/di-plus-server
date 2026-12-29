package com.diluxue.diplus.boot.module.business.srm.directory.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 供货分类列表及详情。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "srmDirectory", name = "供货分类", purpose = FieldResource.Purpose.OUTPUT)
public class SrmDirectoryVO implements PageDesignService.Row {

    /** 规范分类主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 规范二级编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范二级编码", editable = true, order = 2)
    private String code;

    /** 系统发号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean autoCode;

    /** 已锁定编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean codeLocked;

    /** 主分类，见 {@link SrmMainEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主分类", editable = true, order = 5)
    private String mainName;

    /** 一级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "一级分类", editable = true, order = 6)
    private String firstName;

    /** 二级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "二级分类", editable = true, order = 7)
    private String name;

    /** 重要性。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "重要性", editable = true, order = 8)
    private Integer importance;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
    private String remark;

    /** 物料节点。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料节点", editable = true, order = 10)
    private List<Long> materialCategoryIds;

    /** 获得原节点名称权限后，用主键原序回显。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialCategoryIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<String> materialCategoryNames;

    /** 工艺说明。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 11)
    private List<Long> craftIds;

    /** 获得工艺说明名称权限后，用主键原序回显。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "craftIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<String> craftNames;

    /** 分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类别名", editable = true, order = 12)
    private List<String> aliases;

    /** 启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用", editable = true, order = 13)
    private Boolean enabled;

    /** 有效关联家数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "有效关联家数", editable = false, order = 14)
    private Integer partnerCount;

    /** 暂停家数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "暂停家数", editable = false, order = 15)
    private Integer pausedCount;

    /** 淘汰家数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "淘汰家数", editable = false, order = 16)
    private Integer eliminatedCount;

    /** 可选家数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可选家数", editable = false, order = 17)
    private Integer selectableCount;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 18)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 19)
    private LocalDateTime updateTime;

    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 逐键授权的动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 供货名单为跨表结果，须先校验来源主档、关系及分类三方授权。 */
    @Data
    public static class Partner {
        /** 往来单位主键。 */
        @SerializeAsString
        private Long archiveId;
        /** 授权的档案编码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String code;
        /** 授权的档案名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String name;
        /** 组合当前状态。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String cooperationState;
        /** 可用于新的供货选择。 */
        private Boolean selectable;
    }

    /** 预检按原始行号定位，不回传未授权的原值。 */
    public record Check(int rowNumber, String message) {
    }

    /** 与修改分离的新增授权，读取仍须对应主字段可见。 */
    @FieldResource(value = "srmDirectoryCreate", name = "供货分类·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        /** 初次录入规范二级编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范二级编码", editable = true, order = 1)
        private Boolean code;
        /** 初次录入主分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主分类", editable = true, order = 2)
        private Boolean mainName;
        /** 初次录入一级分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "一级分类", editable = true, order = 3)
        private Boolean firstName;
        /** 初次录入二级分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "二级分类", editable = true, order = 4)
        private Boolean name;
        /** 初次录入重要性。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "重要性", editable = true, order = 5)
        private Boolean importance;
        /** 初次录入备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
        /** 初次录入物料节点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料节点", editable = true, order = 7)
        private Boolean materialCategoryIds;
        /** 初次录入工艺说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = true, order = 8)
        private Boolean craftIds;
        /** 初次录入分类别名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类别名", editable = true, order = 9)
        private Boolean aliases;
    }
}
