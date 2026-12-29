package com.diluxue.diplus.boot.module.business.srm.relation.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationChangeVO;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 供货组合和所属申请的事务入口。
 * @author Codex
 * @since 2026/12/29
 */
public interface RelationService {

    /** 按文件 ID 反查申请，未绑定返回 false，已绑定但越权时抛出业务异常。 */
    boolean checkFile(Long fileId);

    /** 按申请 ID 复核附件归属和查看权，写入私有流，读取异常向上传递。 */
    void readAttachment(Long id, HttpServletResponse response) throws IOException;

    /** 准入审批通过后初始化，档案、分类或维护人不匹配均终止准入。 */
    void initialize(Long archiveId, List<Long> categoryIds, Long primaryCategoryId, Long ownerId);

    /**
     * 资料变更归档时一次性调整整档供货分类。权限不足、组合过期或关联冲突均中止归档。
     * @param archiveId 往来单位
     * @param categoryIds 归档后应启用的分类
     * @param primaryCategoryId 唯一主要分类
     * @param ownerId 新增分类的维护人
     * @param versions 按分类标识记录的原组合版本，含已解除组合
     */
    void changeCategories(Long archiveId, List<Long> categoryIds, Long primaryCategoryId, Long ownerId, Map<Long, Integer> versions);

    /** 发起变更，输入须与授权入口一致，成功返回申请主键，原版本失效则拒绝。 */
    String create(RelationChangeAddDTO input, RelationAction action);

    /** 处理当前审批节点，交接和负责人审批互斥，非本人或过期节点拒绝。 */
    void decide(RelationChangeUpdateDTO input, boolean acceptance);

    /** 分页查询供货组合，按登记条件限定范围，越权拒绝，返回可见数据。 */
    PageResult<RelationVO> queryPage(RelationQueryDTO query);

    /**
     * 仅查询补扫失败的可见组合，权限不足或筛选越权时拒绝。
     * @param query 原组合分页与表头条件
     * @return 授权范围内的异常组合
     */
    PageResult<RelationVO> queryScanIncidents(RelationQueryDTO query);

    /** 查看供货组合，按主键限定范围，越权拒绝，返回可见数据。 */
    RelationVO queryDetail(Long id);

    /** 查询同档供货组合，按主键限定范围，越权拒绝，返回可见数据。 */
    List<RelationVO> queryArchive(Long archiveId);

    /** 检查供货组合影响，按主键限定范围，越权拒绝，返回可见数据。 */
    RelationChangeVO queryImpact(Long id);

    /** 分页查询供货组合变更，按登记条件限定范围，越权拒绝，返回可见数据。 */
    PageResult<RelationChangeVO> queryChanges(RelationChangeQueryDTO query);

    /** 查看组合变更申请，按主键限定范围，越权拒绝，返回可见数据。 */
    RelationChangeVO queryChange(Long id);

    /** 修改供货组合说明，按登记条件限定范围，越权拒绝。 */
    void update(RelationUpdateDTO input);

    /** 撤回组合申请，按登记条件限定范围，越权拒绝。 */
    void withdraw(RelationChangeUpdateDTO input);
}
