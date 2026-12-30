package com.diluxue.diplus.boot.module.business.basic.currency.service.impl;

import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyExcelVO;
import org.springframework.beans.factory.ObjectProvider;
import java.util.ArrayList;
import java.time.YearMonth;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.sql.SQLException;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import org.springframework.transaction.annotation.Isolation;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.base.common.util.DateUtil;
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
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.query.BasicCurrencyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 币种档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicCurrencyServiceImpl extends ServiceImpl<BasicCurrencyDao, BasicCurrencyEntity> implements BasicCurrencyService {
    /** MySQL 非阻塞锁冲突，驱动可能只携带错误号。 */
    private static final int ER_LOCK_NOWAIT = 3572;

    @Resource
    private TradeFeeDao tradeFeeDao;

    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    private final FieldAccess fields;
    private final ObjectProvider<BasicCurrencyService> self;
    private final ProductItemRouteDao productItemRouteDao;

    /**
     * 分页查询币种档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicCurrencyVO> queryPage(BasicCurrencyQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("币种档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicCurrencyEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicCurrency", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询币种档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicCurrencyVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("币种档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicCurrencyEntity row = super.lambdaQuery().eq(BasicCurrencyEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换币种档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicCurrencyVO> views(List<BasicCurrencyEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicCurrencyVO> result = BeanUtil.copyList(rows, BasicCurrencyVO.class);
        if (canReference() && fields.canView("basicCurrency", "standardId") && fields.canView("basicCurrency", "baseFlag")) {
            var labels = referenceLabels(rows.stream().map(BasicCurrencyEntity::getStandardId)
                    .filter(Objects::nonNull).collect(Collectors.toSet()));
            result.forEach(row -> row.setStandardName(row.getStandardId() == null ? null : labels.get(row.getStandardId())));
        } else {
            result.forEach(row -> row.setStandardId(null));
        }
        auditUsers.fillAuditNames(result, "basicCurrency", detail);
        return result;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicCurrencyEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicCurrencyEntity row) {
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        if (row.getDefaultFlag() == null) row.setDefaultFlag(false);
        row.setSymbol(StringUtils.stripToNull(row.getSymbol()));
        if (row.getBaseFlag() == null) row.setBaseFlag(false);
        row.setExchangeRateType(StringUtils.stripToNull(row.getExchangeRateType()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增币种档案")
    public String create(BasicCurrencyAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("币种档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicCurrencyEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "币种编码与期间冲突", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicCurrency",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改币种档案")
    public void update(BasicCurrencyUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("币种档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicCurrencyUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicCurrencyEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicCurrencyEntity.class).eq(BasicCurrencyEntity::getId, old.getId());
        var patch = new BasicCurrencyEntity();
        update.set(!Objects.equals(old.getDefaultFlag(), row.getDefaultFlag()), BasicCurrencyEntity::getDefaultFlag, row.getDefaultFlag());
        update.set(!Objects.equals(old.getStandardId(), row.getStandardId()), BasicCurrencyEntity::getStandardId, row.getStandardId());
        update.set(!Objects.equals(old.getCode(), row.getCode()), BasicCurrencyEntity::getCode, row.getCode());
        update.set(!Objects.equals(old.getName(), row.getName()), BasicCurrencyEntity::getName, row.getName());
        update.set(!Objects.equals(old.getSymbol(), row.getSymbol()), BasicCurrencyEntity::getSymbol, row.getSymbol());
        update.set(!Objects.equals(old.getBaseFlag(), row.getBaseFlag()), BasicCurrencyEntity::getBaseFlag, row.getBaseFlag());
        update.set(rateChanged(old.getExchangeRate(), row.getExchangeRate()), BasicCurrencyEntity::getExchangeRate, row.getExchangeRate());
        update.set(!Objects.equals(old.getExchangeRateType(), row.getExchangeRateType()), BasicCurrencyEntity::getExchangeRateType, row.getExchangeRateType());
        update.set(rateChanged(old.getInExchangeRate(), row.getInExchangeRate()), BasicCurrencyEntity::getInExchangeRate, row.getInExchangeRate());
        update.set(rateChanged(old.getOutExchangeRate(), row.getOutExchangeRate()), BasicCurrencyEntity::getOutExchangeRate, row.getOutExchangeRate());
        update.set(!Objects.equals(old.getBeginDate(), row.getBeginDate()), BasicCurrencyEntity::getBeginDate, row.getBeginDate());
        update.set(!Objects.equals(old.getEndDate(), row.getEndDate()), BasicCurrencyEntity::getEndDate, row.getEndDate());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicCurrency", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：锁定可见记录 -> 排除引用 -> 在范围内按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除币种档案")
    public void delete(BasicCurrencyUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("币种档案 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        // 先复核跨出库单发票的所有历史行，避免删除仍在使用的本位币。
        preserveInvoiceCurrency(row, null);
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据引用，不能删除");
        requireUnused(row);
        persist(row, new BasicCurrencyEntity(), Wrappers.lambdaUpdate(BasicCurrencyEntity.class).eq(BasicCurrencyEntity::getId, row.getId())
                .set(BasicCurrencyEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicCurrencyEntity current, BasicCurrencyEntity patch, LambdaUpdateWrapper<BasicCurrencyEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "币种编码与期间冲突", current.getId());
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
        log.error("币种档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }


    /** 仅小数尾零不同属于同一个汇率，不能产生虚假修改和版本冲突。 */
    private static boolean rateChanged(BigDecimal oldRate, BigDecimal rate) {
        return oldRate == null || rate == null ? oldRate != rate : oldRate.compareTo(rate) != 0;
    }

    /** 同一编码允许不同期间，首尾均含当日。锁定索引范围，避免两笔并发写入穿透校验。 */
    private void validate(BasicCurrencyEntity row, BasicCurrencyEntity old) {
        var begin = row.getBeginDate();
        var end = row.getEndDate();
        check(begin == null || end == null || !begin.isAfter(end), "截止日期不能早于生效日期");
        // 只检查合并授权字段后的实际变化，普通字段编辑不读取发票。
        if (old != null) preserveInvoiceCurrency(old, row);
        check(!baseMapper.overlaps(row), "该币种在此期间已有汇率，请调整生效日期或截止日期");
        if (Boolean.TRUE.equals(row.getBaseFlag())) {
            check(!baseMapper.otherBase(row), "已有其他本位币，请先取消原本位币");
        }
        if (old != null && (!Objects.equals(row.getCode(), old.getCode())
                || !Objects.equals(row.getStandardId(), old.getStandardId())
                || Boolean.TRUE.equals(old.getBaseFlag()) && !row.getBaseFlag())) requireUnused(old);
        if (row.getStandardId() != null) {
            check(!row.getBaseFlag() && !row.getStandardId().equals(row.getId()), "本位币不能挂靠本位币");
            if (old == null || !Objects.equals(old.getStandardId(), row.getStandardId())) {
                requireStandardAccess();
                check(super.lambdaQuery().eq(BasicCurrencyEntity::getId, row.getStandardId())
                        .eq(BasicCurrencyEntity::getBaseFlag, true).last("FOR SHARE").one() != null, "请重新选择本位币");
            }
        }
        if (row.getDefaultFlag() && (old == null || !old.getDefaultFlag())) {
            var previous = super.lambdaQuery().eq(BasicCurrencyEntity::getDefaultFlag, true).last("FOR UPDATE").one();
            if (previous != null) {
                var permission = RequestUtil.getUserPermission();
                check(permission.getPermissionList().contains("basic:currency:update"), "替换默认币种需要修改权限");
                fields.requireEdit("basicCurrency", "defaultFlag");
                self.getObject().unsetDefault(previous);
            }
        }
    }

    /**
     * 复核分行出口票使用的本位币。确定旧身份 -> 删除或身份变更检查全部引用，否则只查超出新期间的明细
     * -> 已引用时拒绝，遇锁竞争立即退出，避免持币种行锁等待发票。
     *
     * @param old 已锁定的原档案
     * @param row 按权限合并并规范化的新资料，删除时为空
     * @throws BusinessException 已用日期或币种身份会失效，或引用正在变更
     */
    private void preserveInvoiceCurrency(BasicCurrencyEntity old, BasicCurrencyEntity row) {
        // 新分行票按出库日匹配本位币，不以默认标记、买卖汇率或币种符号核价。
        if (!Boolean.TRUE.equals(old.getBaseFlag())) return;
        // 更换编码、撤销本位币、改归属或清空名称会导致原票无法复核。
        boolean identityChanged = row == null || !Boolean.TRUE.equals(row.getBaseFlag())
                || !Objects.equals(old.getCode(), row.getCode())
                || !Objects.equals(old.getStandardId(), row.getStandardId()) || StringUtils.isBlank(row.getName());
        // 生效日后移才可能排除旧单，空下界表示不限。
        LocalDate begin = !identityChanged && row.getBeginDate() != null
                && (old.getBeginDate() == null || row.getBeginDate().isAfter(old.getBeginDate())) ? row.getBeginDate() : null;
        // 截止日提前才可能排除旧单，空上界表示不限。两个边界都包含当天。
        LocalDate end = !identityChanged && row.getEndDate() != null
                && (old.getEndDate() == null || row.getEndDate().isBefore(old.getEndDate())) ? row.getEndDate() : null;
        if (!identityChanged && begin == null && end == null) return;
        try {
            // 不按当前人财务可见范围缩小保护范围，只取布尔结果，禁止带出单号和明细。
            check(!tradeFeeDao.blocksCurrencyChange(old.getId(), begin, end),
                    "币种已被引用，不能删除、变更本位币身份或排除已使用的日期");
        } catch (DataAccessException ex) {
            // 只翻译已知的锁冲突，语法、连接等其他数据库故障仍按原异常回滚。
            if (!(ex instanceof PessimisticLockingFailureException)
                    && !(ex.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == ER_LOCK_NOWAIT)) {
                throw ex;
            }
            // 不在响应中展示锁持有人、财务单号或数据库原文。
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "币种关联资料正在办理，请刷新后重试", old.getId());
        }
    }

    /** 公司持有币种记录的外部引用，修改编码及删除前检查。 */
    private void requireUnused(BasicCurrencyEntity row) {
        check(!baseMapper.referenced(row.getId()), "币种已被引用，不能删除或更换编码");
        // 反向引用锁检：存在未删除款工艺路线引用当前币种时禁止删除或更换编码
        check(!productItemRouteDao.existsByCurrencyId(row.getId()), "币种已被款工艺路线引用，不能删除或更换编码");
    }

    /** 来源权限独立于公司档案授权。 */
    private boolean canReference() {
        var permission = RequestUtil.getUserPermission();
        return permission != null && permission.getPermissionList() != null
                && permission.getPermissionList().contains("basic:currency:query")
                && fields.canView("basicCurrency", "code") && fields.canView("basicCurrency", "name");
    }

    /** 当前可选范围按上海业务日判断，历史关联仍可回显。 */
    private LambdaQueryWrapper<BasicCurrencyEntity> effective() {
        var today = DateUtil.today();
        return Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .and(q -> q.isNull(BasicCurrencyEntity::getBeginDate).or().le(BasicCurrencyEntity::getBeginDate, today))
                .and(q -> q.isNull(BasicCurrencyEntity::getEndDate).or().ge(BasicCurrencyEntity::getEndDate, today));
    }

    @Override
    public List<SelectOptionVO> importOptions() {
        if (!canReference()) return List.of();
        // 使用原始名称判断重名，界面上的本位币提示不参与自动定位。
        return super.list(effective()).stream().map(r -> new SelectOptionVO(r.getId(), label(r))).toList();
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!canReference()) return List.of();
        var rows = super.list(effective()
                .orderByDesc(fields.canView("basicCurrency", "defaultFlag"), BasicCurrencyEntity::getDefaultFlag)
                .orderByDesc(BasicCurrencyEntity::getCreateTime, BasicCurrencyEntity::getId));
        // 同一币种可能在不同本位币组下同时有效。只在重名且有分组查看权时补充归属。
        var counts = rows.stream().collect(Collectors.groupingBy(this::label, Collectors.counting()));
        var groups = fields.canView("basicCurrency", "standardId") && fields.canView("basicCurrency", "baseFlag")
                ? referenceLabels(rows.stream().map(BasicCurrencyEntity::getStandardId)
                        .filter(Objects::nonNull).collect(Collectors.toSet())) : Map.<Long, String>of();
        return rows.stream().map(row -> {
            String text = label(row);
            if (counts.get(text) > 1 && row.getStandardId() != null && groups.containsKey(row.getStandardId())) {
                text += "（" + groups.get(row.getStandardId()) + "）";
            }
            return new SelectOptionVO(row.getId(), text);
        }).toList();
    }

    /** 来源名称统一包含编码，避免同名误选。 */
    private String label(BasicCurrencyEntity row) {
        return row.getCode() + " · " + row.getName();
    }

    @Override
    public Map<Long, String> referenceLabels(Set<Long> ids) {
        if (ids.isEmpty() || !canReference()) return Map.of();
        return super.listByIds(ids).stream().collect(Collectors.toMap(BasicCurrencyEntity::getId, this::label));
    }

    @Override
    public void verifyReference(Long id) {
        if (!canReference()) throw failure(UserErrorCode.NO_PERMISSION, "无权使用币种档案", null);
        if (id == null) return;
        check(super.getOne(effective().eq(BasicCurrencyEntity::getId, id).last("FOR SHARE")) != null,
                "币种不存在或不在有效期内，请重新选择");
    }

    private void requireStandardAccess() {
        if (!canReference() || !fields.canView("basicCurrency", "baseFlag")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    @Override
    public List<SelectOptionVO> standards() {
        requireStandardAccess();
        return super.lambdaQuery().eq(BasicCurrencyEntity::getBaseFlag, true)
                .orderByDesc(BasicCurrencyEntity::getBeginDate).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), label(row)
                        + (fields.canView("basicCurrency", "beginDate") && row.getBeginDate() != null
                        ? " · " + row.getBeginDate() : ""))).toList();
    }

    @Override
    public BasicCurrencyVO defaultCurrency() {
        if (!canReference() || !fields.canView("basicCurrency", "defaultFlag")) return null;
        var row = super.getOne(effective().eq(BasicCurrencyEntity::getDefaultFlag, true));
        return row == null ? null : views(List.of(row), false).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#previous.id", operation = "切换默认币种")
    public void unsetDefault(BasicCurrencyEntity previous) {
        persist(previous, new BasicCurrencyEntity(), Wrappers.lambdaUpdate(BasicCurrencyEntity.class)
                .eq(BasicCurrencyEntity::getId, previous.getId()).set(BasicCurrencyEntity::getDefaultFlag, false));
    }

    /** 手动复制填满当月。按原行版本重读，缺失或无权限时整个批次不落库。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public List<MonthResult> copyMonth(List<Source> sources, boolean preview) {
        check(sources != null && !sources.isEmpty() && sources.size() <= 500, "请选择 1 到 500 条汇率");
        var versions = new java.util.TreeMap<Long, Integer>();
        for (var s : sources) {
            check(s != null && s.id() != null && s.id().matches("[1-9][0-9]{0,18}")
                    && (s.id().length() < 19 || s.id().compareTo(Long.toString(Long.MAX_VALUE)) <= 0) && s.version() != null, "请刷新币种列表");
            versions.put(Long.valueOf(s.id()), s.version());
        }
        var rows = super.lambdaQuery().in(BasicCurrencyEntity::getId, versions.keySet())
                .orderByDesc(BasicCurrencyEntity::getBeginDate, BasicCurrencyEntity::getId).last("FOR UPDATE").list();
        check(rows.size() == versions.size(), "币种已变更，请刷新");
        for (var row : rows) {
            check(row.getVersion().equals(versions.get(row.getId())), "币种已变更，请刷新");
            if (row.getStandardId() != null) requireStandardAccess();
        }
        for (var key : List.of("code", "name", "symbol", "baseFlag", "exchangeRate", "exchangeRateType",
                "inExchangeRate", "outExchangeRate", "beginDate", "endDate", "standardId")) {
            if (!fields.canView("basicCurrency", key)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            fields.requireEdit("basicCurrency", key);
        }
        RequestUtil.verifyCurrentSession();
        return plan(rows, YearMonth.from(DateUtil.today()), false, preview);
    }

    /** 仅供内部定时任务调用。只处理上月内起止日期完整的记录，长期和跨月记录保持原样。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public List<MonthResult> carryForward(YearMonth month) {
        var rows = super.lambdaQuery().ge(BasicCurrencyEntity::getBeginDate, month.minusMonths(1).atDay(1))
                .lt(BasicCurrencyEntity::getEndDate, month.atDay(1))
                .orderByAsc(BasicCurrencyEntity::getBeginDate, BasicCurrencyEntity::getId).last("FOR UPDATE").list();
        return plan(rows, month, true, false);
    }

    private List<MonthResult> plan(List<BasicCurrencyEntity> rows, YearMonth month, boolean automatic, boolean preview) {
        var results = new ArrayList<MonthResult>();
        var accepted = new ArrayList<BasicCurrencyEntity>();
        for (var source : rows) {
            var period = BeanUtil.copy(BeanUtil.copy(source, BasicCurrencyAddDTO.class), BasicCurrencyEntity.class);
            period.setDefaultFlag(false);
            LocalDate start = month.atDay(1);
            LocalDate end = month.atEndOfMonth();
            if (automatic) {
                start = source.getBeginDate().plusMonths(1);
                if (!source.getEndDate().equals(month.minusMonths(1).atEndOfMonth())) end = source.getEndDate().plusMonths(1);
            }
            period.setBeginDate(start);
            period.setEndDate(end);
            boolean duplicate = accepted.stream().anyMatch(other -> overlaps(other, period));
            boolean ready = !duplicate && !baseMapper.overlaps(period);
            if (ready) {
                accepted.add(period);
                if (!preview) self.getObject().insertPeriod(period);
            }
            // 手工预览已经逐条复核用户所选来源及字段权。不得通过编码或预览顺序关联其他期间。
            String sourceId = !automatic && preview && RequestUtil.getOpenAccount() == null
                    && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API ? source.getId().toString() : null;
            // 实际复制、自动结转及外部应用保留原有返回内容。
            results.add(new MonthResult(source.getCode(), start.toString(), end.toString(), ready,
                    ready ? (preview ? "可复制" : "已复制") : duplicate ? "与本批其他行冲突，跳过" : "期间已有汇率，跳过", sourceId));
        }
        return results;
    }

    private boolean overlaps(BasicCurrencyEntity a, BasicCurrencyEntity b) {
        return Objects.equals(a.getCode(), b.getCode()) && Objects.equals(a.getStandardId(), b.getStandardId())
                && !a.getEndDate().isBefore(b.getBeginDate()) && !a.getBeginDate().isAfter(b.getEndDate());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "月度汇率复制")
    public String insertPeriod(BasicCurrencyEntity period) {
        check(super.save(period), "汇率复制失败");
        pageFields.save("basicCurrency", period.getId(), null, true);
        return period.getId().toString();
    }

    /**
     * 按列表范围导出业务列与只读审计信息。
     * 执行流程：复用列表条件 -> 批量填充授权姓名 -> 转换时间，空值留空 -> 由 ExcelUtil 按字段权限裁列。
     * @param query 列表筛选及排序
     * @return 含授权姓名且不携带人员主键的导出行
     */
    @Override
    public List<BasicCurrencyExcelVO> exportRows(BasicCurrencyQueryDTO query) {
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicCurrency", query.getExtensionFilter())), false);
        return rows.stream().map(v -> {
            var row = new BasicCurrencyExcelVO();
            row.setCode(v.getCode());
            row.setName(v.getName());
            row.setSymbol(v.getSymbol());
            row.setBaseFlag(Boolean.TRUE.equals(v.getBaseFlag()) ? "是" : "否");
            row.setExchangeRate(v.getExchangeRate() == null ? null : v.getExchangeRate().stripTrailingZeros().toPlainString());
            row.setExchangeRateType(v.getExchangeRateType());
            row.setInExchangeRate(v.getInExchangeRate() == null ? null : v.getInExchangeRate().stripTrailingZeros().toPlainString());
            row.setOutExchangeRate(v.getOutExchangeRate() == null ? null : v.getOutExchangeRate().stripTrailingZeros().toPlainString());
            row.setBeginDate(Objects.toString(v.getBeginDate(), ""));
            row.setEndDate(Objects.toString(v.getEndDate(), ""));
            row.setDefaultFlag(Boolean.TRUE.equals(v.getDefaultFlag()) ? "是" : "否");
            row.setStandardName(v.getStandardName());
            // 沿用列表已按人员范围及来源授权裁剪的姓名，不能用人员主键补位。
            row.setCreateByName(v.getCreateByName());
            row.setUpdateByName(v.getUpdateByName());
            // 和页面使用同一业务时间，历史空时间不产生占位日期。
            row.setCreateTime(v.getCreateTime() == null ? null : DateUtil.format(v.getCreateTime(), DateFormatterEnum.YMD_HMS));
            row.setUpdateTime(v.getUpdateTime() == null ? null : DateUtil.format(v.getUpdateTime(), DateFormatterEnum.YMD_HMS));
            return row;
        }).toList();
    }

    /** 仅由有权查看币种、汇率的调用者获取当日有效候选，历史期间不参与自动匹配。 */
    @Override
    public List<BasicCurrencyVO> effectiveRates() {
        if (!canReference() || !fields.canView("basicCurrency", "exchangeRate")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        return views(super.list(effective()), false);
    }
}
