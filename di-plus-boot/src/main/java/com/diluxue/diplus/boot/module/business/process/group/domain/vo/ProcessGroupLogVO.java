package com.diluxue.diplus.boot.module.business.process.group.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工序组档案受控变更摘要日志视图对象。
 *
 * <p>仅对外返回安全的中文操作摘要、操作时间与操作人信息，不透传受控字段原始快照；
 * 操作人姓名跨资源沿用 {@code systemUser.realName} 查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class ProcessGroupLogVO {

    /** 变更日志主键 ID。 */
    @Schema(description = "日志主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属工序组主键 ID。 */
    @Schema(description = "工序组主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long targetDataId;

    /**
     * 审计业务类型编码，固定为工序组（406）。
     *
     * @see DataChangeLogBusinessTypeEnum#PROCESS_GROUP
     */
    @Schema(description = "审计业务类型编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer businessType;

    /**
     * 变更动作编码（新增、修改、删除）。
     *
     * @see DataChangeLogActionEnum
     */
    @Schema(description = "变更动作编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer changeAction;

    /** 变更来源编码。 */
    @Schema(description = "变更来源编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sourceType;

    /** 操作发生时间。 */
    @Schema(description = "操作发生时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime occurTime;

    /** 日志入库时间。 */
    @Schema(description = "日志创建时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 受控中文业务操作名称。 */
    @Schema(description = "操作名称")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String operation;

    /** 面向详情时间线展示的安全操作摘要文案。 */
    @Schema(description = "变更摘要")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String changeSummary;

    /** 操作人用户主键（普通用户置空，仅超级管理员详情可见）。 */
    @Schema(description = "操作人用户 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long operatorUserId;

    /** 操作人姓名（跨资源映射 {@code systemUser.realName}）。 */
    @Schema(description = "操作人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "systemUser", value = "realName")
    private String operatorUserName;
}
