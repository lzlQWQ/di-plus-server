package com.diluxue.diplus.boot.module.business.notice.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/**
 * 领料通知配库记录，每条记录对应一个通知明细、一个实际库存批次。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("notice_allocation")
public class NoticeAllocation extends BaseEntity {
    /** 本次分配主键。 */
    @TableId
    public Long id;
    /** 领料通知主单，用于原子释放和转出。 */
    public Long documentId;
    /** 所属通知明细，须与主单一致。 */
    public Long lineId;
    /** 出库批次，受可用库存和仓库授权约束。 */
    public Long lotId;
    /** 本次在该批次上的配库预占数。 */
    public BigDecimal quantity;
    /** 缸号。 */
    public String dyeLot;
    /** 箱号。 */
    public String caseCode;
    /** 组号。 */
    public String groupCode;
    /** 卷匹号。 */
    public String rollCode;
    /** 分框号。 */
    public String frameCode;
    /** 批次条码。 */
    public String scanCode;
    /** 转单后的目标类别，用于区分生产和外协领料。 */
    public String targetKind;
    /** 接管该分配占用的下游领料单，未转出时为空。 */
    public Long targetId;
}
