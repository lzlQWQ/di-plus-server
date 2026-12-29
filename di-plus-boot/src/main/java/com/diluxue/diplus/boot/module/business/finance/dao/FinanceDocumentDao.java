package com.diluxue.diplus.boot.module.business.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 财务单据锁和跨单汇总，使用服务端解析的范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface FinanceDocumentDao extends BaseMapper<FinanceDocument> {
    /** 销售反审核、调量、调价前，核对所有部门的有效预收占用。 */
    boolean activeAdvances(@Param("salesId") Long salesId);

    /** 销售来源已按普通范围核对。只对全部有效期次可见的订单汇总金额，编辑时排除本单。 */
    List<com.diluxue.diplus.boot.module.business.finance.domain.vo.ReceivableVO.PoolState> poolStates(
            @Param("ids") List<Long> ids, @Param("excluding") Long excluding, @Param("dataScope") ResolvedDataScope scope);

    /** 首次从销售单生成预收，占用来源主键。 */
    int insertClaim(@Param("id") Long id, @Param("documentId") Long documentId,
                    @Param("user") Long user, @Param("dataScope") ResolvedDataScope scope);

    /** 按额度版本登记一期或释放本期。最后一期释放后占用标识为空。 */
    int updateClaim(@Param("id") Long id, @Param("documentId") Long documentId, @Param("version") Integer version,
                    @Param("release") boolean release, @Param("user") Long user, @Param("dataScope") ResolvedDataScope scope);

    /** 按销售来源的当前记录范围首次关单。 */
    int closePool(@Param("id") Long id, @Param("user") Long user, @Param("dataScope") ResolvedDataScope scope);

    /** 保留状态行，按原版本、反向状态和销售单范围变更。 */
    int changePool(@Param("id") Long id, @Param("version") Integer version, @Param("closed") boolean closed,
                   @Param("user") Long user, @Param("dataScope") ResolvedDataScope scope);

    /**
     * 原业务单头已锁定，反向检查未删除预付款。删除时同时检查历史引用。
     * @param type 预付款来源类别
     * @param id 原单主键
     * @param deleting 是否删除原单
     * @return 是否仍有引用
     */
    boolean prepaymentReferences(@Param("type") String type, @Param("id") Long id, @Param("deleting") boolean deleting);

    /**
     * 锁定当前模块授权记录，不存在或越权时返回空。
     * @param kind 单据类型
     * @param id 原单主键
     * @param dataScope 普通写范围，不含额外人员查看权
     * @return 已锁定的主键
     */
    Long lock(@Param("kind") String kind, @Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按授权来源单汇总指定往来单位与币种的流水，空结果不产生余额。
     * @param kind 单据类型
     * @param items 往来单位与币种均可见的单据
     * @param dataScope 当前来源的范围
     * @return 按对象和币种分组的带符号变动额
     */
    List<FinanceDocument> balances(@Param("kind") String kind, @Param("items") List<FinanceDocument> items,
                                    @Param("dataScope") ResolvedDataScope dataScope);
}
