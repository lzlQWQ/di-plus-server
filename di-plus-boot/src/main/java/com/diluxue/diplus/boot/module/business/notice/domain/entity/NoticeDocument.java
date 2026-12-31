package com.diluxue.diplus.boot.module.business.notice.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 领料通知单头，采用主单版本统一控制编辑、配库与转单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("notice_document")
public class NoticeDocument extends BaseEntity implements PageDesignService.Row {
    /** 通知单主键，先取号供关联写入。 */
    @TableId
    public Long id;
    /** 由通用单号工具生成的业务单号。 */
    public String number;
    /** 面辅料入口，见 {@link NoticeKind}。 */
    public String kind;
    /** 当前审批、配库或转领料状态，见 {@link NoticeKind.Status}。 */
    public String status;
    /** 用于授权范围判定的建档部门。 */
    public Long departmentId;
    /** 开单日期，按照业务日历记载。 */
    @TableField("biz_date")
    public LocalDate date;
    /** 订单计划、加工或独立领用来源，见 {@link NoticeKind.Source}。 */
    public String sourceType;
    /** 生产或加工单头主键，独立领用为发料仓或款号主键。 */
    public Long sourceId;
    /** 生产制单，未选时按生产订单核验需求。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsId;
    /** 本次通知的发料仓，所有配库批次须属该仓。 */
    public Long warehouseId;
    /** 期望需料日期，允许清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate dueDate;
    /** 通知明细的数量合计，仅由服务端计算。 */
    public BigDecimal totalQuantity;
    /** 单头备注，允许清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 仅保存公共文件管理图片编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String issueImages;
    /** 分批审核生成的子通知只允许按此来源回退。 */
    public Long applicationId;
    /** 定位原单稳定行键。 */
    public Long applicationLineId;
    /** 强制出库原因，撤回时清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String forceReason;
    /** 申请人不能复核本人申请。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long forceBy;
    /** 余料已生成的盘点单。 */
    public Long countId;
    /** 仅持有当前版本的请求可以更新。 */
    @Version
    public Integer version;
    /** 逻辑删除标记，作废不等于删除。 */
    @TableLogic
    public Boolean deleted;
    /** 授权明细，用于明细动态列和工作簿定位行。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<NoticeLine> lines;
    /** 动态字段由页面设计模块存储，禁止写入原始审计。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
}
