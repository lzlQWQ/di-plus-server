package com.diluxue.diplus.boot.module.business.sample.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleStockEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleStockVO;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 逐件流水只追加。查询按原单、仓库、借单范围收敛。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface SampleStockDao extends BaseMapper<SampleStockEntity> {
    /**
     * 持有样品订单锁后检查专仓是否生效，不向调用者返回其他部门资料。
     * @param sourceId 已锁样单
     * @return 是否有未冲销的入库
     */
    boolean active(@Param("sourceId") Long sourceId);

    /**
     * 校验手工收发所依据的上一笔借还事件仍可查看。
     * @param eventId 已锁定样单下的真实链尾
     * @param loans 借还字段及记录范围，缺权拒绝
     * @return 有权读取原流水为真
     */
    boolean visible(@Param("eventId") Long eventId,@Param("loans") ResolvedDataScope loans);

    /**
     * 一次性读取同单多件的链尾，用于借还或冲销前校验。
     * @param sourceId 已锁样单
     * @param codes 已校验的实物编码
     * @return 每码最多一行，仓库权限由服务复查
     */
    List<SampleStockEntity> current(@Param("sourceId") Long sourceId, @Param("codes") Set<String> codes);

    /**
     * 先在来源权限内定位当前件或历史流水，再执行筛选和分页。
     * @param page 分页要求
     * @param query 核准后的订单和条件
     * @param warehouses 已获准的样衣仓
     * @param loans 借单范围，解析异常拒绝关联流水
     * @return 当前页及符合相同权限的总数
     */
    Page<SampleStockVO> history(Page<SampleStockVO> page, @Param("query") SampleStockQueryDTO query,
                                @Param("warehouses") Set<Long> warehouses, @Param("loans") ResolvedDataScope loans);
}
