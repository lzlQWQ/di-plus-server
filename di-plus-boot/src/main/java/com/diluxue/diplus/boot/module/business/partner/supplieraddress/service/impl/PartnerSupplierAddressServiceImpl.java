package com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.impl;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import java.util.Set;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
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
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query.PartnerSupplierAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 供应商地址档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerSupplierAddressServiceImpl extends ServiceImpl<PartnerSupplierAddressDao, PartnerSupplierAddressEntity> implements PartnerSupplierAddressService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;

    /** 账务科目由共享档案授权后使用。 */
    @Resource
    private SupplyReferences supply;
    private final PartnerArchiveService archives;
    private final BasicCountryService countries;
    private final BasicCurrencyService currencies;

    /** 按单据类型与名称区分同名条款。 */
    @Resource
    private BasicCovenantService covenants;

    /**
     * 分页查询供应商地址档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<PartnerSupplierAddressVO> queryPage(PartnerSupplierAddressQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("供应商地址档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<PartnerSupplierAddressEntity> page = super.page(PageUtil.convert2PageQuery(query), scope(query));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询供应商地址档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PartnerSupplierAddressVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("供应商地址档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        PartnerSupplierAddressEntity row = super.lambdaQuery().eq(PartnerSupplierAddressEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        checkOwner(row.getSupplierId());
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换供应商地址档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<PartnerSupplierAddressVO> views(List<PartnerSupplierAddressEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<PartnerSupplierAddressVO> result = BeanUtil.copyList(rows, PartnerSupplierAddressVO.class);
        fillReferences(result, detail);
        auditUsers.fillAuditNames(result, "partnerSupplierAddress", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private PartnerSupplierAddressEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        var row = super.getById(id);
        checkOwner(row.getSupplierId());
        return row;
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(PartnerSupplierAddressEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setLinkAddress(StringUtils.stripToNull(row.getLinkAddress()));
        row.setLinkName(StringUtils.stripToNull(row.getLinkName()));
        row.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
        row.setEmail(StringUtils.stripToNull(row.getEmail()));
        row.setFaxNumber(StringUtils.stripToNull(row.getFaxNumber()));
        row.setOtherAddress(StringUtils.stripToNull(row.getOtherAddress()));
        row.setPlaceOrigin(StringUtils.stripToNull(row.getPlaceOrigin()));
        row.setDeliveryType(StringUtils.stripToNull(row.getDeliveryType()));
        row.setPayType(StringUtils.stripToNull(row.getPayType()));
        row.setInvoiceType(StringUtils.stripToNull(row.getInvoiceType()));
        row.setStandardMoney(StringUtils.stripToNull(row.getStandardMoney()));
        row.setPayee(StringUtils.stripToNull(row.getPayee()));
        row.setBankName(StringUtils.stripToNull(row.getBankName()));
        row.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
        row.setBankAccountTwo(StringUtils.stripToNull(row.getBankAccountTwo()));
        row.setAlipayAccount(StringUtils.stripToNull(row.getAlipayAccount()));
        row.setCreditCode(StringUtils.stripToNull(row.getCreditCode()));
        row.setEnterpriseTaxNumber(StringUtils.stripToNull(row.getEnterpriseTaxNumber()));
        row.setVoucherSubjectName(StringUtils.stripToNull(row.getVoucherSubjectName()));
        row.setCovenantName(StringUtils.stripToNull(row.getCovenantName()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增供应商地址档案")
    public String create(PartnerSupplierAddressAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("供应商地址档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, PartnerSupplierAddressEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "地址已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("partnerSupplierAddress",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改供应商地址档案")
    public void update(PartnerSupplierAddressUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("供应商地址档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, PartnerSupplierAddressUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), PartnerSupplierAddressEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(PartnerSupplierAddressEntity.class).eq(PartnerSupplierAddressEntity::getId, old.getId());
        var patch = new PartnerSupplierAddressEntity();
        update.set(!Objects.equals(old.getSupplierId(), row.getSupplierId()), PartnerSupplierAddressEntity::getSupplierId, row.getSupplierId());
        update.set(!Objects.equals(old.getName(), row.getName()), PartnerSupplierAddressEntity::getName, row.getName());
        update.set(!Objects.equals(old.getLinkAddress(), row.getLinkAddress()), PartnerSupplierAddressEntity::getLinkAddress, row.getLinkAddress());
        update.set(!Objects.equals(old.getLinkName(), row.getLinkName()), PartnerSupplierAddressEntity::getLinkName, row.getLinkName());
        update.set(!Objects.equals(old.getLinkTel(), row.getLinkTel()), PartnerSupplierAddressEntity::getLinkTel, row.getLinkTel());
        update.set(!Objects.equals(old.getEmail(), row.getEmail()), PartnerSupplierAddressEntity::getEmail, row.getEmail());
        update.set(!Objects.equals(old.getFaxNumber(), row.getFaxNumber()), PartnerSupplierAddressEntity::getFaxNumber, row.getFaxNumber());
        update.set(!Objects.equals(old.getOtherAddress(), row.getOtherAddress()), PartnerSupplierAddressEntity::getOtherAddress, row.getOtherAddress());
        update.set(!Objects.equals(old.getCountryId(), row.getCountryId()), PartnerSupplierAddressEntity::getCountryId, row.getCountryId());
        update.set(!Objects.equals(old.getPlaceOrigin(), row.getPlaceOrigin()), PartnerSupplierAddressEntity::getPlaceOrigin, row.getPlaceOrigin());
        update.set(!Objects.equals(old.getPurchasePeriod(), row.getPurchasePeriod()), PartnerSupplierAddressEntity::getPurchasePeriod, row.getPurchasePeriod());
        update.set(!Objects.equals(old.getDeliveryType(), row.getDeliveryType()), PartnerSupplierAddressEntity::getDeliveryType, row.getDeliveryType());
        update.set(!Objects.equals(old.getPayType(), row.getPayType()), PartnerSupplierAddressEntity::getPayType, row.getPayType());
        update.set(!Objects.equals(old.getInvoiceType(), row.getInvoiceType()), PartnerSupplierAddressEntity::getInvoiceType, row.getInvoiceType());
        update.set(!Objects.equals(old.getTaxRate(), row.getTaxRate()), PartnerSupplierAddressEntity::getTaxRate, row.getTaxRate());
        update.set(!Objects.equals(old.getCurrencyId(), row.getCurrencyId()), PartnerSupplierAddressEntity::getCurrencyId, row.getCurrencyId());
        update.set(!Objects.equals(old.getExchangeRate(), row.getExchangeRate()), PartnerSupplierAddressEntity::getExchangeRate, row.getExchangeRate());
        update.set(!Objects.equals(old.getStandardMoney(), row.getStandardMoney()), PartnerSupplierAddressEntity::getStandardMoney, row.getStandardMoney());
        update.set(!Objects.equals(old.getPayee(), row.getPayee()), PartnerSupplierAddressEntity::getPayee, row.getPayee());
        update.set(!Objects.equals(old.getBankName(), row.getBankName()), PartnerSupplierAddressEntity::getBankName, row.getBankName());
        update.set(!Objects.equals(old.getBankAccount(), row.getBankAccount()), PartnerSupplierAddressEntity::getBankAccount, row.getBankAccount());
        update.set(!Objects.equals(old.getBankAccountTwo(), row.getBankAccountTwo()), PartnerSupplierAddressEntity::getBankAccountTwo, row.getBankAccountTwo());
        update.set(!Objects.equals(old.getAlipayAccount(), row.getAlipayAccount()), PartnerSupplierAddressEntity::getAlipayAccount, row.getAlipayAccount());
        update.set(!Objects.equals(old.getCreditCode(), row.getCreditCode()), PartnerSupplierAddressEntity::getCreditCode, row.getCreditCode());
        update.set(!Objects.equals(old.getEnterpriseTaxNumber(), row.getEnterpriseTaxNumber()), PartnerSupplierAddressEntity::getEnterpriseTaxNumber, row.getEnterpriseTaxNumber());
        update.set(!Objects.equals(old.getVoucherSubjectId(), row.getVoucherSubjectId()), PartnerSupplierAddressEntity::getVoucherSubjectId, row.getVoucherSubjectId());
        update.set(!Objects.equals(old.getVoucherSubjectName(), row.getVoucherSubjectName()), PartnerSupplierAddressEntity::getVoucherSubjectName, row.getVoucherSubjectName());
        update.set(!Objects.equals(old.getCovenantId(), row.getCovenantId()), PartnerSupplierAddressEntity::getCovenantId, row.getCovenantId());
        update.set(!Objects.equals(old.getCovenantName(), row.getCovenantName()), PartnerSupplierAddressEntity::getCovenantName, row.getCovenantName());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), PartnerSupplierAddressEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("partnerSupplierAddress", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停供应商地址档案")
    public void updateStatus(PartnerSupplierAddressUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("供应商地址档案 - 启停, id: {}", input.getId());
        fields.requireEdit("partnerSupplierAddress", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new PartnerSupplierAddressEntity(), Wrappers.lambdaUpdate(PartnerSupplierAddressEntity.class).eq(PartnerSupplierAddressEntity::getId, row.getId())
                .eq(PartnerSupplierAddressEntity::getDisabledFlag, row.getDisabledFlag()).set(PartnerSupplierAddressEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定供应商地址记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除供应商地址档案")
    public void delete(PartnerSupplierAddressUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("供应商地址档案 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据引用，不能删除");
        persist(row, new PartnerSupplierAddressEntity(), Wrappers.lambdaUpdate(PartnerSupplierAddressEntity.class).eq(PartnerSupplierAddressEntity::getId, row.getId())
                .set(PartnerSupplierAddressEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(PartnerSupplierAddressEntity current, PartnerSupplierAddressEntity patch, LambdaUpdateWrapper<PartnerSupplierAddressEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "地址已存在", current.getId());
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
        log.error("供应商地址档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 未改动的历史关联原样保留。新选择以及主动清空均须有来源权限。 */
    private void validate(PartnerSupplierAddressEntity row, PartnerSupplierAddressEntity old) {
        // 仅新选、替换或清除时复核来源。无变动的停用关联仍允许维护其他字段。
        if (!Objects.equals(row.getVoucherSubjectId(), old == null ? null : old.getVoucherSubjectId())) {
            supply.verify(SupplyKind.Subject, row.getVoucherSubjectId());
        }
        if (row.getVoucherSubjectId() != null) row.setVoucherSubjectName(null);
        requireSupplier();
        if (old == null || !Objects.equals(old.getSupplierId(), row.getSupplierId())) {
            archives.referenceMaterialSupplier(row.getSupplierId());
        }
        if (!Objects.equals(row.getExchangeRate(), old == null ? null : old.getExchangeRate())) {
            check(rateAccess(), "需要币种查询及编码、名称和汇率查看权");
        }
        if (!Objects.equals(row.getCovenantId(), old == null ? null : old.getCovenantId())) {
            if (!covenantAccess()) throw failure(UserErrorCode.NO_PERMISSION, "需要合同条款查询、名称及类型查看权", null);
            if (row.getCovenantId() != null) {
                check(covenants.lambdaQuery().eq(BasicCovenantEntity::getId, row.getCovenantId())
                        .eq(BasicCovenantEntity::getDisabledFlag, false).last("FOR SHARE").one() != null,
                        "合同条款已停用或移除，请重新选择");
            }
        }
        if (row.getCovenantId() != null) row.setCovenantName(null);
        if (!Objects.equals(row.getCurrencyId(), old == null ? null : old.getCurrencyId())) {
            currencies.verifyReference(row.getCurrencyId());
        }
        if (!Objects.equals(row.getCountryId(), old == null ? null : old.getCountryId())) {
            check(countryAccess(), "需要国家地区查询和名称查看权");
            if (row.getCountryId() != null) check(countries.lambdaQuery().eq(BasicCountryEntity::getId, row.getCountryId())
                    .ne(BasicCountryEntity::getId, 1L).last("FOR SHARE").one() != null, "国家地区不可用");
        }
    }

    private boolean allowed(String permission) {
        var user = RequestUtil.getUserPermission();
        return user != null && user.getPermissionList() != null && user.getPermissionList().contains(permission);
    }

    /** 供应商当前按身份全公司共享；历史地址允许查看停用供应商，不能新挂靠。 */
    private void requireSupplier() {
        if (!archives.canReference(PartnerArchiveEnum.SUPPLIER) || !fields.canView("partnerSupplierAddress", "supplierId")) {
            throw failure(UserErrorCode.NO_PERMISSION, "需要供应商查询、名称及地址归属查看权", null);
        }
    }

    private List<SelectOptionVO> suppliers(boolean active, Set<Long> ids) {
        requireSupplier();
        if (active && ids == null) return baseMapper.addressSuppliers(fields.canView("partnerSupplier", "code"));
        return baseMapper.suppliers(fields.canView("partnerSupplier", "code"), active, ids);
    }

    private void checkOwner(Long id) {
        if (suppliers(false, Set.of(id)).isEmpty()) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "供应商不存在或不可访问", null);
        }
    }

    public List<SelectOptionVO> supplierOptions() {
        return suppliers(true, null);
    }

    private boolean rateAccess() {
        return allowed("basic:currency:query") && fields.canView("basicCurrency", "code")
                && fields.canView("basicCurrency", "name") && fields.canView("basicCurrency", "exchangeRate");
    }

    /** 来源查询权和组成标签的两项字段缺一不可。 */
    private boolean covenantAccess() {
        return allowed("basic:covenant:query") && fields.canView("basicCovenant", "name")
                && fields.canView("basicCovenant", "covenantType");
    }

    private boolean countryAccess() {
        return allowed("basic:country:query") && fields.canView("basicCountry", "name");
    }

    private com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PartnerSupplierAddressEntity> scope(PartnerSupplierAddressQueryDTO query) {
        var wrapper = pageFields.restrict(query.toWrapper(supply.readable(SupplyKind.Subject), covenantAccess()), "partnerSupplierAddress", query.getExtensionFilter());
        if (!rateAccess() && ((query.getHeaderFilters() != null && query.getHeaderFilters().stream()
                .anyMatch(f -> "exchangeRate".equals(f.getField()))) || (query.getHeaderSort() != null
                && "exchangeRate".equals(query.getHeaderSort().getField())))) {
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用汇率筛选或排序", null);
        }
        requireSupplier();
        wrapper.inSql(PartnerSupplierAddressEntity::getSupplierId,
                "SELECT a.id FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0 "
                + "WHERE a.deleted=0 AND a.archive_type=1 AND NOT EXISTS "
                + "(SELECT 1 FROM partner_factory f WHERE f.id=a.id AND f.deleted=0)");
        if (query.getCountryId() != null && !(fields.canView("partnerSupplierAddress", "countryId") && countryAccess()))
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件", null);
        if (query.getCurrencyId() != null && !(fields.canView("partnerSupplierAddress", "currencyId") && allowed("basic:currency:query") && fields.canView("basicCurrency", "code") && fields.canView("basicCurrency", "name")))
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件", null);
        return wrapper;
    }

    private void fillReferences(List<PartnerSupplierAddressVO> result, boolean detail) {
        if (result.isEmpty()) return;
        // 批量查当前标签，停用可回显，不得将来源 ID 作为无权时的替代文字。
        var subjectIds = result.stream().map(PartnerSupplierAddressVO::getVoucherSubjectId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> subjects = !subjectIds.isEmpty() && fields.canView("partnerSupplierAddress", "voucherSubjectName")
                ? supply.labels(SupplyKind.Subject, subjectIds) : Map.of();
        for (var item : result) {
            if (item.getVoucherSubjectId() == null) continue;
            item.setVoucherSubjectName(subjects.get(item.getVoucherSubjectId()));
            if (item.getVoucherSubjectName() == null) item.setVoucherSubjectId(null);
        }
        var owners = suppliers(false, result.stream().map(PartnerSupplierAddressVO::getSupplierId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(SelectOptionVO::getValue, SelectOptionVO::getLabel));
        var contractIds = result.stream().map(PartnerSupplierAddressVO::getCovenantId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> contracts = !contractIds.isEmpty() && fields.canView("partnerSupplierAddress", "covenantName")
                && covenantAccess() ? covenants.listByIds(contractIds).stream()
                .collect(Collectors.toMap(BasicCovenantEntity::getId, c -> c.getCovenantType() + " · " + c.getName())) : Map.of();
        Set<Long> regions = new HashSet<>(), money = new HashSet<>();
        for (var row : result) {
            if (row.getCovenantId() != null) {
                row.setCovenantName(contracts.get(row.getCovenantId()));
                if (row.getCovenantName() == null) row.setCovenantId(null);
            }
            if (!rateAccess()) row.setExchangeRate(null);
            row.setSupplierName(owners.get(row.getSupplierId()));
            check(row.getSupplierName() != null, "供应商不可访问");
            if (row.getCurrencyId() != null && fields.canView("partnerSupplierAddress", "currencyId")) money.add(row.getCurrencyId());
            if (row.getCountryId() != null && countryAccess() && fields.canView("partnerSupplierAddress", "countryId")) regions.add(row.getCountryId());
        }
        var labels = currencies.referenceLabels(money);
        Map<Long, String> places = regions.isEmpty() ? Map.of() : countries.listByIds(regions).stream()
                .collect(Collectors.toMap(BasicCountryEntity::getId, BasicCountryEntity::getName));
        for (var row : result) {
            if (row.getCountryId() != null) {
                row.setCountryName(places.get(row.getCountryId()));
                if (row.getCountryName() == null) row.setCountryId(null);
            }
            if (row.getCurrencyId() != null) {
                row.setCurrencyName(labels.get(row.getCurrencyId()));
                if (row.getCurrencyName() == null) row.setCurrencyId(null);
            }
        }
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("partnerSupplierAddress", "linkAddress")) return List.of();
        return views(super.list(scope(new PartnerSupplierAddressQueryDTO()).eq(PartnerSupplierAddressEntity::getDisabledFlag, false)), false)
                .stream().map(row -> new SelectOptionVO(row.getId(), row.getSupplierName() + " · " + StringUtils.defaultIfBlank(row.getLinkAddress(), "未填写地址"))).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    public List<PartnerSupplierAddressExcelVO> exportRows(PartnerSupplierAddressQueryDTO query) {
        var rows = views(super.list(scope(query)), false);
        return rows.stream().map(v -> {
            var row = new PartnerSupplierAddressExcelVO();
            row.setSupplierName(v.getSupplierName());
            row.setName(v.getName());
            row.setLinkAddress(v.getLinkAddress());
            row.setLinkName(v.getLinkName());
            row.setLinkTel(v.getLinkTel());
            row.setEmail(v.getEmail());
            row.setFaxNumber(v.getFaxNumber());
            row.setOtherAddress(v.getOtherAddress());
            row.setCountryName(v.getCountryName());
            row.setPlaceOrigin(v.getPlaceOrigin());
            row.setPurchasePeriod(v.getPurchasePeriod() == null ? null : v.getPurchasePeriod().toString());
            row.setDeliveryType(v.getDeliveryType());
            row.setPayType(v.getPayType());
            row.setInvoiceType(v.getInvoiceType());
            row.setTaxRate(v.getTaxRate() == null ? null : v.getTaxRate().stripTrailingZeros().toPlainString());
            row.setCurrencyName(v.getCurrencyName());
            row.setExchangeRate(v.getExchangeRate() == null ? null : v.getExchangeRate().stripTrailingZeros().toPlainString());
            row.setStandardMoney(v.getStandardMoney());
            row.setPayee(v.getPayee());
            row.setBankName(v.getBankName());
            row.setBankAccount(v.getBankAccount());
            row.setBankAccountTwo(v.getBankAccountTwo());
            row.setAlipayAccount(v.getAlipayAccount());
            row.setCreditCode(v.getCreditCode());
            row.setEnterpriseTaxNumber(v.getEnterpriseTaxNumber());
            row.setVoucherSubjectName(SupplyReferences.exportCell(v.getVoucherSubjectId(), v.getVoucherSubjectName()));
            row.setCovenantName(SupplyReferences.exportCell(v.getCovenantId(), v.getCovenantName()));
            row.setRemark(v.getRemark());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
    }

    @Resource
    private org.springframework.beans.factory.ObjectProvider<PartnerSupplierAddressService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<PartnerSupplierAddressAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}
