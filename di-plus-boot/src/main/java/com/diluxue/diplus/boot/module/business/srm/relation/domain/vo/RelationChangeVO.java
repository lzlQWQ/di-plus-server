package com.diluxue.diplus.boot.module.business.srm.relation.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import java.util.Map;
import java.util.List;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 供货组合申请。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRelationChange", purpose = FieldResource.Purpose.OUTPUT, name = "供货组合申请")
public class RelationChangeVO implements UserService.AuditRow, PageDesignService.Row {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 申请单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请单号", editable = false, order = 2)
    private String number;

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 3)
    private Long archiveId;

    /** 供方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "archiveId")
    private String archiveName;

    /** 供货组合。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货组合", editable = false, order = 5)
    private Long relationId;

    /** 申请分类。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请分类", editable = false, order = 6)
    private List<Long> categoryIds;

    /** 供货路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private String categoryPath;

    /** 变更类型，见 {@link RelationAction}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更类型", editable = false, order = 8)
    private RelationAction action;

    /** 申请状态，见 {@link RelationStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请状态", editable = false, order = 9)
    private RelationStatus status;

    /** 原合作状态，见 {@link CooperationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原合作状态", editable = false, order = 10)
    private CooperationState previousState;

    /** 申请状态值，见 {@link CooperationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请状态值", editable = false, order = 11)
    private CooperationState targetState;

    /** 原维护人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原维护人", editable = false, order = 12)
    private Long previousOwnerId;

    /** 原维护人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "previousOwnerId")
    private String previousOwnerName;

    /** 新维护人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新维护人", editable = false, order = 14)
    private Long targetOwnerId;

    /** 新维护人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "targetOwnerId")
    private String targetOwnerName;

    /** 替代主要组合。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "替代主要组合", editable = false, order = 16)
    private Long replacementId;

    /** 替代分类路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replacementId")
    private String replacementPath;

    /** 申请原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请原因", editable = false, order = 18)
    private String reason;

    /** 申请附件。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请附件", editable = false, order = 19)
    private Long attachmentId;

    /** 申请附件预览。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentId")
    private FileVO attachment;

    /** 审批意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批意见", editable = true, order = 21)
    private String opinion;

    /** 当前审批人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当前审批人", editable = false, order = 22)
    private Long approverId;

    /** 审批人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approverId")
    private String approverName;

    /** 关联业务影响。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联业务影响", editable = false, order = 24)
    private String impact;

    /** 并发版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 本人可审批。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canDecide;

    /** 本人发起且由本人办理的开发演练。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean adminTrial;

    /** 本人可撤回。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canWithdraw;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 28)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 29)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 30)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 31)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 授权扩展字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;

    /** 新增独立赋权，历史申请不可修改。 */
    @FieldResource(value = "srmRelationChangeCreate", purpose = FieldResource.Purpose.OUTPUT, name = "供货组合申请·新增")
    public static class Creation {
        /** 往来单位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 1)
        private Boolean archiveId;

        /** 变更类型，见 {@link RelationAction}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更类型", editable = true, order = 2)
        private Boolean action;

        /** 申请分类。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请分类", editable = true, order = 3)
        private Boolean categoryIds;

        /** 供货组合。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货组合", editable = true, order = 4)
        private Boolean relationId;

        /** 申请状态值，见 {@link CooperationState}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请状态值", editable = true, order = 5)
        private Boolean targetState;

        /** 新维护人。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新维护人", editable = true, order = 6)
        private Boolean targetOwnerId;

        /** 替代主要组合。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "替代主要组合", editable = true, order = 7)
        private Boolean replacementId;

        /** 申请原因。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请原因", editable = true, order = 8)
        private Boolean reason;

        /** 申请附件。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请附件", editable = true, order = 9)
        private Boolean attachmentId;
    }
}
