package com.diluxue.diplus.boot.module.business.srm.score.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreAddDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.dto.query.SrmScoreQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreApplicationVO;
import com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRegradeBO;

/**
 * 评分审批与业务同步事务。
 * @author Codex
 * @since 2026/12/29
 */
public interface SrmScoreService {

    /** 分类评分分页，input 为已校验输入，返回授权结果，越权或版本不符拒绝。 */
    PageResult<SrmScoreVO> queryPage(SrmScoreQueryDTO input);

    /** 查看组合评分，input 为已校验主键，返回授权结果，越权或版本不符拒绝。 */
    SrmScoreVO queryDetail(Long input);

    /** 查看评分版本历史，input 为已校验主键，返回授权结果，越权或版本不符拒绝。 */
    List<SrmScoreVO> queryHistory(Long input);

    /** 评分申请与待审批分页，input 为已校验输入，返回授权结果，越权或版本不符拒绝。 */
    PageResult<SrmScoreApplicationVO> queryApplications(SrmScoreQueryDTO input);

    /** 查看评分申请与最新试算，input 为已校验主键，返回授权结果，越权或版本不符拒绝。 */
    SrmScoreApplicationVO queryApplication(Long input);

    /** 试算评分申请，input 为已校验输入，返回授权结果，越权或版本不符拒绝。 */
    SrmScoreApplicationVO previewApplication(SrmScoreAddDTO input);

    /** 提交评分申请，input 为已校验输入，返回申请编号对应主键，越权或版本不符拒绝。 */
    String createApplication(SrmScoreAddDTO input);

    /** 处理评分审批，input 为已校验输入，返回最终状态，越权或版本不符拒绝。 */
    String executeApproval(SrmScoreUpdateDTO input);

    /** 撤回评分申请，input 为已校验输入，返回最终状态，越权或版本不符拒绝。 */
    String withdrawApplication(SrmScoreUpdateDTO input);

    /** 失效审批节点按 input 的单据版本和原因重派给中心当前指定审批人，无效路由或非接管主管拒绝。 */
    void reassignApplication(SrmScoreUpdateDTO input);

    /** 主档完成财务核实后按 archiveId 重算全部有效组合，异常回滚主档事务。 */
    void regradeArchive(Long archiveId);

    /** 校验 relationId 组合是否可受控迁入完整 scores，不通过抛出业务异常。 */
    void validateImport(Long relationId, Map<String, BigDecimal> scores);

    /** 仅供受控导入服务调用，按组合写入批准证据 batchId/sourceId 与分项 scores，失败撤销整笔。 */
    void importApproved(Long relationId, Long batchId, String sourceId, Map<String, BigDecimal> scores);

    /** 监听组合生效，初始化、恢复或淘汰失败回滚原事务。 */
    void relationChanged(RelationEvent event);

    /** 监听规则版本试算或发布，回填当前可见统计，重算失败终止发布。 */
    void regrade(SrmRegradeBO event);
}
