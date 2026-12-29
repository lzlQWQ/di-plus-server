package com.diluxue.diplus.boot.module.business.srm.profile.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.bo.ProfileSnapshot;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import lombok.EqualsAndHashCode;
import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 准入及变更单，审批时按来源双版本锁定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_profile_change", autoResultMap = true)
public class ProfileChangeEntity extends BaseEntity {
    /** 申请主键。 */
    @TableId
    private Long id;
    /** 不可修改的 SV 申请单号。 */
    private String number;
    /** 往来单位。 */
    private Long archiveId;
    /** 档案类型。 */
    private Integer archiveType;
    /** 主档版本。 */
    private Integer archiveVersion;
    /** 业务版本。 */
    @Version
    private Integer version;
    /** 申请部门。 */
    private Long departmentId;
    /** 原身份扩展版本。 */
    private Integer extensionVersion;
    /** 原准入版本。 */
    private Integer profileVersion;
    /** 申请类型。 */
    private Action action;
    /** 审批状态。 */
    private State status;
    /** 当前办理节点，直接归档时无待办，见 {@link Stage}。 */
    private Stage stage;
    /** 申请原因。 */
    private String reason;
    /** 申请附件。 */
    private Long attachmentId;
    /** 审批意见。 */
    private String opinion;
    /** 当前处理人。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long approverId;
    /** 第一位总监。 */
    private Long firstDirector;
    /** 第二位总监。 */
    private Long secondDirector;
    /** 财务复核人。 */
    private Long financeId;
    /** 原档快照。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private ProfileSnapshot previous;
    /** 申请快照。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private ProfileSnapshot proposed;
    /** 主档动态值补丁。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private ExtensionPatch profileExtensions;
    /** 本次绑定执照。 */
    private Long licenseFileId;
    /** 本次绑定凭据。 */
    private Long invoiceFileId;
    /** 新档申请编码。 */
    private String pendingCode;
    /** 主档动态字段由页面设计服务校验，绑定后随申请一起存档。 */
    public record ExtensionPatch(Map<String,List<String>> values) {}

}
