package com.diluxue.diplus.boot.module.business.basic.covenant.service.impl;

import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.covenant.dao.BasicCovenantDao;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.query.BasicCovenantQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 合同条款档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicCovenantServiceImpl extends ServiceImpl<BasicCovenantDao, BasicCovenantEntity> implements BasicCovenantService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;

    /**
     * 分页查询合同条款档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicCovenantVO> queryPage(BasicCovenantQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("合同条款档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicCovenantEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicCovenant", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询合同条款档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicCovenantVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("合同条款档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicCovenantEntity row = super.lambdaQuery().eq(BasicCovenantEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换合同条款档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicCovenantVO> views(List<BasicCovenantEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicCovenantVO> result = BeanUtil.copyList(rows, BasicCovenantVO.class);
        auditUsers.fillAuditNames(result, "basicCovenant", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicCovenantEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicCovenantEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setCovenantType(StringUtils.stripToNull(row.getCovenantType()));
        row.setPayType(StringUtils.stripToNull(row.getPayType()));
        if (row.getDefaultFlag() == null) row.setDefaultFlag(false);
        row.setCovenant(StringUtils.stripToNull(row.getCovenant()));
        row.setCovenantTw(StringUtils.stripToNull(row.getCovenantTw()));
        row.setCovenantEn(StringUtils.stripToNull(row.getCovenantEn()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增合同条款档案")
    public String create(BasicCovenantAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("合同条款档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicCovenantEntity.class);
        normalize(row);
        validate(row);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "名称或默认设置重复", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicCovenant",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改合同条款档案")
    public void update(BasicCovenantUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("合同条款档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicCovenantUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicCovenantEntity.class);
        normalize(row);
        validate(row);
        // 修改被引用的适用单据将使原单据的合同来源失配，其他字段仍可正常维护。
        if (!Objects.equals(old.getCovenantType(), row.getCovenantType())) {
            // 在合同锁内检查引用，避免员工看见其他部门的单据信息。
            check(!super.baseMapper.usedByOrder(old.getId()), "已有单据或往来单位引用，不能更改适用单据");
        }
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicCovenantEntity.class).eq(BasicCovenantEntity::getId, old.getId());
        var patch = new BasicCovenantEntity();
        update.set(!Objects.equals(old.getName(), row.getName()), BasicCovenantEntity::getName, row.getName());
        update.set(!Objects.equals(old.getCovenantType(), row.getCovenantType()), BasicCovenantEntity::getCovenantType, row.getCovenantType());
        update.set(!Objects.equals(old.getPayType(), row.getPayType()), BasicCovenantEntity::getPayType, row.getPayType());
        update.set(!Objects.equals(old.getDefaultFlag(), row.getDefaultFlag()), BasicCovenantEntity::getDefaultFlag, row.getDefaultFlag());
        update.set(!Objects.equals(old.getCovenant(), row.getCovenant()), BasicCovenantEntity::getCovenant, row.getCovenant());
        update.set(!Objects.equals(old.getCovenantTw(), row.getCovenantTw()), BasicCovenantEntity::getCovenantTw, row.getCovenantTw());
        update.set(!Objects.equals(old.getCovenantEn(), row.getCovenantEn()), BasicCovenantEntity::getCovenantEn, row.getCovenantEn());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicCovenant", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停合同条款档案")
    public void updateStatus(BasicCovenantUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("合同条款档案 - 启停, id: {}", input.getId());
        fields.requireEdit("basicCovenant", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicCovenantEntity(), Wrappers.lambdaUpdate(BasicCovenantEntity.class).eq(BasicCovenantEntity::getId, row.getId())
                .eq(BasicCovenantEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicCovenantEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定档案记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除合同条款档案")
    public void delete(BasicCovenantUpdateDTO input) {
        // 逻辑删除只影响后续选择，不改写已保存的业务快照。
        log.info("合同条款档案 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据或往来单位引用，不能删除");
        persist(row, new BasicCovenantEntity(), Wrappers.lambdaUpdate(BasicCovenantEntity.class).eq(BasicCovenantEntity::getId, row.getId())
                .set(BasicCovenantEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicCovenantEntity current, BasicCovenantEntity patch, LambdaUpdateWrapper<BasicCovenantEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "名称或默认设置重复", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("合同条款档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 核对规范化后的档案，导入与手工保存共用校验。 */
    private void validate(BasicCovenantEntity row) {
        check(row.getCovenantType() != null && row.getCovenantType().equals(BasicCovenantService.importType(row.getCovenantType())), "请选择适用单据");
        check(row.getCovenant() != null, "请填写条款正文");
    }

    /** 执行流程：校验来源及目标字段 -> 重查启用状态 -> 返回条款类型和名称。 */
    @Override
    public SelectOptionVO queryReference(Long id) {
        if (!fields.canView("basicCovenant", "name") || !fields.canView("basicCovenant", "covenantType")
                || !fields.canView("partnerSupplierAddress", "covenantName")
                || (!fields.canEdit("partnerSupplierAddress", "covenantName")
                && !fields.canEdit("partnerSupplierAddressCreate", "covenantName"))) {
            throw failure(UserErrorCode.NO_PERMISSION, "无权带入合同条款标签", id);
        }
        var row = super.lambdaQuery().select(BasicCovenantEntity::getId, BasicCovenantEntity::getName, BasicCovenantEntity::getCovenantType)
                .eq(BasicCovenantEntity::getId, id).eq(BasicCovenantEntity::getDisabledFlag, false).one();
        if (row == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "合同条款已停用或移除，请重新选择", id);
        return new SelectOptionVO(id, row.getCovenantType() + " · " + row.getName());
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicCovenant", "name")) return List.of();
        boolean showType = fields.canView("basicCovenant", "covenantType");
        return super.lambdaQuery().select(BasicCovenantEntity::getId, BasicCovenantEntity::getName, BasicCovenantEntity::getCovenantType)
                .eq(BasicCovenantEntity::getDisabledFlag, false)
                .orderByDesc(BasicCovenantEntity::getCreateTime, BasicCovenantEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), showType ? row.getCovenantType() + " · " + row.getName() : row.getName())).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    public List<BasicCovenantExcelVO> exportRows(BasicCovenantQueryDTO query) {
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicCovenant", query.getExtensionFilter())), false);
        return rows.stream().map(v -> {
            var row = new BasicCovenantExcelVO();
            row.setName(v.getName());
            row.setCovenantType(v.getCovenantType());
            row.setPayType(v.getPayType());
            row.setDefaultFlag(Boolean.TRUE.equals(v.getDefaultFlag()) ? "是" : "否");
            row.setCovenant(v.getCovenant());
            row.setCovenantTw(v.getCovenantTw());
            row.setCovenantEn(v.getCovenantEn());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
    }

    @Resource
    private org.springframework.beans.factory.ObjectProvider<BasicCovenantService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicCovenantAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}
