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
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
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
    /** 停用走独立入口，不作为询报价审核动作提交。 */
    private static final String DISABLE = "disable";
    /** 变更记录复用系统日志类型。 */
    private static final int TYPE = DataChangeLogBusinessTypeEnum.MATERIAL_PRICING_VALUE;
    /** 状态导出说明。 */
    private static final Map<String, String> LABELS = Map.of("DRAFT", "草稿", "APPROVED", "已审生效", "DISABLED", "已停用",
            "SUBMITTED", "已提交", "REVIEWED", "已审待财审", "WAIT_SYNC", "已审待同步",
            "FIN_WAIT", "已财审待同步", "FINANCED", "已财审生效");
    private final MaterialPricingDao rules;
    private final PricingPartService parts;
    private final MaterialItemDao materials;
    private final MaterialCategoryDao categories;
    private final AutomationService automation;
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

    /** 物料与分类共同可见才允许解析分类范围。 */
    private boolean categoryAccess(MaterialArchive source) {
        return fields.canView(RESOURCE, "categoryId") && fields.canView(source.resource, "categoryId")
                && allowed("material:category:query") && Stream.of("name", "parentId", "disabledFlag")
                .allMatch(key -> fields.canView("materialCategory", key));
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
        if (!categoryAccess(source)) sql += " AND material_pricing.category_id IS NULL";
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
                Map.entry("supplierColor", MaterialPricingEntity::getSupplierColor),
                Map.entry("supplierColorCode", MaterialPricingEntity::getSupplierColorCode),
                Map.entry("minQty", MaterialPricingEntity::getMinQty),
                Map.entry("maxQty", MaterialPricingEntity::getMaxQty),
                Map.entry("fixedLoss", MaterialPricingEntity::getFixedLoss),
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

    /** 仅在用户进入报价分项或对应工作簿时加载明细。 */
    @Transactional(readOnly = true)
    public MaterialPricingVO partDocument(Long id, String section, boolean editing) {
        require("parts".equals(section) && fields.canView(RESOURCE, "parts") && fields.canView(RESOURCE, "price")
                && fields.canView(RESOURCE, "status"));
        var document = queryDetail(id);
        check(document.getPrice() != null, "请选择供应商采购价");
        if (editing) require("DRAFT".equals(document.getStatus()) && fields.canEdit(RESOURCE, "parts")
                && allowed(PREFIX + "adjust") && allowed(PREFIX + "update"));
        document.setParts(parts.views(id));
        return document;
    }

    /** 只改分项时仍递增父行版本，拦截审核、导入和旧标签页覆盖。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "维护供应商报价分项")
    public void updateParts(MaterialPricingPartsDTO input) {
        require(allowed(PREFIX + "adjust") && fields.canView(RESOURCE, "price"));
        var row = lock(input.getId(), input.getVersion(), "update");
        check(row.getPrice() != null, "损耗规则不能维护报价分项");
        validateSources(row);
        RequestUtil.verifyCurrentSession();
        if (parts.save(input)) persist(row);
    }

    /**
     * 批量装配真实来源名称和已授权扩展字段，不回显失效主键。
     * 执行流程：空集直接返回，否则批量解析来源 -> 按报价或损耗预检通用权限 ->
     * 逐行复核附加条件，按独立操作权生成审核及停用提示 -> 装配名称及动态字段。
     * @param rows 已按记录范围和来源筛选的规则
     * @param detail 是否按详情权限填充审计信息
     * @return 与输入顺序一致的规则视图
     * @throws BusinessException 关联来源失效或已不可见时拒绝返回
     */
    private List<MaterialPricingVO> views(List<MaterialPricingEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var result = BeanUtil.copyList(rows, MaterialPricingVO.class);
        var items = new HashMap<Long, MaterialItemEntity>();
        var labels = new HashMap<Long, String>();
        var partners = new HashMap<Long, String>();
        var money = new HashMap<Long, String>();
        for (int i = 0; i < result.size(); i += 500) {
            var part = result.subList(i, Math.min(i + 500, result.size()));
            var categoryIds = part.stream().map(MaterialPricingVO::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!categoryIds.isEmpty()) categories.selectList(Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                    .in(MaterialCategoryEntity::getId, categoryIds).select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getName))
                    .forEach(v -> labels.put(v.getId(), v.getName()));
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
        // 无状态查看权时，不提示公司流程或采购来源。
        var policy = fields.canView(RESOURCE, "status") ? reviewPolicy() : null;
        // 同页可能混有损耗和报价。通用条件按类型各检查一次，避免逐行查询权限。
        boolean priceVisible = policy != null && canViewMatchFields(true);
        boolean lossVisible = policy != null && canViewMatchFields(false);
        // 停用与审核分别授权。当前请求的权限已包含账号与代办人的业务授权交集。
        boolean disableGranted = policy != null && allowed(PREFIX + DISABLE);
        // copyList 保持来源顺序。按原始值判断条件，隐藏字段不能因未输出而被当成未设置。
        var originals = rows.iterator();
        for (var value : result) {
            // 来源标记独立于审核权限，继续仅由状态字段控制。
            var original = originals.next();
            // 采购引价与损耗分别按当前行的真实条件判断，不从裁剪后的输出字段推测类别。
            boolean price = original.getPrice() != null;
            // 上限、固定损耗等附加字段只检查一次，审核与停用均复用此结果。
            boolean visible = (price ? priceVisible : lossVisible) && canViewLossFields(original);
            if (policy != null) {
                // 只返回来源标记及停用结果，不披露隐藏列、来源单号或受限字段名称。
                value.setPurchaseDraft(original.getPurchaseId() != null);
                value.setDisableAllowed(disableGranted && visible && disableEligible(original));
            }
            if (visible) {
                // 只有满足实办字段条件时，才从当前状态允许的动作中筛选已授权项。
                value.setReviewActions(policy.transitions(value.getStatus(), price)
                        .keySet().stream().filter(this::reviewAllowed).toList());
            }
            var material = items.get(value.getMaterialId());
            require(material != null && (value.getSupplierId() == null || partners.containsKey(value.getSupplierId()))
                    && (value.getCurrencyId() == null || money.containsKey(value.getCurrencyId())));
            if (value.getCategoryId() != null) {
                require(categoryAccess(MaterialArchive.of(material.getAccessoryFlag())));
                value.setCategoryName(labels.getOrDefault(value.getCategoryId(), "分类已失效"));
            }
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

    /**
     * 按采购价规则筛选 -> 固定列二次核权 -> 使用只读报表格式输出已授权的动态值。
     * @param query 规则与来源筛选条件
     * @return 已授权的价格固定列和动态列
     */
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
        // 物料报价分项沿用独立维护工作簿，此处只展示主单值。
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 不依赖页面的业务不变量。门槛可为零，截止日包含当日。 */
    static void normalize(MaterialPricingEntity row) {
        row.setSpec(StringUtils.stripToEmpty(row.getSpec()));
        row.setColorCode(StringUtils.stripToEmpty(row.getColorCode()));
        row.setUnitName(StringUtils.stripToEmpty(row.getUnitName()));
        row.setRemark(StringUtils.stripToEmpty(row.getRemark()));
        row.setSupplierColor(StringUtils.stripToNull(row.getSupplierColor()));
        row.setSupplierColorCode(StringUtils.stripToNull(row.getSupplierColorCode()));
        check(row.getPrice() != null || row.getSupplierColor() == null && row.getSupplierColorCode() == null,
                "损耗规则不填写供应商颜色和色号");
        check(row.getMaterialId() != null && !row.getUnitName().isEmpty(), "请选择物料并填写计量单位");
        check(row.getMinQty() != null && row.getMinQty().signum() >= 0, "最小适用量不能空或小于零");
        check(row.getValidFrom() != null && row.getValidFrom().getYear() >= 1000 && row.getValidFrom().getYear() <= 9999
                && (row.getValidTo() == null || !row.getValidTo().isBefore(row.getValidFrom())
                && row.getValidTo().getYear() <= 9999), "请核对生效日期和截止日期");
        check(row.getMaxQty() == null || row.getMaxQty().compareTo(row.getMinQty()) > 0, "最大适用量须大于最小适用量");
        check(Stream.of(row.getPrice(), row.getLossRate(), row.getFixedLoss()).filter(Objects::nonNull).count() == 1,
                "采购单价、损耗率和固定损耗量必须且只能填写一项");
        if (row.getPrice() != null) {
            check(row.getCategoryId() == null && row.getMaxQty() == null, "采购单价按指定物料和最小量匹配");
            check(row.getSupplierId() != null && row.getPrice().signum() >= 0, "请指定供应商并填写非负单价");
        } else {
            var loss = row.getFixedLoss() == null ? row.getLossRate() : row.getFixedLoss();
            check(row.getSupplierId() == null && row.getCurrencyId() == null && loss.signum() >= 0,
                    "损耗规则不指定供应商和币种，损耗须非负");
        }
    }

    /** 先检查目标字段，再按物料类型锁定可用来源。 */
    void validateSources(MaterialPricingEntity row) {
        require(fields.canView(RESOURCE, "materialId") && (row.getSupplierId() == null || supplierAccess())
                && (row.getCurrencyId() == null || currencyAccess()));
        var source = MaterialArchive.of(materials.accessory(row.getMaterialId()));
        require(readable(source));
        var material = rules.lockSources(row, resolver.resolve(source.scope), source.accessory());
        require(material != null);
        checkColor(material, row.getColorCode());
        requireLossFields(row);
        if (row.getCategoryId() != null) {
            require(categoryAccess(source));
            var hierarchy = hierarchy(Set.of(row.getMaterialId()), true);
            check(hierarchy.path(row.getMaterialId()).contains(row.getCategoryId()), "请选择物料所属的有效分类或上级分类");
        }
    }

    /** 旧规则可能使用手填色号。只阻止在同一物料下能指向多个颜色的值，空值仍表示通用规则。 */
    static void checkColor(MaterialItemEntity material, String colorCode) {
        if (StringUtils.isBlank(colorCode) || material.getColors() == null) return;
        String code = colorCode.strip();
        check(material.getColors().stream().filter(row -> code.equals(row.getCode().strip())).limit(2).count() < 2,
                "该物料的色号对应多个颜色，请先核对物料档案");
    }

    /**
     * 执行流程：先核对请求权限 -> 锁定原行并检查版本和范围 -> 审核交给策略判断，
     * 停用核对状态及来源，其余修改仅允许草稿 -> 返回锁定行。
     * @param id 原规则主键
     * @param version 待复核的版本
     * @param action 当前操作
     * @return 经授权且已锁定的原行
     * @throws BusinessException 权限、来源、版本或状态不符
     */
    private MaterialPricingEntity lock(Long id, Integer version, String action) {
        // 严格按本次请求复核操作权，不从前端回传动作提示获取授权。
        require(allowed(PREFIX + "query") && allowed(PREFIX + action) && fields.canView(RESOURCE, "status"));
        // 查询快照可能已过期，锁内核验原始行版本。
        var row = rules.lock(id);
        check(row != null && (version == null || version.equals(row.getVersion())), "规则已变化，请刷新");
        // 供应商、物料、币种及记录范围继续沿用查询约束。
        require(rules.exists(visible(null).eq(MaterialPricingEntity::getId, id)));
        if (!REVIEW_ACTIONS.contains(action)) {
            // 停用按原行来源和状态判断，其他维护入口仅处理草稿。
            check(DISABLE.equals(action) ? disableEligible(row) : "DRAFT".equals(row.getStatus()),
                    "当前规则状态不允许此操作");
        }
        return row;
    }

    /** 生成草稿，校验页面设计必填和新建权限并在同一事务写入扩展值。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "新增阶梯规则")
    public Long create(MaterialPricingAddDTO input) {
        // 普通新增不得由客户端绑定采购来源。
        return insertDraft(input, null, null);
    }

    /**
     * 审核本单时生成待核价草稿。先验证独立引价操作权，再按新增契约写入并保留不可变来源。
     * @param input 从已审采购明细获取的计价信息
     * @param purchaseId 已锁定的采购单
     * @param lineId 合并同档报价后保留的首条原单行
     * @return 新报价主键，供同事务登记变更审计
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "采购审核生成供应商报价")
    public Long createPurchaseDraft(MaterialPricingAddDTO input, Long purchaseId, Long lineId) {
        // 仅供采购审批编排使用，身份和来源均不可由网页指定。
        require(allowed(PREFIX + "importPrice") && purchaseId != null && lineId != null);
        return insertDraft(input, purchaseId, lineId);
    }

    /** 先校验新增字段与来源，再写入草稿及公司扩展字段。手工报价不绑定采购单。 */
    private Long insertDraft(MaterialPricingAddDTO input, Long purchaseId, Long lineId) {
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add"));
        // 新增字段授权与档案查看权独立，禁止从仅可新建的列反推受限价格。
        var values = new org.springframework.beans.BeanWrapperImpl(input);
        for (String key : List.of("materialId", "supplierId", "currencyId", "unitName", "spec", "colorCode",
                "supplierColorCode", "supplierColor", "minQty", "maxQty", "fixedLoss", "categoryId", "lossRate", "price", "validFrom", "validTo", "remark")) {
            if (values.getPropertyValue(key) != null) {
                require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
            }
        }
        var row = BeanUtil.copy(input, MaterialPricingEntity.class);
        // 采购关系仅由服务端写入，后续撤审依据该关系定位。
        row.setPurchaseId(purchaseId);
        row.setPurchaseLineId(lineId);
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
        // 换供方会使采购反向检索失效，也不能将联动报价改造成其他物料或损耗。
        check(old.getPurchaseId() == null || Objects.equals(old.getSupplierId(), row.getSupplierId())
                && Objects.equals(old.getMaterialId(), row.getMaterialId()), "采购审核生成的报价不能更换物料或供应商");
        if (!samePrice(row.getPrice(), old.getPrice())) require(allowed(PREFIX + "adjust"));
        normalize(row);
        validateSources(row);
        parts.verify(row);
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean dynamic = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        // 网页会去除十进制尾零。相同值不应产生新版本或假调价记录。
        if (samePrice(old.getPrice(), row.getPrice())) row.setPrice(old.getPrice());
        if (samePrice(old.getMinQty(), row.getMinQty())) row.setMinQty(old.getMinQty());
        if (samePrice(old.getMaxQty(), row.getMaxQty())) row.setMaxQty(old.getMaxQty());
        if (samePrice(old.getFixedLoss(), row.getFixedLoss())) row.setFixedLoss(old.getFixedLoss());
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

    /** 供应商价和损耗仅在生效状态参与匹配。 */
    static boolean active(String status) {
        return "APPROVED".equals(status) || "FINANCED".equals(status);
    }

    /**
     * 执行流程：已生效规则允许停用 -> 其余记录仅允许采购审核自动生成的草稿。
     * @param row 经来源范围校验的原始规则
     * @return 状态和来源是否支持停用，操作和字段权限另行核验
     */
    private static boolean disableEligible(MaterialPricingEntity row) {
        // 已人工维护的采购衍生草稿也可单独停用，原单自动撤回仍受初始版本限制。
        return active(row.getStatus()) || "DRAFT".equals(row.getStatus()) && row.getPurchaseId() != null;
    }

    /** 读当前公司的流程配置，禁止由客户端指定目标状态。 */
    PricingPolicies.Review reviewPolicy() {
        return new PricingPolicies.Review(automation.get(PricingPolicies.SUBMIT), automation.get(PricingPolicies.FINANCE),
                automation.get(PricingPolicies.MANUAL));
    }

    /** 逐动作授权，只接受服务端声明的审批路径。 */
    static final Set<String> REVIEW_ACTIONS = Set.of("submit", "withdraw", "approve", "unapprove",
            "finance", "unfinance", "sync", "unsync");

    private boolean reviewAllowed(String action) {
        return REVIEW_ACTIONS.contains(action) && allowed(PREFIX + action);
    }

    /** 审核前再次核验关联档案和参数，唯一索引处理同一时刻两人审核冲突。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "审核阶梯规则")
    public void approve(MaterialPricingActionDTO input) {
        applyReview(input, "approve", reviewPolicy());
    }

    /** 外层批次事务中每行通过服务代理留存状态和版本变更。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "办理询报价审核与同步")
    public void review(MaterialPricingActionDTO input, String action, PricingPolicies.Review policy) {
        applyReview(input, action, policy);
    }

    private void applyReview(MaterialPricingActionDTO input, String action, PricingPolicies.Review policy) {
        require(reviewAllowed(action));
        var row = lock(input.getId(), input.getVersion(), action);
        requireMatchFields(row.getPrice() != null);
        requireLossFields(row);
        String next = policy.transitions(row.getStatus(), row.getPrice() != null).get(action);
        check(next != null, "当前规则状态或公司审核设置已变化，请刷新核对");
        if (!action.startsWith("un") && !"withdraw".equals(action)) {
            normalize(row);
            validateSources(row);
            parts.verify(row);
            design.validateRequired(RESOURCE, row, null);
        }
        row.setStatus(next);
        try {
            persist(row);
        } catch (DuplicateKeyException duplicate) {
            log.error("阶梯规则 - 相同适用条件审核冲突，用户 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "相同条件、最小适用量和生效日期已有已审规则");
        }
    }

    /** 从同一供应商、物料和物料色号的最近有效报价带出供方颜色，只修改草稿。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "刷新报价供方颜色")
    public void refreshColor(MaterialPricingActionDTO input) {
        require(allowed(PREFIX + "refreshColor") && Stream.of("supplierColorCode", "supplierColor")
                .allMatch(key -> fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE, key)));
        var row = lock(input.getId(), input.getVersion(), "update");
        requireMatchFields(true);
        check(row.getPrice() != null && !row.getColorCode().isEmpty(), "请选择已填物料色号的采购价草稿");
        validateSources(row);
        var sources = rules.selectList(visible(null).eq(MaterialPricingEntity::getMaterialId, row.getMaterialId())
                .eq(MaterialPricingEntity::getSupplierId, row.getSupplierId())
                .eq(MaterialPricingEntity::getColorCode, row.getColorCode())
                .in(MaterialPricingEntity::getStatus, "APPROVED", "FINANCED")
                .le(MaterialPricingEntity::getValidFrom, row.getValidFrom())
                .and(q -> q.isNull(MaterialPricingEntity::getValidTo).or().ge(MaterialPricingEntity::getValidTo, row.getValidFrom()))
                .and(q -> q.isNotNull(MaterialPricingEntity::getSupplierColor).or().isNotNull(MaterialPricingEntity::getSupplierColorCode))
                .orderByDesc(MaterialPricingEntity::getValidFrom).orderByDesc(MaterialPricingEntity::getId));
        check(!sources.isEmpty(), "没有与生效日、物料色号和供应商对应的已生效供方颜色");
        var selected = rules.lock(sources.getFirst().getId());
        check(selected != null && active(selected.getStatus())
                && selected.getVersion().equals(sources.getFirst().getVersion()), "供方颜色来源已变更，请刷新");
        if (Objects.equals(row.getSupplierColor(), selected.getSupplierColor())
                && Objects.equals(row.getSupplierColorCode(), selected.getSupplierColorCode())) return;
        var before = BeanUtil.copy(row, MaterialPricingEntity.class);
        row.setSupplierColor(selected.getSupplierColor());
        row.setSupplierColorCode(selected.getSupplierColorCode());
        design.validateRequired(RESOURCE, row, before);
        persist(row);
    }

    /**
     * 执行流程：锁定规则核对权限、状态和来源 -> 校验匹配字段 -> 停止后续匹配，不修改已保存单据。
     * @param input 单条规则主键和最新版本
     * @throws BusinessException 权限、版本、来源或状态不符
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "停用阶梯规则")
    public void disable(MaterialPricingActionDTO input) {
        // 独立动作重新锁定原行，与列表提示共用相同的来源及状态条件。
        var row = lock(input.getId(), input.getVersion(), DISABLE);
        // 当前请求的匹配条件须完整可见，不能沿用其他请求的提示。
        requireMatchFields(row.getPrice() != null);
        requireLossFields(row);
        // 仅变更当前规则，保留版本冲突检查。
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

    /**
     * 匹配和审核共用同一套必需字段。
     * 执行流程：核对查询权和公共匹配字段 -> 报价另查供应商和币种，损耗无需这些权限 -> 返回授权交集。
     * @param price 是否为采购单价
     * @return 匹配条件与结果均可见时为真
     */
    private boolean canViewMatchFields(boolean price) {
        // 逐项检查原匹配契约，不以单价或损耗率一个字段代表所有条件。
        return allowed(PREFIX + "query") && Stream.of("materialId", "unitName", "spec", "colorCode",
                "minQty", "validFrom", "validTo", "status", price ? "price" : "lossRate")
                .allMatch(key -> fields.canView(RESOURCE, key)) && (!price || supplierAccess() && currencyAccess());
    }

    /**
     * 执行流程：按当前账号重新核对匹配字段 -> 缺权拒绝试算或办理，授权完整时继续。
     * @param price 是否为采购单价
     * @throws BusinessException 必需字段或来源不可见
     */
    void requireMatchFields(boolean price) {
        // 不信任列表缓存的动作，办理时仍须核验本次请求。
        require(canViewMatchFields(price));
    }

    /**
     * 执行流程：逐项识别数量上限、固定损耗与分类 -> 跳过未设置条件，汇总已设置条件的查看权。
     * @param row 库中原始规则
     * @return 本行所有有效附加条件均可见时为真
     */
    private boolean canViewLossFields(MaterialPricingEntity row) {
        // 普通规则仍沿用原权限，不因新字段为空而额外要求授权。
        return (row.getMaxQty() == null || fields.canView(RESOURCE, "maxQty"))
                && (row.getFixedLoss() == null || fields.canView(RESOURCE, "fixedLoss"))
                && (row.getCategoryId() == null || fields.canView(RESOURCE, "categoryId"));
    }

    /**
     * 执行流程：按行核对附加条件 -> 缺权即拒绝，未设置的条件不影响原规则。
     * @param row 待校验规则
     * @throws BusinessException 本行使用的附加字段不可见
     */
    void requireLossFields(MaterialPricingEntity row) {
        // 执行时以当前记录和当前请求权限为准。
        require(canViewLossFields(row));
    }

    /** 父链按从近到远排列。脏数据形成环时终止，不沿环重复查库。 */
    record Hierarchy(Map<Long, MaterialItemEntity> items, Map<Long, Long> parents) {
        List<Long> path(Long id) {
            var result = new ArrayList<Long>();
            Long next = items.containsKey(id) ? items.get(id).getCategoryId() : null;
            while (next != null && parents.containsKey(next) && !result.contains(next)) {
                result.add(next);
                next = parents.get(next);
            }
            return result;
        }
    }

    /** 按层批量取祖先，保存时同事务复核物料归属与分类有效性。 */
    private Hierarchy hierarchy(Set<Long> ids, boolean lock) {
        var items = new HashMap<Long, MaterialItemEntity>();
        var parents = new HashMap<Long, Long>();
        var pending = new HashSet<Long>();
        for (var item : rules.pathItems(ids, lock)) {
            items.put(item.getId(), item);
            if (item.getCategoryId() != null) pending.add(item.getCategoryId());
        }
        var visited = new HashSet<Long>();
        while (!pending.isEmpty()) {
            visited.addAll(pending);
            var level = rules.pathCategories(pending, lock);
            pending = new HashSet<>();
            for (var node : level) {
                parents.put(node.getId(), node.getParentId());
                if (node.getParentId() != null && node.getParentId() > 0 && !visited.contains(node.getParentId()))
                    pending.add(node.getParentId());
            }
        }
        return new Hierarchy(items, parents);
    }

    /** 先匹配物料再按最近祖先回退，试算与保存走相同分组。 */
    record LossTiers(boolean range, Map<Long, List<MaterialPricingEntity>> exact,
            Map<Long, List<MaterialPricingEntity>> grouped, Hierarchy hierarchy) {
        boolean contains(Long id) {
            return exact.containsKey(id) || hierarchy.path(id).stream().anyMatch(grouped::containsKey);
        }

        MaterialPricingEntity choose(MaterialPricingMatchDTO input) {
            Long id = input.getMaterialId();
            var direct = PricingMatch.choose(exact.get(id), input, range, null);
            if (direct != null) return direct;
            for (Long category : hierarchy.path(id)) {
                var inherited = PricingMatch.choose(grouped.get(category), input, true, category);
                if (inherited != null) return inherited;
            }
            return null;
        }
    }

    /** 仅开关启用时纳入旧口径；来源物料迁出分类后不再由其提供该分类规则。 */
    LossTiers lossTiers(Set<Long> ids, LocalDate date, boolean lock) {
        boolean range = automation.get(PricingPolicies.RANGE);
        var tree = range ? hierarchy(ids, lock) : new Hierarchy(Map.of(), Map.of());
        var query = Wrappers.lambdaQuery(MaterialPricingEntity.class)
                .eq(MaterialPricingEntity::getStatus, "APPROVED").isNull(MaterialPricingEntity::getSupplierId)
                .le(MaterialPricingEntity::getValidFrom, date)
                .and(q -> q.isNull(MaterialPricingEntity::getValidTo).or().ge(MaterialPricingEntity::getValidTo, date))
                .and(q -> {
                    q.and(p -> p.isNull(MaterialPricingEntity::getCategoryId).in(MaterialPricingEntity::getMaterialId, ids));
                    if (!tree.parents().isEmpty()) q.or().in(MaterialPricingEntity::getCategoryId, tree.parents().keySet());
                });
        if (!range) query.isNull(MaterialPricingEntity::getMaxQty).isNull(MaterialPricingEntity::getFixedLoss);
        var rows = rules.selectList(query);
        var anchors = rows.stream().filter(row -> row.getCategoryId() != null)
                .map(MaterialPricingEntity::getMaterialId).collect(Collectors.toSet());
        var sources = anchors.isEmpty() ? tree : hierarchy(anchors, lock);
        var exact = new HashMap<Long, List<MaterialPricingEntity>>();
        var grouped = new HashMap<Long, List<MaterialPricingEntity>>();
        for (var row : rows) {
            if (row.getCategoryId() == null) exact.computeIfAbsent(row.getMaterialId(), key -> new ArrayList<>()).add(row);
            else if (sources.path(row.getMaterialId()).contains(row.getCategoryId()))
                grouped.computeIfAbsent(row.getCategoryId(), key -> new ArrayList<>()).add(row);
        }
        return new LossTiers(range, exact, grouped, tree);
    }

    /** 复核命中的规则条件与目标物料分类字段。 */
    void requireLossAccess(LossTiers tiers, Long id, MaterialPricingEntity row) {
        requireLossFields(row);
        if (row.getCategoryId() != null) {
            var target = tiers.hierarchy().items().get(id);
            require(target != null && categoryAccess(MaterialArchive.of(target.getAccessoryFlag())));
        }
    }

    /** 已手动输入的单价保持不变，仅生成空价明细时读取公司策略。 */
    boolean useDefaultPrice() {
        return automation.get(PricingPolicies.DEFAULT_PRICE);
    }

    /**
     * 读取采购补色策略。先确认存在可补色的新行，再由公司设置决定是否使用已生效的供应商报价。
     * @return 允许自动补齐采购行供方颜色时为真
     */
    boolean useSupplierColor() {
        // 与采购转入默认单价开关独立，不能据此覆盖单价。
        return automation.get(PricingPolicies.SUPPLIER_COLOR);
    }

    /** 即便没有适用规则，历史价也必须校验当前主体有权选择的来源。 */
    private OrderKind matchSources(MaterialPricingMatchDTO input) {
        require(allowed(PREFIX + "query") && fields.canView(RESOURCE, "materialId"));
        var source = MaterialArchive.of(materials.accessory(input.getMaterialId()));
        require(readable(source));
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getId, input.getMaterialId())
                .eq(MaterialItemEntity::getAccessoryFlag, source.accessory());
        query.select(MaterialItemEntity::getId, MaterialItemEntity::getColors);
        var material = materials.selectOne(scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId));
        require(material != null);
        checkColor(material, input.getColorCode());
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
        if (input.getSupplierId() != null) {
            var candidates = rules.selectList(visible(null).eq(MaterialPricingEntity::getMaterialId, input.getMaterialId())
                    .in(MaterialPricingEntity::getStatus, "APPROVED", "FINANCED"));
            var selected = PricingMatch.choose(candidates, input);
            return selected == null ? null : views(List.of(selected), false).getFirst();
        }
        var tiers = lossTiers(Set.of(input.getMaterialId()), input.getDate(), false);
        var selected = tiers.choose(input);
        if (selected == null) return null;
        requireLossAccess(tiers, input.getMaterialId(), selected);
        require(rules.exists(visible(null).eq(MaterialPricingEntity::getId, selected.getId())));
        var result = views(List.of(selected), false).getFirst();
        if (selected.getFixedLoss() != null && input.getSingleQty() != null)
            result.setLossRate(PricingMatch.rate(selected, input));
        return result;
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
