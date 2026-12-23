package com.diluxue.diplus.boot.module.business.partner.archive.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 往来单位档案受控操作日志摘要视图对象。
 *
 * <p>仅对外返回安全的中文操作摘要、时间与操作人信息，不透传任何字段级差异明细或原始前后快照；
 * 操作人姓名沿用 {@code systemUser.realName} 字段查看权限。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class PartnerLogVO {

    /** 日志记录主键标识。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属往来单位档案主键标识。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long targetDataId;

    /**
     * 审计业务类型编码，仅包含加工厂或供应商档案。
     *
     * @see DataChangeLogBusinessTypeEnum
     */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer businessType;

    /**
     * 变更动作编码，对应新增、修改或删除。
     *
     * @see DataChangeLogActionEnum
     */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer changeAction;

    /** 变更来源编码（人员操作、系统任务或第三方调用）。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sourceType;

    /** 业务操作实际发生时间。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime occurTime;

    /** 日志入库创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 受控中文业务操作名称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String operation;

    /** 面向前端时间线展示的安全操作摘要文案，不含受控字段原值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String changeSummary;

    /** 操作人用户主键标识。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long operatorUserId;

    /** 操作人姓名，沿用员工姓名 {@code systemUser.realName} 查看权限。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "systemUser", value = "realName")
    private String operatorUserName;
}
