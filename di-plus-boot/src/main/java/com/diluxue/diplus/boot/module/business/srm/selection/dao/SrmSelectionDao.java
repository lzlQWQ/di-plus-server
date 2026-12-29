package com.diluxue.diplus.boot.module.business.srm.selection.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEditionEntity.Basis;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO.Line;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmSelectionQueryDTO;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 选商领域使用真实分类和有效关系，历史报表仅按事件筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmSelectionDao extends BaseMapper<SrmSelectionEntity> {
    /**
     * 读取一个或多个物料节点的唯一有效映射，不存在即缺行。
     * @param nodes 已授权的物料分类
     * @param lock 保存时加共享锁
     * @return 对应分类
     */
    List<Line> nodes(@Param("nodes") Collection<Long> nodes, @Param("lock") boolean lock);

    /**
     * 按规范类读取当前组合及评分，双重身份和失效扩展均排除。
     * @param categories 分类集合，空表示先选择供方
     * @param types 授权身份集合
     * @param archiveId 仅复核指定供方时传入
     * @param lock 提交时锁定当前组合
     * @param reasonScope 只读候选时的限制申请可见范围，无权时为空
     * @param material 仅物料绑定场景可使用物料级外部授权
     * @return 逐类可选记录
     */
    List<Line> eligible(@Param("categories") Collection<Long> categories, @Param("types") List<Integer> types,
                        @Param("archiveId") Long archiveId, @Param("lock") boolean lock,
                        @Param("reasonScope") ResolvedDataScope reasonScope, @Param("material") boolean material);

    /** 草稿提交、审批时以当前读复核外部状态，关闭选商时同样生效。 */
    String lockExternalMode(@Param("archiveId") Long archiveId);

    /**
     * 反查指定供方的规范分类所覆盖的旧物料节点。
     * @param categories 当前供方有效可供范围
     * @return 物料列表允许的节点，空集合不调用
     */
    List<Long> materialNodes(@Param("categories") Collection<Long> categories);

    /**
     * 按来源权限、公司条件和表头筛选汇总。
     * @param page 分页或导出上限
     * @param q 报表筛选
     * @param scopes 面料、辅料及人员授权
     * @param types 已授权的往来单位身份
     * @return 有权的当前页
     */
    List<SrmSelectionVO> report(Page<SrmSelectionVO> page, @Param("q") SrmSelectionQueryDTO q,
                                @Param("scopes") List<ResolvedDataScope> scopes, @Param("types") List<Integer> types);

    /**
     * 取全部筛选结果的统计依据，调用方在超限时拒绝整份封存。
     * @param page 只用保护上限，不使用显示页码
     * @param q 已校验的实时报表条件
     * @param scopes 面料、辅料和员工授权
     * @param types 允许的供方身份
     * @return 事件主键或等级分布的逐组合依据
     */
    List<Basis> editionRows(Page<Basis> page, @Param("q") SrmSelectionQueryDTO q,
                            @Param("scopes") List<ResolvedDataScope> scopes, @Param("types") List<Integer> types);
}
