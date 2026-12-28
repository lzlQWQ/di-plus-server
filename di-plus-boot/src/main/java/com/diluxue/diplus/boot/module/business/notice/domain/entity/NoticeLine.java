package com.diluxue.diplus.boot.module.business.notice.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 领料通知需求明细，复用稳定行键定位动态列与配库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("notice_line")
public class NoticeLine extends BaseEntity implements DetailColumn {
    /** 明细主键，不依赖页面排序。 */
    @TableId
    public Long id;
    /** 通知单头，决定授权范围及状态。 */
    public Long documentId;
    /** 本单明细展示顺序。 */
    public Integer sortOrder;
    /** 外协来源用料行，生产计划来源留空。 */
    public Long sourceLineId;
    /** 生产计划的物料需求清单行，外协来源留空。 */
    public Long bomId;
    /** 生产单款色码行，与清单行共同确定计划需求。 */
    public Long styleLineId;
    /** 核验来源后提取的面料或辅料档案。 */
    public Long materialId;
    /** 本次申领的数量，不超过来源剩余额度。 */
    public BigDecimal quantity;
    /** 明细备注。 */
    public String lineRemark;
    /** 由页面设计服务单独存储的授权行扩展值。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
