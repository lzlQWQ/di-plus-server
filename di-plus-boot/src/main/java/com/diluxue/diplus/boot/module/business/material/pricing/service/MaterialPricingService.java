package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingExcelVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 共享规则先限定来源再分页。草稿可以修改，审核后保留价格和条件，修订通过新生效日期完成。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialPricingService {
    /** 页面设计和字段目录使用同一编码。 */
    static final String RESOURCE = "materialPricing";
    /** 独立操作权限前缀。 */
    static final String PREFIX = "material:pricing:";
    /** 变更记录复用系统日志类型。 */
    private static final int TYPE = DataChangeLogBusinessTypeEnum.MATERIAL_PRICING_VALUE;
    /** 状态导出说明。 */
    private static final Map<String, String> LABELS = Map.of("DRAFT", "草稿", "APPROVED", "已审", "DISABLED", "已停用");
    private final MaterialPricingDao rules;
    private final MaterialItemDao materials;
    private final BasicCurrencyDao currencies;
    private final PartnerSupplierAddressDao suppliers;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final AuditEventPublisher publisher;

    /** 同时检查实际请求主体和开放平台授权交集。 */
    static boolean allowed(String operation) {
        var user = RequestUtil.getRequestUser();
        var permission = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permission != null && permission.getPermissionList() != null
                && permission.getPermissionList().contains(operation);
    }

    /** 返回通用提示，禁止在拒绝路径输出价格或关联单号。 */
    static void require(boolean valid) {
        if (!valid) {
            log.error("阶梯规则 - 来源、字段或操作权限不足，用户 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对阶梯规则、调价权限及关联档案和字段权限");
        }
    }

    /** 用户输入或并发冲突使用业务提示。 */
    static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("阶梯规则 - 校验未通过，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 规则共享，但无物料档案授权不能查看对应行。 */
    boolean readable(MaterialArchive source) {
        return allowed(source.permission + "query") && fields.canView(source.resource, "code")
                && fields.canView(source.resource, "name");
    }

    /** 查看供应商关联必须同时满足两侧字段权限。 */
    private boolean supplierAccess() {
        return fields.canView(RESOURCE, "supplierId") && allowed("partner:supplier:query")
                && fields.canView("partnerSupplier", "name");
    }

    /** 只使用授权的币种名称。 */
    private boolean currencyAccess() {
        return fields.canView(RESOURCE, "currencyId") && allowed("basic:currency:query")
                && fields.canView("basicCurrency", "name");
    }

    /** 业务参数共享，分页计数前剔除已删除、身份冲突和不可见的来源行。 */
    private LambdaQueryWrapper<MaterialPricingEntity> visible(Boolean accessory) {
        require(allowed(PREFIX + "query") && fields.canView(RESOURCE, "materialId"));
        var wrapper = Wrappers.lambdaQuery(MaterialPricingEntity.class);
        wrapper.and(group -> {
            // 先以空集起步，没有任何授权类型时不得退化为全表查询。
            group.isNull(MaterialPricingEntity::getId);
            for (var source : MaterialArchive.values()) {
                if ((accessory == null || accessory == source.accessory()) && readable(source)) {
                    materialScope(group, source);
                }
            }
        });
        if (!supplierAccess()) wrapper.isNull(MaterialPricingEntity::getSupplierId);
        else wrapper.and(q -> q.isNull(MaterialPricingEntity::getSupplierId).or().inSql(MaterialPricingEntity::getSupplierId,
                "SELECT a.id FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0 "
                + "WHERE a.deleted=0 AND a.archive_type=1 AND NOT EXISTS "
                + "(SELECT 1 FROM partner_factory f WHERE f.id=a.id AND f.deleted=0)"));
        if (!currencyAccess()) wrapper.isNull(MaterialPricingEntity::getCurrencyId);
        else wrapper.and(q -> q.isNull(MaterialPricingEntity::getCurrencyId).or()
                .inSql(MaterialPricingEntity::getCurrencyId, "SELECT id FROM basic_currency WHERE deleted=0"));
        return wrapper;
    }

    /** 仅使用本人和部门授权，不允许通过关联只读记录反查价格。参数由包装器绑定。 */
    private void materialScope(LambdaQueryWrapper<MaterialPricingEntity> group, MaterialArchive source) {
        var scope = resolver.resolve(source.scope);
        var args = new ArrayList<Object>();
        args.add(source.accessory());
        String sql = "EXISTS(SELECT 1 FROM material_item m WHERE m.id=material_pricing.material_id "
                + "AND m.deleted=0 AND m.accessory_flag={0}";
        switch (scope.kind()) {
            case ALL -> { }
            case SELF -> {
                args.add(scope.userId());
                sql += " AND m.create_by={1}";
            }
            case DEPARTMENTS, SELF_OR_DEPARTMENTS -> {
                var ids = new StringJoiner(",");
                for (var department : scope.departmentIds()) {
                    ids.add("{" + args.size() + "}");
                    args.add(department);
                }
                sql += " AND (m.department_id IN (" + ids + ")";
                if (scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                    sql += " OR m.create_by={" + args.size() + "}";
                    args.add(scope.userId());
                }
                sql += ")";
            }
            default -> { return; }
        }
        group.or().apply(sql + ")", args.toArray());
    }

    /** 固定筛选、表头和动态筛选取交集，先查权限再使用参数。 */
    private LambdaQueryWrapper<MaterialPricingEntity> filter(MaterialPricingQueryDTO query) {
        var wrapper = visible(query.getAccessoryFlag());
        if (query.getMaterialId() != null) wrapper.eq(MaterialPricingEntity::getMaterialId, query.getMaterialId());
        if (query.getSupplierId() != null) {
            require(supplierAccess());
            wrapper.eq(MaterialPricingEntity::getSupplierId, query.getSupplierId());
        }
        if (StringUtils.isNotBlank(query.getStatus())) {
            require(fields.canView(RESOURCE, "status"));
            wrapper.eq(MaterialPricingEntity::getStatus, query.getStatus());
        }
        Map<String, SFunction<MaterialPricingEntity, ?>> columns = Map.ofEntries(
                Map.entry("unitName", MaterialPricingEntity::getUnitName),
                Map.entry("spec", MaterialPricingEntity::getSpec),
                Map.entry("colorCode", MaterialPricingEntity::getColorCode),
                Map.entry("minQty", MaterialPricingEntity::getMinQty),
                Map.entry("lossRate", MaterialPricingEntity::getLossRate),
                Map.entry("price", MaterialPricingEntity::getPrice),
                Map.entry("validFrom", MaterialPricingEntity::getValidFrom),
                Map.entry("validTo", MaterialPricingEntity::getValidTo),
                Map.entry("remark", MaterialPricingEntity::getRemark),
                Map.entry("status", MaterialPricingEntity::getStatus),
                Map.entry("createTime", MaterialPricingEntity::getCreateTime),
                Map.entry("updateTime", MaterialPricingEntity::getUpdateTime));
        PageUtil.applyHeaders(query, wrapper, columns);
        return design.restrict(wrapper, RESOURCE, query.getExtensionFilter()).orderByDesc(MaterialPricingEntity::getId);
    }

    /** 按授权后的筛选分页。 */
    @Transactional(readOnly = true)
    public PageResult<MaterialPricingVO> queryPage(MaterialPricingQueryDTO input) {
        Page<MaterialPricingEntity> page = rules.selectPage(PageUtil.convert2PageQuery(input), filter(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按授权条件回查一条记录，适用于详情与外发。 */
    @Transactional(readOnly = true)
    public MaterialPricingVO queryDetail(Long id) {
        var row = rules.selectOne(visible(null).eq(MaterialPricingEntity::getId, id));
        check(row != null, "规则不存在或无权访问");
        return views(List.of(row), true).getFirst();
    }

    /** 批量装配真实来源名称和已授权扩展字段，不回显失效主键。 */
    private List<MaterialPricingVO> views(List<MaterialPricingEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var result = BeanUtil.copyList(rows, MaterialPricingVO.class);
        var items = new HashMap<Long, MaterialItemEntity>();
        var partners = new HashMap<Long, String>();
        var money = new HashMap<Long, String>();
        for (int i = 0; i < result.size(); i += 500) {
            var part = result.subList(i, Math.min(i + 500, result.size()));
            var ids = part.stream().map(MaterialPricingVO::getMaterialId).collect(Collectors.toSet());
            materials.selectList(Wrappers.lambdaQuery(MaterialItemEntity.class).in(MaterialItemEntity::getId, ids)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getName, MaterialItemEntity::getCode,
                            MaterialItemEntity::getAccessoryFlag)).forEach(row -> items.put(row.getId(), row));
            var party = part.stream().map(MaterialPricingVO::getSupplierId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!party.isEmpty()) suppliers.suppliers(false, false, party).forEach(v -> partners.put(v.getValue(), v.getLabel()));
            var currency = part.stream().map(MaterialPricingVO::getCurrencyId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!currency.isEmpty()) currencies.selectList(Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                    .in(BasicCurrencyEntity::getId, currency).select(BasicCurrencyEntity::getId, BasicCurrencyEntity::getName))
                    .forEach(v -> money.put(v.getId(), v.getName()));
        }
        for (var value : result) {
            var material = items.get(value.getMaterialId());
            require(material != null && (value.getSupplierId() == null || partners.containsKey(value.getSupplierId()))
                    && (value.getCurrencyId() == null || money.containsKey(value.getCurrencyId())));
            value.setMaterialName(material.getName());
            value.setMaterialCode(material.getCode());
            value.setAccessoryFlag(material.getAccessoryFlag());
            value.setSupplierName(partners.get(value.getSupplierId()));
            value.setCurrencyName(money.get(value.getCurrencyId()));
        }
        design.fill(RESOURCE, result);
        users.fillAuditNames(result, RESOURCE, detail);
        return result;
    }

    /** 导出文件由控制器写入响应。 */
    public record ExportData(List<MaterialPricingExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 复用列表过滤，固定列受 ExcelUtil 字段权限二次控制。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(MaterialPricingQueryDTO query) {
        require(allowed(PREFIX + "export"));
        var rows = views(rules.selectList(filter(query)), false);
        check(!rows.isEmpty(), "没有符合条件的规则");
        var fixed = rows.stream().map(row -> {
            var value = BeanUtil.copy(row, MaterialPricingExcelVO.class);
            value.setStatus(LABELS.get(row.getStatus()));
            return value;
        }).toList();
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.display(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 不依赖页面的业务不变量。门槛可为零，截止日包含当日。 */
    static void normalize(MaterialPricingEntity row) {
        row.setSpec(StringUtils.stripToEmpty(row.getSpec()));
        row.setColorCode(StringUtils.stripToEmpty(row.getColorCode()));
        row.setUnitName(StringUtils.stripToEmpty(row.getUnitName()));
        row.setRemark(StringUtils.stripToEmpty(row.getRemark()));
        check(row.getMaterialId() != null && !row.getUnitName().isEmpty(), "请选择物料并填写计量单位");
        check(row.getMinQty() != null && row.getMinQty().signum() >= 0, "最小适用量不能空或小于零");
        check(row.getValidFrom() != null && row.getValidFrom().getYear() >= 1000 && row.getValidFrom().getYear() <= 9999
                && (row.getValidTo() == null || !row.getValidTo().isBefore(row.getValidFrom())
                && row.getValidTo().getYear() <= 9999), "请核对生效日期和截止日期");
        check((row.getPrice() == null) != (row.getLossRate() == null), "采购单价和损耗率必须且只能填写一项");
        if (row.getPrice() != null) {
            check(row.getSupplierId() != null && row.getPrice().signum() >= 0, "请指定供应商并填写非负单价");
        } else {
            check(row.getSupplierId() == null && row.getCurrencyId() == null && row.getLossRate().signum() >= 0,
                    "损耗规则不指定供应商和币种，损耗率须非负");
        }
    }

    /** 先检查目标字段，再按物料类型锁定可用来源。 */
    private void validateSources(MaterialPricingEntity row) {
        require(fields.canView(RESOURCE, "materialId") && (row.getSupplierId() == null || supplierAccess())
                && (row.getCurrencyId() == null || currencyAccess()));
        var source = MaterialArchive.of(materials.accessory(row.getMaterialId()));
        require(readable(source) && rules.lockSources(row, resolver.resolve(source.scope), source.accessory()) != null);
    }

    /** 请求权限、前置状态和版本都应在落库前成立。 */
    private MaterialPricingEntity lock(Long id, Integer version, String action) {
        require(allowed(PREFIX + "query") && allowed(PREFIX + action) && fields.canView(RESOURCE, "status"));
        var row = rules.lock(id);
        check(row != null && (version == null || version.equals(row.getVersion())), "规则已变化，请刷新");
        require(rules.exists(visible(null).eq(MaterialPricingEntity::getId, id)));
        check(("disable".equals(action) ? "APPROVED" : "DRAFT").equals(row.getStatus()), "当前规则状态不允许此操作");
        return row;
    }

    /** 生成草稿，校验页面设计必填和新建权限并在同一事务写入扩展值。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "新增阶梯规则")
    public Long create(MaterialPricingAddDTO input) {
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add"));
        // 新增字段授权与档案查看权独立，禁止从仅可新建的列反推受限价格。
        var values = new org.springframework.beans.BeanWrapperImpl(input);
        for (String key : List.of("materialId", "supplierId", "currencyId", "unitName", "spec", "colorCode",
                "minQty", "lossRate", "price", "validFrom", "validTo", "remark")) {
            if (values.getPropertyValue(key) != null) {
                require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
            }
        }
        var row = BeanUtil.copy(input, MaterialPricingEntity.class);
        row.setStatus("DRAFT");
        row.setVersion(0);
        normalize(row);
        validateSources(row);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        check(rules.insert(row) == 1, "规则新增失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId();
    }

    /** 更新只接受显式提交的获准字段。已存在的价格变动额外检查调价权限。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "编辑阶梯规则")
    public Long update(MaterialPricingUpdateDTO input) {
        var old = lock(input.getId(), input.getVersion(), "update");
        var patch = fields.merge(BeanUtil.copy(old, MaterialPricingUpdateDTO.class), input);
        var row = BeanUtil.copy(old, MaterialPricingEntity.class);
        BeanUtil.copyProperties(patch, row);
        if (!samePrice(row.getPrice(), old.getPrice())) require(allowed(PREFIX + "adjust"));
        normalize(row);
        validateSources(row);
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean dynamic = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        // 网页会去除十进制尾零。相同值不应产生新版本或假调价记录。
        if (samePrice(old.getPrice(), row.getPrice())) row.setPrice(old.getPrice());
        if (samePrice(old.getMinQty(), row.getMinQty())) row.setMinQty(old.getMinQty());
        if (samePrice(old.getLossRate(), row.getLossRate())) row.setLossRate(old.getLossRate());
        if (!dynamic && row.equals(old)) return null;
        persist(row);
        return row.getId();
    }

    /** 写入前再次校验当前会话，更新人与更新时间由填充器生成。 */
    private void persist(MaterialPricingEntity row) {
        RequestUtil.verifyCurrentSession();
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(rules.updateById(row) == 1, "规则已变化，请刷新");
    }

    /** 金额比较忽略网页去尾零，不将清空和零价混同。 */
    static boolean samePrice(BigDecimal first, BigDecimal second) {
        return first == null ? second == null : second != null && first.compareTo(second) == 0;
    }

    /** 审核前再次核验关联档案和参数，唯一索引处理同一时刻两人审核冲突。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "审核阶梯规则")
    public void approve(MaterialPricingActionDTO input) {
        var row = lock(input.getId(), input.getVersion(), "approve");
        requireMatchFields(row.getPrice() != null);
        normalize(row);
        validateSources(row);
        design.validateRequired(RESOURCE, row, null);
        row.setStatus("APPROVED");
        try {
            persist(row);
        } catch (DuplicateKeyException duplicate) {
            log.error("阶梯规则 - 相同适用条件审核冲突，用户 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "相同条件、最小适用量和生效日期已有已审规则");
        }
    }

    /** 仅停止未来匹配，不写入受影响的单据或物料基础价。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "停用阶梯规则")
    public void disable(MaterialPricingActionDTO input) {
        var row = lock(input.getId(), input.getVersion(), "disable");
        requireMatchFields(row.getPrice() != null);
        row.setStatus("DISABLED");
        persist(row);
    }

    /** 工作簿只读原始授权记录，不能因为扩展查询而新增来源授权。 */
    @Transactional(readOnly = true)
    public List<Long> extensionIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        return rules.selectList(visible(null).select(MaterialPricingEntity::getId)
                .in(subset != null, MaterialPricingEntity::getId, subset)).stream().map(MaterialPricingEntity::getId).toList();
    }

    /** 工作簿外层事务已开启，复核草稿并锁定关联档案。 */
    public void verifyExtensionUpdate(Long id) {
        validateSources(lock(id, null, "update"));
        RequestUtil.verifyCurrentSession();
    }

    /** 通用工作簿已递增版本，提交后仅记录版本差异，避免额外改写或泄露扩展值。 */
    public void recordExtensionChange(Long id, int version) {
        lock(id, version, "update");
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("version").label("版本")
                .before(Integer.toString(version - 1)).after(Integer.toString(version)).build());
        String operation = "修改阶梯规则动态字段";
        publish(id, TYPE, operation, source, changes);
    }

    /** 调价独立授权并单独留痕。业务日志只记录行数，金额留在原采购单上。 */
    void recordAdjusted(Long id, int count) {
        require(allowed(PREFIX + "adjust") && count > 0);
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("adjustedRows").label("调价行数")
                .after(Integer.toString(count)).build());
        publish(id, DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE, "手工调整采购单价", source, changes);
    }

    /** 统一使用业务提交后的审计通道。 */
    private void publish(Long id, int type, String operation, AuditChangeSourceTypeEnum source, List<AuditFieldChange> changes) {
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), id, type,
                DataChangeLogActionEnum.UPDATE.getValue(), source.getValue(), null, operation,
                null, null, null, null, operation, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 只登记成功事务。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /** 匹配条件与结果都需可见，禁止通过试算结果猜测隐藏字段。 */
    void requireMatchFields(boolean price) {
        require(allowed(PREFIX + "query") && Stream.of("materialId", "unitName", "spec", "colorCode",
                "minQty", "validFrom", "validTo", "status", price ? "price" : "lossRate")
                .allMatch(key -> fields.canView(RESOURCE, key)));
        if (price) require(supplierAccess() && currencyAccess());
    }

    /** 即便没有适用规则，历史价也必须校验当前主体有权选择的来源。 */
    private OrderKind matchSources(MaterialPricingMatchDTO input) {
        require(allowed(PREFIX + "query") && fields.canView(RESOURCE, "materialId"));
        var source = MaterialArchive.of(materials.accessory(input.getMaterialId()));
        require(readable(source));
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getId, input.getMaterialId())
                .eq(MaterialItemEntity::getAccessoryFlag, source.accessory());
        require(materials.exists(scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId)));
        if (input.getSupplierId() != null) {
            require(supplierAccess() && !suppliers.suppliers(false, false, Set.of(input.getSupplierId())).isEmpty());
        }
        if (input.getCurrencyId() != null) {
            require(currencyAccess() && currencies.selectById(input.getCurrencyId()) != null);
        }
        return source.accessory() ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
    }

    /** 试算和保存复用匹配算法。未命中时返回空结果。 */
    @Transactional(readOnly = true)
    public MaterialPricingVO queryMatches(MaterialPricingMatchDTO input) {
        check(input.getQuantity() != null && input.getDate() != null, "试算需要日期和适用数量");
        check(input.getSupplierId() != null || input.getCurrencyId() == null, "损耗试算不指定币种");
        requireMatchFields(input.getSupplierId() != null);
        matchSources(input);
        var candidates = rules.selectList(visible(null).eq(MaterialPricingEntity::getMaterialId, input.getMaterialId())
                .eq(MaterialPricingEntity::getStatus, "APPROVED"));
        var selected = PricingMatch.choose(candidates, input);
        return selected == null ? null : views(List.of(selected), false).getFirst();
    }

    /** 采购单及规则字段双重复核，历史取同供应商、同物料、同币种、同规格、同单位的实际单价。 */
    @Transactional(readOnly = true)
    public List<MaterialPricingVO> queryHistory(MaterialPricingMatchDTO input) {
        check(input.getSupplierId() != null, "查询采购历史价必须选择供应商");
        var kind = matchSources(input);
        require(allowed(PREFIX + "history") && currencyAccess() && SupplyService.canReadPurchase(kind, fields)
                && Stream.of("orderDate", "partyId", "currencyId").allMatch(key -> fields.canView(kind.resource, key))
                && Stream.of("price", "spec", "colorCode", "unitName").allMatch(key -> fields.canView(kind.resource + "Line", key))
                && Stream.of("price", "spec", "colorCode", "unitName", "currencyId", "orderDate", "orderNo", "quantity")
                        .allMatch(key -> fields.canView(RESOURCE, key)));
        return rules.history(input, kind.name(), resolver.resolve(kind.scope));
    }
}
