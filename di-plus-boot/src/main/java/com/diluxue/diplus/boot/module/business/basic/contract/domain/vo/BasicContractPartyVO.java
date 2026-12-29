package com.diluxue.diplus.boot.module.business.basic.contract.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 合同主体授权输出。 */
@Data
@FieldResource(value = "basicContractParty", name = "合同主体", purpose = FieldResource.Purpose.OUTPUT)
public class BasicContractPartyVO implements UserService.AuditRow, PageDesignService.Row {
    /** 动态值在业务服务按已授权主键批量读取。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 2)
    private String number;

    /** 所属公司。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属公司", editable = true, order = 3)
    @SerializeAsString
    private Long companyId;

    /** 所属公司名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "companyId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String companyName;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 4)
    private String name;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 5)
    private String shortName;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 6)
    private String nameEn;

    /** 繁体名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 7)
    private String nameTw;

    /** 越南语名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名称", editable = true, order = 8)
    private String nameVi;

    /** 日文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名称", editable = true, order = 9)
    private String nameJa;

    /** 法定代表人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "法定代表人", editable = true, order = 10)
    private String legalRepresentative;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司地址", editable = true, order = 11)
    private String companyAddress;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 12)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 13)
    private String linkTel;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 14)
    private Boolean disabledFlag;

    /** 共享公司。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "共享公司", editable = true, order = 15)
    private List<String> sharedIds;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
    private String remark;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 19)
    @SerializeAsString
    private Long createBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 20)
    private LocalDateTime createTime;

    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 21)
    @SerializeAsString
    private Long updateBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    private LocalDateTime updateTime;

    /** 新建与原档编辑分开授权。 */
    @FieldResource(value = "basicContractPartyCreate", name = "合同主体·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 所属公司。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属公司", editable = true, order = 1)
        private Boolean companyId;

        /** 名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private Boolean name;

        /** 简称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 3)
        private Boolean shortName;

        /** 英文名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 4)
        private Boolean nameEn;

        /** 繁体名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 5)
        private Boolean nameTw;

        /** 越南语名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名称", editable = true, order = 6)
        private Boolean nameVi;

        /** 日文名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名称", editable = true, order = 7)
        private Boolean nameJa;

        /** 法定代表人。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "法定代表人", editable = true, order = 8)
        private Boolean legalRepresentative;

        /** 公司地址。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司地址", editable = true, order = 9)
        private Boolean companyAddress;

        /** 联系人。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 10)
        private Boolean linkName;

        /** 联系电话。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 11)
        private Boolean linkTel;

        /** 停用。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 12)
        private Boolean disabledFlag;

        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
        private Boolean remark;
    }
}
