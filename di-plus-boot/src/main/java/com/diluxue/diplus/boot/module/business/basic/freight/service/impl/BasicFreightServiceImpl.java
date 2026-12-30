package com.diluxue.diplus.boot.module.business.basic.freight.service.impl;

import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.basic.transport.dao.BasicTransportDao;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.entity.BasicTransportEntity;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightExcelVO;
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
import com.diluxue.diplus.boot.module.business.basic.freight.dao.BasicFreightDao;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.query.BasicFreightQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO;
import com.diluxue.diplus.boot.module.business.basic.freight.service.BasicFreightService;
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
 * 分段运价服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicFreightServiceImpl extends ServiceImpl<BasicFreightDao, BasicFreightEntity> implements BasicFreightService {
    private final PageDesignService pageFields;
    private final BasicTransportDao transportDao;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;
    private final PartnerArchiveService archives;
    private final BasicCurrencyService currencies;

    /**
     * 分页查询分段运价。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicFreightVO> queryPage(BasicFreightQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("分段运价 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicFreightEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicFreight", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        // 原档业务列表按已获准的主键批量回填，不逐行查动态字段。
        var result = views(page.getRecords(), false);
        fillPageFields(result);
        return PageUtil.convert2PageResult(page, result);
    }

    /**
     * 查询分段运价详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicFreightVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("分段运价 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicFreightEntity row = super.lambdaQuery().eq(BasicFreightEntity::getId, id).one();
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
    private void fillPageFields(List<BasicFreightVO> rows) {
        // 开放应用继续使用既有契约，历史、导出及其他引用路线不从此方法获取当前值。
        if (!rows.isEmpty() && RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API) {
            // 只按原档主键取值，不接受名称、关联键或客户端附带的扩展。
            pageFields.fill("basicFreight", rows);
        }
    }

    /**
     * 批量转换分段运价视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicFreightVO> views(List<BasicFreightEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicFreightVO> result = BeanUtil.copyList(rows, BasicFreightVO.class);
        // 来源关联批量投影，撤权后不回显主键和名称，导出沿用同一份视图。
        var transportIds = rows.stream().map(BasicFreightEntity::getTransportId).filter(Objects::nonNull).distinct().toList();
        if (!transportIds.isEmpty() && canTransport() && fields.canView("basicFreight", "transportId")) {
            var labels = transportDao.selectBatchIds(transportIds).stream()
                    .collect(Collectors.toMap(BasicTransportEntity::getId, BasicTransportEntity::getName));
            result.forEach(v -> {
                v.setTransportName(labels.get(v.getTransportId()));
                if (v.getTransportName() == null) v.setTransportId(null);
            });
        } else {
            result.forEach(v -> v.setTransportId(null));
        }
        // 历史供应商只回显有权查看的合法身份。
        var supplierIds = rows.stream().map(BasicFreightEntity::getSupplierId).distinct().toList();
        if (!supplierIds.isEmpty() && fields.canView("basicFreight", "supplierId") && archives.canReference(PartnerArchiveEnum.SUPPLIER)) {
            var suppliers = super.baseMapper.suppliers(supplierIds, false, false).stream()
                    .collect(Collectors.toMap(SelectOptionVO::getValue, SelectOptionVO::getLabel));
            result.forEach(v -> {
                v.setSupplierName(suppliers.get(v.getSupplierId()));
                if (v.getSupplierName() == null) v.setSupplierId(null);
            });
        } else {
            result.forEach(v -> v.setSupplierId(null));
        }
        // 批量读取报价币种，历史展示不受有效期限制。来源撤权时连同引用主键一起裁剪。
        var currencyIds = rows.stream().map(BasicFreightEntity::getCurrencyId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!currencyIds.isEmpty() && fields.canView("basicFreight", "currencyId")) {
            // 来源服务仅对同时有编码和名称权限的调用人返回标签。
            var labels = currencies.referenceLabels(currencyIds);
            // 只把可辨认的币种交给表单、历史快照及导出。
            result.forEach(v -> {
                // 主键和名称作为同一授权项处理。
                if (v.getCurrencyId() != null) v.setCurrencyName(labels.get(v.getCurrencyId()));
                if (v.getCurrencyName() == null) v.setCurrencyId(null);
            });
        } else {
            // 不向客户端公开无权的关联键。
            result.forEach(v -> v.setCurrencyId(null));
        }
        auditUsers.fillAuditNames(result, "basicFreight", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicFreightEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicFreightEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setDepart(StringUtils.stripToNull(row.getDepart()));
        row.setDestination(StringUtils.stripToNull(row.getDestination()));
        row.setUnit(StringUtils.stripToNull(row.getUnit()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(BasicFreightAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("分段运价 - 新建, userId: {}", RequestUtil.getRequestUserId());
        return self.getObject().insertPrepared(input);
    }

    /** 单条与批量导入均由代理在同一事务里锁定来源，并逐行生成变更审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增分段运价")
    public String insertPrepared(BasicFreightAddDTO input) {
        var row = BeanUtil.copy(input, BasicFreightEntity.class);
        normalize(row);
        validate(row, null);
        pageFields.validateRequired("basicFreight", row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "相同计价区间已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicFreight",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改分段运价")
    public void update(BasicFreightUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("分段运价 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        check(!old.getApprovedFlag(), "已审核运价请先撤审");
        var original = BeanUtil.copy(old, BasicFreightUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicFreightEntity.class);
        normalize(row);
        // 更新单价需另有调价权限。相同金额的格式变化不构成调价。
        boolean priceChanged = old.getPrice() == null ? row.getPrice() != null
                : row.getPrice() == null || old.getPrice().compareTo(row.getPrice()) != 0;
        // 同一数字改用其他币种也会改变计价，不得仅靠备注编辑权绕过调价审批。
        boolean currencyChanged = !Objects.equals(old.getCurrencyId(), row.getCurrencyId());
        if (currencyChanged) {
            // 已有币种不能降级成缺失币种后走人工确认。
            check(row.getCurrencyId() != null, "已标币种的报价须选择有效币种");
            // 币种变更同时要求本人有权修改该字段。
            fields.requireEdit("basicFreight", "currencyId");
        }
        if (priceChanged || currencyChanged) {
            fields.requireEdit("basicFreight", "price");
            var user = RequestUtil.getUserPermission();
            check(user != null && user.getPermissionList() != null && user.getPermissionList().contains("basic:freight:adjust"), "缺少调价权限");
        }
        validate(row, old);
        pageFields.validateRequired("basicFreight", row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicFreightEntity.class).eq(BasicFreightEntity::getId, old.getId());
        var patch = new BasicFreightEntity();
        update.set(!Objects.equals(old.getName(), row.getName()), BasicFreightEntity::getName, row.getName());
        update.set(!Objects.equals(old.getSupplierId(), row.getSupplierId()), BasicFreightEntity::getSupplierId, row.getSupplierId());
        update.set(!Objects.equals(old.getTransportId(), row.getTransportId()), BasicFreightEntity::getTransportId, row.getTransportId());
        update.set(!Objects.equals(old.getDepart(), row.getDepart()), BasicFreightEntity::getDepart, row.getDepart());
        update.set(!Objects.equals(old.getDestination(), row.getDestination()), BasicFreightEntity::getDestination, row.getDestination());
        update.set(!Objects.equals(old.getBeginDate(), row.getBeginDate()), BasicFreightEntity::getBeginDate, row.getBeginDate());
        update.set(!Objects.equals(old.getEndDate(), row.getEndDate()), BasicFreightEntity::getEndDate, row.getEndDate());
        update.set(!Objects.equals(old.getMinQty(), row.getMinQty()), BasicFreightEntity::getMinQty, row.getMinQty());
        update.set(!Objects.equals(old.getMaxQty(), row.getMaxQty()), BasicFreightEntity::getMaxQty, row.getMaxQty());
        update.set(!Objects.equals(old.getUnit(), row.getUnit()), BasicFreightEntity::getUnit, row.getUnit());
        update.set(priceChanged, BasicFreightEntity::getPrice, row.getPrice());
        // 只更新确实改变的币种，部分更新不覆盖原有引用。
        update.set(currencyChanged, BasicFreightEntity::getCurrencyId, row.getCurrencyId());
        update.set(!Objects.equals(old.getArrivalDays(), row.getArrivalDays()), BasicFreightEntity::getArrivalDays, row.getArrivalDays());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicFreightEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicFreight", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停分段运价")
    public void updateStatus(BasicFreightUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("分段运价 - 启停, id: {}", input.getId());
        fields.requireEdit("basicFreight", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 重新启用历史报价时再次检查所有当前生效的重叠区间。
        if (!input.getDisabledFlag() && row.getApprovedFlag()) eligible(row);
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicFreightEntity(), Wrappers.lambdaUpdate(BasicFreightEntity.class).eq(BasicFreightEntity::getId, row.getId())
                .eq(BasicFreightEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicFreightEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定分段运价记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除分段运价")
    public void delete(BasicFreightUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("分段运价 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!row.getApprovedFlag() && super.baseMapper.history(row.getId()).isEmpty(), "已审核过的运价保留历史，请改用停用");
        persist(row, new BasicFreightEntity(), Wrappers.lambdaUpdate(BasicFreightEntity.class).eq(BasicFreightEntity::getId, row.getId())
                .set(BasicFreightEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicFreightEntity current, BasicFreightEntity patch, LambdaUpdateWrapper<BasicFreightEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "相同计价区间已存在", current.getId());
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
        log.error("分段运价 - 操作被拒绝, id: {}", id, error);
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

    /** 新增或编辑时检查闭区间并锁定有效来源。 */
    private void validate(BasicFreightEntity row, BasicFreightEntity old) {
        check(row.getName() != null && row.getDepart() != null && row.getDestination() != null && row.getUnit() != null, "请补全运价信息");
        check(!row.getBeginDate().isAfter(row.getEndDate()), "生效日期不能晚于截止日期");
        check(row.getMinQty() <= row.getMaxQty(), "起始数量不能大于截止数量");
        // 复核供应商和方式，仅保存有效引用。
        requireSources(row.getSupplierId(), row.getTransportId());
        // 变更计价时复核币种。其他字段修订不强迫换掉历史期间的引用。
        if (old == null || !Objects.equals(old.getCurrencyId(), row.getCurrencyId())
                || old.getPrice().compareTo(row.getPrice()) != 0) {
            // 档案主键由用户指定，有效性由币种服务在事务内加锁确认。
            verifyCurrency(row.getCurrencyId(), null);
        }
    }

    /**
     * 校验单据和运价币种，禁止静默换算。
     * 执行流程：均未标明时保留原试算 -> 有币种时复核字段与来源 -> 双方都指定时拒绝不同币种。
     * @param quote 报价的币种引用
     * @param requested 费用单选定币种，纯运价操作时为空
     * @throws BusinessException 无权、过期或币种冲突时拒绝
     */
    private void verifyCurrency(Long quote, Long requested) {
        if (quote == null && requested == null) return;
        // 避免通过试算差异探测无权查看的币种。
        check(fields.canView("basicFreight", "currencyId"), "缺少报价币种查看权限");
        // 先复核传入币种的来源权限及有效期。无单据上下文时校验报价本身。
        currencies.verifyReference(requested == null ? quote : requested);
        // 同一期间出现多个本位币组时不能按同名猜测。
        check(quote == null || requested == null || quote.equals(requested), "报价币种与单据币种不一致，请核对币种及所属期间");
    }

    /** 来源权限及启停检查与运价处于同一事务。 */
    private void requireSources(Long supplierId, Long transportId) {
        check(fields.canView("basicFreight", "supplierId") && fields.canView("basicFreight", "transportId"), "无权使用运价来源");
        archives.referenceName(PartnerArchiveEnum.SUPPLIER, supplierId);
        requireTransport(transportId);
    }

    /** 供应商行锁串行化同供应商报价，锁后读取最新审核情况。 */
    private void eligible(BasicFreightEntity row) {
        requireSources(row.getSupplierId(), row.getTransportId());
        // 审核及恢复启用时均只允许引用有效币种。
        verifyCurrency(row.getCurrencyId(), null);
        check(!super.baseMapper.overlaps(row), "同路线、方式及单位存在日期与数量均重叠的生效报价");
    }

    /** 事务内锁版本、核对前态、审核后追加不可变报价快照，任一失败回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "运价审核状态变更")
    public void review(BasicFreightUpdateDTO.Review input, boolean approve) {
        log.info("分段运价 - 审核状态变更, id: {}", input.getId());
        // 审核前须能确认所有决定报价的信息。
        requireTerms();
        var row = lock(input.getId(), input.getVersion());
        check(row.getApprovedFlag() != approve, "审核状态已变化");
        if (approve) {
            check(!row.getDisabledFlag(), "停用的运价不能审核");
            eligible(row);
        } else {
            // 过期币种允许撤审后更换，仍需有来源与报价币种查看权。
            if (row.getCurrencyId() != null) {
                // 空引用校验只检查来源访问权，避免过期币种导致无法撤审。
                check(fields.canView("basicFreight", "currencyId"), "缺少报价币种查看权限");
                currencies.verifyReference(null);
            }
            // 撤审允许停用来源，仍需有查看来源的权限。
            check(canTransport() && archives.canReference(PartnerArchiveEnum.SUPPLIER), "缺少来源查询权限");
        }
        persist(row, new BasicFreightEntity(), Wrappers.lambdaUpdate(BasicFreightEntity.class)
                .eq(BasicFreightEntity::getId, row.getId()).eq(BasicFreightEntity::getApprovedFlag, !approve)
                .set(BasicFreightEntity::getApprovedFlag, approve));
        if (approve) check(super.baseMapper.freeze(row.getId()) == 1, "保存审核快照失败");
    }

    /** 防止通过试算、审核探测无权查看的金额及条件。 */
    private void requireTerms() {
        for (String key : List.of("supplierId", "transportId", "depart", "destination", "unit", "price",
                "minQty", "maxQty", "beginDate", "endDate", "approvedFlag", "disabledFlag")) {
            check(fields.canView("basicFreight", key), "缺少运价条件或状态查看权限");
        }
    }

    /** 根据实际发运日期和数量命中唯一启用、已审核报价，拒绝歧义。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BasicFreightVO match(BasicFreightQueryDTO.Match input) {
        log.info("分段运价 - 试算, transportId: {}", input.getTransportId());
        requireTerms();
        requireSources(input.getSupplierId(), input.getTransportId());
        // 计价区间两端均包含，使用锁定读避免与撤审交叉。
        var rows = super.lambdaQuery().eq(BasicFreightEntity::getApprovedFlag, true)
                .eq(BasicFreightEntity::getDisabledFlag, false)
                .eq(BasicFreightEntity::getSupplierId, input.getSupplierId()).eq(BasicFreightEntity::getTransportId, input.getTransportId())
                .eq(BasicFreightEntity::getDepart, input.getDepart().strip()).eq(BasicFreightEntity::getDestination, input.getDestination().strip())
                .eq(BasicFreightEntity::getUnit, input.getUnit().strip())
                .le(BasicFreightEntity::getBeginDate, input.getDate()).ge(BasicFreightEntity::getEndDate, input.getDate())
                .le(BasicFreightEntity::getMinQty, input.getQty()).ge(BasicFreightEntity::getMaxQty, input.getQty())
                .last("LIMIT 2 FOR SHARE").list();
        check(rows.size() == 1, "未匹配到唯一有效运价");
        // 按实际命中的分段检查，不能拿页面最初选中的另一段报价判定。
        verifyCurrency(rows.getFirst().getCurrencyId(), input.getCurrencyId());
        // 原版无币种记录不补填默认币种，由经办人核实后决定是否带入。
        return views(rows, true).get(0);
    }

    /** 审核历史遵循原档案权限，旧价格不会随修订改变。 */
    @Override
    public List<BasicFreightVO> history(Long input) {
        log.info("分段运价 - 查看历史, id: {}", input);
        queryDetail(input);
        return views(super.baseMapper.history(input), false);
    }

    /** 选择有效报价时先复核来源授权。 */
    @Override
    public List<SelectOptionVO> queryOptions() {
        requireTerms();
        check(canTransport() && archives.canReference(PartnerArchiveEnum.SUPPLIER) && fields.canView("basicFreight", "name"), "无权选择报价");
        return super.lambdaQuery().eq(BasicFreightEntity::getDisabledFlag, false)
                .eq(BasicFreightEntity::getApprovedFlag, true)
                .orderByDesc(BasicFreightEntity::getCreateTime, BasicFreightEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), row.getName())).toList();
    }

    /** 运价维护只显示授权的有效供应商。 */
    @Override
    public List<SelectOptionVO> supplierOptions() {
        check(fields.canView("basicFreight", "supplierId") && archives.canReference(PartnerArchiveEnum.SUPPLIER), "无权选择供应商");
        return super.baseMapper.suppliers(null, true, false);
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    @Transactional(readOnly = true)
    public Sheet exportRows(BasicFreightQueryDTO query) {
        log.info("分段运价 - 导出, userId: {}", RequestUtil.getRequestUserId());
        // 与分页列表相同的筛选与来源裁剪，不使用客户端的旧排序项。
        query.setSortItemList(null);
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicFreight", query.getExtensionFilter())), false);
        var fixed = rows.stream().map(v -> {
            var row = new BasicFreightExcelVO();
            row.setName(v.getName());
            row.setSupplierName(v.getSupplierName());
            row.setTransportName(v.getTransportName());
            row.setDepart(v.getDepart());
            row.setDestination(v.getDestination());
            row.setBeginDate(Objects.toString(v.getBeginDate(), null));
            row.setEndDate(Objects.toString(v.getEndDate(), null));
            row.setMinQty(Objects.toString(v.getMinQty(), null));
            row.setMaxQty(Objects.toString(v.getMaxQty(), null));
            row.setUnit(v.getUnit());
            row.setPrice(Objects.toString(v.getPrice(), null));
            // 导出沿用列表已经裁剪的币种标签。
            row.setCurrencyName(v.getCurrencyName());
            row.setArrivalDays(Objects.toString(v.getArrivalDays(), null));
            row.setRemark(v.getRemark());
            row.setApprovedFlag(Boolean.TRUE.equals(v.getApprovedFlag()) ? "是" : "否");
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
        // 只传本次已授权业务行的主键，避免单独拉取整张档案的动态值。
        return new Sheet(fixed, dynamicColumns(rows.stream().map(BasicFreightVO::getId).toList()));
    }

    /** 按当前授权筛选可见主表列，批量取值，空白行保留位置，人员与字典按可见名称输出。 */
    private List<DynamicColumn> dynamicColumns(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        // 排除未展示、已停用、无权查看与明细列。
        var columns = PageWorkbook.reportColumns(pageFields.schema("basicFreight"));
        if (columns.isEmpty()) return List.of();
        // 关联键来自业务查询，保持原筛选排序。
        var entries = ids.stream().map(id -> {
            var entry = new PageRecords.Entry();
            entry.setId(id);
            return entry;
        }).toList();
        // 批量读取时再次核实动态列及人员可见范围。
        pageFields.fill("basicFreight", entries);
        return columns.stream().map(column -> {
            var field = column.field();
            var values = entries.stream().<Object>map(entry ->
                    PageWorkbook.reportText(column, entry.getExtensions().get(field.code()))).toList();
            return new DynamicColumn(field.name() + " [" + field.code() + "]", values);
        }).toList();
    }

    @Resource
    private ObjectProvider<BasicFreightService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicFreightAddDTO> prepared) {
        prepared.forEach(self.getObject()::insertPrepared);
    }
}
