package com.diluxue.diplus.base.module.support.datachangelog.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 数据变更审计日志持久化实体。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@TableName(value = "data_change_log", autoResultMap = true)
public class DataChangeLogEntity extends BaseEntity {

    /** 日志记录主键标识。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 被变更业务数据的主键标识。 */
    @SerializeAsString
    private Long targetDataId;

    /** 变更所属业务类型编码，语义见 {@link DataChangeLogBusinessTypeEnum}。 */
    private Integer businessType;

    /** 被变更业务数据的名称快照。 */
    private String targetDataName;

    /** 变更动作编码：INSERT、UPDATE、DELETE 对应的枚举值。 */
    private Integer changeAction;

    /** 数据变更来源编码：人员、系统任务或第三方回调。 */
    private Integer sourceType;

    /** 统一请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    private Integer sourceApp;

    /** 事件实际发生时间。 */
    private LocalDateTime occurTime;

    /** 经可信代理解析后的转发地址链。 */
    private String ipChain;

    /** 客户端终端类型编码。 */
    private Integer clientType;

    /** 处理当前事件的服务实例标识。 */
    private String serverInstance;

    /** 触发变更请求的实际地址。 */
    private String url;

    /** 标准化路由模板。 */
    private String routePath;

    /** HTTP 请求方法。 */
    private String method;

    /** 控制器处理器签名。 */
    private String handler;

    /** 面向审计人员的业务操作名称。 */
    private String operation;

    /** 结构化字段级差异明细。 */
    @TableField(value = "change_detail", typeHandler = JacksonTypeHandler.class)
    private DataChangeLogDetail changeDetail;

    /** 人类可读的变更摘要文案。 */
    private String changeSummary;

    /** 变更前业务对象脱敏快照 JSON。 */
    private String beforeData;

    /** 变更后业务对象脱敏快照 JSON。 */
    private String afterData;

    /** 扩展审计元数据。 */
    private String extensionData;

    /** 操作者用户主键标识。 */
    @SerializeAsString
    private Long operatorUserId;

    /** 操作者用户类型编码。 */
    private Integer operatorUserType;

    /** 操作者用户名称快照。 */
    private String operatorUserName;

    /** 客户端真实 IP 地址。 */
    private String clientIp;

    /** 客户端 IP 归属地区。 */
    private String clientIpRegion;

    /** 原始 User-Agent 请求头。 */
    private String userAgent;

    /** 逻辑删除标记，0 表示有效，1 表示已删除。 */
    private Integer deleted;
}
