package com.diluxue.diplus.base.module.support.datachangelog.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 数据变更审计日志展示与导出视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class DataChangeLogVO {

    /** 日志记录主键标识。 */
    @Schema(description = "日志id")
    @SerializeAsString
    private Long id;

    /** 被变更业务数据的主键标识。 */
    @Schema(description = "单据id")
    @SerializeAsString
    private Long targetDataId;

    /** 变更所属业务类型编码，语义见 {@link DataChangeLogBusinessTypeEnum}。 */
    @SchemaEnum(value = DataChangeLogBusinessTypeEnum.class, desc = "业务类型")
    private Integer businessType;

    /** 仅供服务端复核历史变更使用，缺失时禁止返回原字段和操作详情。 */
    @JsonIgnore
    @Schema(hidden = true)
    private Boolean productHistoryVisible;

    /** 业务数据名称快照。 */
    private String targetDataName;

    /** 变更动作编码。 */
    private Integer changeAction;

    /** 变更来源编码。 */
    private Integer sourceType;

    /** 请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    private Integer sourceApp;

    /** 事件发生时间。 */
    private LocalDateTime occurTime;

    /** 可信代理地址链。 */
    private String ipChain;

    /** 客户端类型编码。 */
    private Integer clientType;

    /** 服务实例标识。 */
    private String serverInstance;

    /** 来源接口地址。 */
    private String url;

    /** 标准化路由模板。 */
    private String routePath;

    /** HTTP 请求方法。 */
    private String method;

    /** 控制器处理器签名。 */
    private String handler;

    /** 业务操作名称。 */
    private String operation;

    /** 结构化字段级差异明细。 */
    private DataChangeLogDetail changeDetail;

    /** 人类可读的变更摘要文案。 */
    @Schema(description = "操作内容")
    private String changeSummary;

    /** 变更前业务对象脱敏快照 JSON。 */
    @Schema(description = "diff 差异：旧的数据")
    private String beforeData;

    /** 变更后业务对象脱敏快照 JSON。 */
    @Schema(description = "差异：新的数据")
    private String afterData;

    /** 扩展审计元数据。 */
    @Schema(description = "扩展字段")
    private String extensionData;

    /** 操作人用户主键标识。 */
    @Schema(description = "操作人")
    @SerializeAsString
    @JsonIgnore
    private Long operatorUserId;

    /** 只在超级管理员单条详情中赋值，表格和导出均不携带。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    private Long detailUserId;

    /** 操作人用户类型编码，语义见 {@link UserTypeEnum}。 */
    @SchemaEnum(value = UserTypeEnum.class, desc = "用户类型")
    private Integer operatorUserType;

    /** 操作人名称快照。 */
    @Schema(description = "操作人名称")
    private String operatorUserName;

    /** 客户端原始 User-Agent。 */
    @Schema(description = "userAgent")
    private String userAgent;

    /** 客户端真实 IP 地址。 */
    @Schema(description = "ip")
    private String clientIp;

    /** 客户端 IP 归属地区。 */
    @Schema(description = "ip地区")
    private String clientIpRegion;

    /** 日志入库创建时间。 */
    @Schema(description = "操作时间")
    private LocalDateTime createTime;
}
