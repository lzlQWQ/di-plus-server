package com.diluxue.diplus.boot.module.business.srm.profile.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 申请列表及变更前后对比，内嵌快照执行同一字段授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmProfileChange", name = "供方准入与变更申请", purpose = FieldResource.Purpose.OUTPUT)
public class ProfileChangeVO implements PageDesignService.Row {
    /** 申请主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;
    /** 不可修改的 SV 申请单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请单号", editable = false, order = 60)
    private String number;
    /** 档案主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long archiveId;
    /** 档案类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    private Integer archiveType;
    /** 申请版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 申请类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请类型", editable = true, order = 5)
    private Action action;
    /** 审批状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批状态", editable = false, order = 6)
    private State status;
    /** 申请当前节点，直接归档不进入待办，见 {@link Stage}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批节点", editable = false, order = 7)
    private Stage stage;
    /** 多人会签的原始签署人数，仅显示数量，不公开参与人名单。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stage")
    private Integer supplyDirectorCount;
    /** 第一节点尚待办理的人数，终止或进入下一节点后为零。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stage")
    private Integer pendingSupplyDirectorCount;
    /** 申请原因。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请原因", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 申请附件。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请附件", editable = true, order = 9)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long attachmentId;
    /** 审批意见。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批意见", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;
    /** 申请附件。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO attachment;
    /** 原资料。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private ProfileVO previous;
    /** 申请资料。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private ProfileVO proposed;
    /** 申请人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请人", editable = false, order = 14)
    private String createByName;
    /** 当前审批人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当前审批人", editable = false, order = 15)
    private String approverName;
    /** 可审批。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canDecide;
    /** 可撤回。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canWithdraw;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 18)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 19)
    private LocalDateTime updateTime;
    /** 申请动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 新增独立授权，禁止以编辑权代替。 */
    @FieldResource(value = "srmProfileChangeCreate", name = "供方准入与变更申请·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请类型", editable = true, order = 5)
        private Boolean action;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请原因", editable = true, order = 8)
        private Boolean reason;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请附件", editable = true, order = 9)
        private Boolean attachmentId;
    }
}
