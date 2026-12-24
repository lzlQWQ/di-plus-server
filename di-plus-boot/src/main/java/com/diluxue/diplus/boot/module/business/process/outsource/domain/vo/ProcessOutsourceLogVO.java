package com.diluxue.diplus.boot.module.business.process.outsource.domain.vo;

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
 * 外发工序受控变更摘要日志视图对象。
 *
 * <p>仅对外返回安全的中文操作摘要、时间与操作人信息，不暴露受控字段前后快照原值；
 * 操作人姓名跨资源复用 {@code systemUser.realName} 查看权限。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class ProcessOutsourceLogVO {

    /** 跨资源复用的系统员工字段权限资源标识。 */
    public static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 日志记录主键标识。 */
    @Schema(description = "日志主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属外发工序主键标识。 */
    @Schema(description = "外发工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long targetDataId;

    /**
     * 审计业务类型编码，固定为外发工序（405）。
     *
     * @see DataChangeLogBusinessTypeEnum#PROCESS_OUTSOURCE
     */
    @Schema(description = "审计业务类型编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer businessType;

    /**
     * 变更动作编码，对应新增、修改或删除。
     *
     * @see DataChangeLogActionEnum
     */
    @Schema(description = "变更动作编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer changeAction;

    /** 变更来源编码（人员操作、系统任务或第三方调用）。 */
    @Schema(description = "变更来源编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sourceType;

    /** 业务操作实际发生时间。 */
    @Schema(description = "操作发生时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime occurTime;

    /** 日志入库创建时间。 */
    @Schema(description = "日志创建时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 受控中文业务操作名称。 */
    @Schema(description = "操作名称")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String operation;

    /** 面向前端时间线展示的安全变更摘要文案，不含受控字段原值。 */
    @Schema(description = "变更摘要")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String changeSummary;

    /** 操作人用户主键标识（普通用户置空不序列化，仅超级管理员可见）。 */
    @Schema(description = "操作人用户 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long operatorUserId;

    /** 操作人姓名，跨资源沿用 {@code systemUser.realName} 查看权限。 */
    @Schema(description = "操作人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = RESOURCE_SYSTEM_USER, value = "realName")
    private String operatorUserName;
}
