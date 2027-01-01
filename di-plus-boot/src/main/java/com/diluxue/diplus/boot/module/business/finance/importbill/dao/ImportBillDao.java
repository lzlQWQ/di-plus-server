package com.diluxue.diplus.boot.module.business.finance.importbill.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.entity.ImportBillEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 进口单与入库占用、费用关系。调用者先按部门范围锁定或读取主单。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface ImportBillDao extends BaseMapper<ImportBillEntity> {
    /** 批量排除其他单据已认领的来源，永不暴露占用者的单据。 */
    List<Long> taken(@Param("ids") List<Long> ids, @Param("exceptId") Long exceptId);

    /** 锁定已认领批次，状态流转前逐一比对入库主键。 */
    List<Long> claims(@Param("billId") Long billId);

    /** 只认领真实申报明细中已过账且版本相符的入库。 */
    int reserve(@Param("billId") Long billId, @Param("ids") List<Long> ids);

    /** 仅草稿替换或已作废释放，保留本单其他历史。 */
    int release(@Param("billId") Long billId);

    /** 所有部门的关联费用均须已作废后才允许反审。 */
    boolean activeFee(@Param("billId") Long billId);

    /** 主单详情查得键后再按目标权限过滤，不能直接对外返回。 */
    List<Long> feeIds(@Param("billId") Long billId);

    /** 单笔或本次生成的同组全部分摊单逐笔关联，调用方校验数量。 */
    int bindFees(@Param("billId") Long billId, @Param("firstId") Long firstId, @Param("ids") List<Long> ids);

    /** 按已有权限的费用主键反查来源键，后续仍须核对进口单的独立权限。 */
    Long originId(@Param("feeId") Long feeId);
}
