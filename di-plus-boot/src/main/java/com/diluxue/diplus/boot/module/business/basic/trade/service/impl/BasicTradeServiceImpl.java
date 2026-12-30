package com.diluxue.diplus.boot.module.business.basic.trade.service.impl;

import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.boot.module.business.basic.trade.constant.BasicTradeKindEnum;
import java.util.HashSet;
import com.diluxue.diplus.boot.module.business.basic.transport.dao.BasicTransportDao;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.entity.BasicTransportEntity;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeExcelVO;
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
import com.diluxue.diplus.boot.module.business.basic.trade.dao.BasicTradeDao;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.query.BasicTradeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import java.util.List;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 港口与进出口费用服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicTradeServiceImpl extends ServiceImpl<BasicTradeDao, BasicTradeEntity> implements BasicTradeService {
    private final PageDesignService pageFields;
    private final BasicTransportDao transportDao;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;

    /**
     * 分页查询港口与进出口费用。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicTradeVO> queryPage(BasicTradeQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("港口与进出口费用 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicTradeEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicTrade", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        // 原档业务列表按已获准的主键批量回填，不逐行查动态字段。
        var result = views(page.getRecords(), false);
        fillPageFields(result);
        return PageUtil.convert2PageResult(page, result);
    }

    /**
     * 查询港口与进出口费用详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicTradeVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("港口与进出口费用 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicTradeEntity row = super.lambdaQuery().eq(BasicTradeEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        // 详情回填原主键下可见动态值，编辑未修改的字段时保留原值。
        var detail = views(List.of(row), true);
        fillPageFields(detail);
        return detail.getFirst();
    }

    /**
     * 仅原档页面调用 -> 排除开放请求及空结果 -> 复用启用状态、人员范围与可见性过滤。
     *
     * @param rows 已按原业务范围校验的本页记录
     */
    private void fillPageFields(List<BasicTradeVO> rows) {
        // 开放应用继续使用既有契约，历史、导出及其他引用路线不从此方法获取当前值。
        if (!rows.isEmpty() && RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API) {
            // 只按原档主键取值，不接受名称、关联键或客户端附带的扩展。
            pageFields.fill("basicTrade", rows);
        }
    }

    /**
     * 批量转换港口与进出口费用视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicTradeVO> views(List<BasicTradeEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicTradeVO> result = BeanUtil.copyList(rows, BasicTradeVO.class);
        // 来源关联批量投影，撤权后不回显主键和名称，导出沿用同一份视图。
        var transportIds = rows.stream().map(BasicTradeEntity::getTransportId).filter(Objects::nonNull).distinct().toList();
        if (!transportIds.isEmpty() && canTransport() && fields.canView("basicTrade", "transportId")) {
            var labels = transportDao.selectBatchIds(transportIds).stream()
                    .collect(Collectors.toMap(BasicTransportEntity::getId, BasicTransportEntity::getName));
            result.forEach(v -> {
                v.setTransportName(labels.get(v.getTransportId()));
                if (v.getTransportName() == null) v.setTransportId(null);
            });
        } else {
            result.forEach(v -> v.setTransportId(null));
        }
        // 关联上级须同时具备名称和类别权限，避免从路径泄露隐藏资料。
        var parents = rows.stream().map(BasicTradeEntity::getParentId).filter(Objects::nonNull).distinct().toList();
        if (!parents.isEmpty() && canTree()) {
            var labels = super.listByIds(parents).stream().collect(Collectors.toMap(BasicTradeEntity::getId, BasicTradeEntity::getName));
            result.forEach(v -> {
                v.setParentName(labels.get(v.getParentId()));
                if (v.getParentName() == null) v.setParentId(null);
            });
        } else {
            result.forEach(v -> v.setParentId(null));
        }
        auditUsers.fillAuditNames(result, "basicTrade", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicTradeEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicTradeEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setTradeKind(StringUtils.stripToNull(row.getTradeKind()));
        row.setUnit(StringUtils.stripToNull(row.getUnit()));
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增港口与进出口费用")
    public String create(BasicTradeAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("港口与进出口费用 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicTradeEntity.class);
        normalize(row);
        validate(row, null);
        pageFields.validateRequired("basicTrade", row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "同级同运输方式的项目已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicTrade",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改港口与进出口费用")
    public void update(BasicTradeUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("港口与进出口费用 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicTradeUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicTradeEntity.class);
        normalize(row);
        // 更新单价需另有调价权限。相同金额的格式变化不构成调价。
        boolean priceChanged = old.getPrice() == null ? row.getPrice() != null
                : row.getPrice() == null || old.getPrice().compareTo(row.getPrice()) != 0;
        if (priceChanged) {
            fields.requireEdit("basicTrade", "price");
            var user = RequestUtil.getUserPermission();
            check(user != null && user.getPermissionList() != null && user.getPermissionList().contains("basic:trade:adjust"), "缺少调价权限");
        }
        validate(row, old);
        pageFields.validateRequired("basicTrade", row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicTradeEntity.class).eq(BasicTradeEntity::getId, old.getId());
        var patch = new BasicTradeEntity();
        update.set(!Objects.equals(old.getName(), row.getName()), BasicTradeEntity::getName, row.getName());
        update.set(!Objects.equals(old.getTradeKind(), row.getTradeKind()), BasicTradeEntity::getTradeKind, row.getTradeKind());
        update.set(!Objects.equals(old.getParentId(), row.getParentId()), BasicTradeEntity::getParentId, row.getParentId());
        update.set(!Objects.equals(old.getTransportId(), row.getTransportId()), BasicTradeEntity::getTransportId, row.getTransportId());
        update.set(priceChanged, BasicTradeEntity::getPrice, row.getPrice());
        update.set(!Objects.equals(old.getUnit(), row.getUnit()), BasicTradeEntity::getUnit, row.getUnit());
        update.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicTradeEntity::getNameEn, row.getNameEn());
        update.set(!Objects.equals(old.getSortOrder(), row.getSortOrder()), BasicTradeEntity::getSortOrder, row.getSortOrder());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicTradeEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicTrade", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停港口与进出口费用")
    public void updateStatus(BasicTradeUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("港口与进出口费用 - 启停, id: {}", input.getId());
        fields.requireEdit("basicTrade", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        if (input.getDisabledFlag()) {
            check(!super.baseMapper.hasChildren(row.getId()), "存在下级项目，不能停用");
            check(!super.baseMapper.referenced(row.getId()), "已有财务单据引用，不能停用");
        } else {
            validate(row, null);
        }
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicTradeEntity(), Wrappers.lambdaUpdate(BasicTradeEntity.class).eq(BasicTradeEntity::getId, row.getId())
                .eq(BasicTradeEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicTradeEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定港口与进出口费用记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除港口与进出口费用")
    public void delete(BasicTradeUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("港口与进出口费用 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!super.baseMapper.hasChildren(row.getId()), "存在下级项目，不能删除");
        check(!super.baseMapper.referenced(row.getId()), "已有财务单据引用，不能删除");
        persist(row, new BasicTradeEntity(), Wrappers.lambdaUpdate(BasicTradeEntity.class).eq(BasicTradeEntity::getId, row.getId())
                .set(BasicTradeEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicTradeEntity current, BasicTradeEntity patch, LambdaUpdateWrapper<BasicTradeEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "同级同运输方式的项目已存在", current.getId());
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
        log.error("港口与进出口费用 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 运输名称和主键仅在来源查询和名称查看同时具备时使用。 */
    private boolean canTransport() {
        var user = RequestUtil.getUserPermission();
        return user != null && user.getPermissionList() != null && user.getPermissionList().contains("basic:transport:query")
                && fields.canView("basicTransport", "name");
    }

    /** 写入前锁定运输方式，防止并发停用或删除后建立新关联。 */
    private void requireTransport(Long id) {
        check(canTransport(), "缺少运输方式查询或名称查看权限");
        if (id == null) return;
        // 锁定后按当前读核实启用状态。
        check(transportDao.selectOne(Wrappers.lambdaQuery(BasicTransportEntity.class)
                .eq(BasicTransportEntity::getId, id).eq(BasicTransportEntity::getDisabledFlag, false)
                .last("FOR UPDATE")) != null, "运输方式已停用或不可访问");
    }

    /** 费用路径要求上级、名称和类别均可查看。 */
    private boolean canTree() {
        return fields.canView("basicTrade", "parentId") && fields.canView("basicTrade", "name")
                && fields.canView("basicTrade", "tradeKind");
    }

    /** 校验类别与上级、锁定祖先并拒绝循环，关联方式按当前用户权限复核。 */
    private void validate(BasicTradeEntity row, BasicTradeEntity old) {
        var kind = BasicTradeKindEnum.parse(row.getTradeKind());
        check(row.getName() != null && kind != null, "请检查项目名称或类别");
        if (old != null && !Objects.equals(old.getTradeKind(), row.getTradeKind())) {
            check(!super.baseMapper.hasChildren(old.getId()), "有下级的项目不能更改类别");
            check(!super.baseMapper.referenced(old.getId()), "已有财务单据引用，不能更改类别");
        }
        if (row.getTransportId() != null || old != null && old.getTransportId() != null) {
            check(fields.canView("basicTrade", "transportId"), "缺少运输方式查看权限");
            requireTransport(row.getTransportId());
        }
        if (row.getParentId() != null || old != null && old.getParentId() != null) check(canTree(), "缺少费用路径查看权限");
        var seen = new HashSet<Long>();
        seen.add(row.getId());
        Long next = row.getParentId();
        String parent = null;
        while (next != null) {
            check(seen.add(next), "上级项目不能形成循环");
            var node = super.lambdaQuery().eq(BasicTradeEntity::getId, next).last("FOR UPDATE").one();
            check(node != null && !node.getDisabledFlag(), "上级不存在或已停用");
            if (parent == null) parent = node.getTradeKind();
            next = node.getParentId();
        }
        check(kind.accepts(parent), "港杂费请选择港口，费用只能选择同类上级，船东和港口不能挂上级");
    }

    /** 供费用单在本地事务内引用，锁定后再验证类型、启用和只读投影。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BasicTradeVO reference(Long id, String kind) {
        log.info("港口与进出口费用 - 引用, id: {}", id);
        var user = RequestUtil.getUserPermission();
        check(user != null && user.getPermissionList() != null && user.getPermissionList().contains("basic:trade:query"), "缺少进出口费用查询权");
        for (String key : List.of("name", "tradeKind", "price", "unit")) {
            check(fields.canView("basicTrade", key), "缺少费用资料字段权限");
        }
        var row = super.lambdaQuery().eq(BasicTradeEntity::getId, id).last("FOR UPDATE").one();
        check(row != null && !row.getDisabledFlag() && row.getTradeKind().equals(kind), "费用项目已停用或类别不符");
        validate(row, null);
        return views(List.of(row), false).get(0);
    }

    /** 树选择只投影层级、类别和名称，不向目录传递费用金额及审计信息。 */
    @Override
    public List<BasicTradeVO> queryTree() {
        log.info("港口与进出口费用 - 查询目录, userId: {}", RequestUtil.getRequestUserId());
        if (!canTree()) return List.of();
        var rows = super.lambdaQuery().select(BasicTradeEntity::getId, BasicTradeEntity::getParentId,
                        BasicTradeEntity::getTradeKind, BasicTradeEntity::getName, BasicTradeEntity::getVersion)
                .eq(BasicTradeEntity::getDisabledFlag, false)
                .orderByAsc(BasicTradeEntity::getSortOrder).orderByDesc(BasicTradeEntity::getCreateTime, BasicTradeEntity::getId)
                .list();
        return BeanUtil.copyList(rows, BasicTradeVO.class);
    }

    /** 上级备选按类别和名称展示，停用后原引用仍可回显。 */
    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicTrade", "name") || !fields.canView("basicTrade", "tradeKind")) return List.of();
        return super.lambdaQuery().eq(BasicTradeEntity::getDisabledFlag, false)
                .orderByAsc(BasicTradeEntity::getSortOrder).orderByDesc(BasicTradeEntity::getCreateTime, BasicTradeEntity::getId)
                .list().stream().map(row -> new SelectOptionVO(row.getId(), row.getTradeKind() + " · " + row.getName())).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    @Transactional(readOnly = true)
    public Sheet exportRows(BasicTradeQueryDTO query) {
        log.info("港口与进出口费用 - 导出, userId: {}", RequestUtil.getRequestUserId());
        // 与分页列表相同的筛选与来源裁剪，不使用客户端的旧排序项。
        query.setSortItemList(null);
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicTrade", query.getExtensionFilter())), false);
        var fixed = rows.stream().map(v -> {
            var row = new BasicTradeExcelVO();
            row.setName(v.getName());
            row.setTradeKind(v.getTradeKind());
            row.setParentName(v.getParentName());
            row.setTransportName(v.getTransportName());
            row.setPrice(Objects.toString(v.getPrice(), null));
            row.setUnit(v.getUnit());
            row.setNameEn(v.getNameEn());
            row.setSortOrder(Objects.toString(v.getSortOrder(), null));
            row.setRemark(v.getRemark());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
        // 只传本次已授权业务行的主键，避免单独拉取整张档案的动态值。
        return new Sheet(fixed, dynamicColumns(rows.stream().map(BasicTradeVO::getId).toList()));
    }

    /** 按当前授权筛选可见主表列，批量取值，空白行保留位置，人员与字典按可见名称输出。 */
    private List<DynamicColumn> dynamicColumns(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        // 排除未展示、已停用、无权查看与明细列。
        var columns = PageWorkbook.reportColumns(pageFields.schema("basicTrade"));
        if (columns.isEmpty()) return List.of();
        // 关联键来自业务查询，保持原筛选排序。
        var entries = ids.stream().map(id -> {
            var entry = new PageRecords.Entry();
            entry.setId(id);
            return entry;
        }).toList();
        // 批量读取时再次核实动态列及人员可见范围。
        pageFields.fill("basicTrade", entries);
        return columns.stream().map(column -> {
            var field = column.field();
            var values = entries.stream().<Object>map(entry ->
                    PageWorkbook.reportText(column, entry.getExtensions().get(field.code()))).toList();
            return new DynamicColumn(field.name() + " [" + field.code() + "]", values);
        }).toList();
    }

}
