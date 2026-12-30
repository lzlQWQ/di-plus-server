package com.diluxue.diplus.boot.module.business.sales.packaging.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.sales.packaging.dao.PackagingDao;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingAddDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.sales.packaging.dao.PackagingSnapshotDao;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity.Part;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingSnapshotEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.beans.BeanWrapperImpl;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 公司共用的销售包装参数。每个方案有独立的数量区间、装箱量、短溢容差和计价条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PackagingService extends ServiceImpl<PackagingDao, PackagingEntity> implements PageRecords.ReferenceSource {
    /** 读和修改共用字段标识。 */
    private static final String RESOURCE = "salesPackaging";
    /** 只有新增和复制使用新增权限。 */
    private static final String CREATE = RESOURCE + "Create";
    /** 公式只接受十进制常量、四个旧占位符、括号和四则运算。 */
    private static final Pattern TOKEN = Pattern.compile(
            "\\G\\s*(【(?:Length|Wide|High|BasePrice)】|Length|Wide|High|BasePrice|[0-9]+(?:\\.[0-9]+)?|[()+*/-])");
    /** 箱价保留六位小数，金额保留两位。 */
    private static final int PRICE_SCALE = 6;
    /** 金额精度。 */
    private static final int MONEY_SCALE = 2;
    /** 写入和复制允许处理的原始字段。 */
    private static final List<String> INPUT = List.of("name", "customerId", "supplierId", "packMethod", "qtyStart",
            "qtyEnd", "lowLimit", "upLimit", "capacity", "boxType", "unit", "length", "width", "height",
            "basePrice", "formula", "remark");
    /** Wrapper 中显式使用实体相同的 JSON 处理器。 */
    private static final String JSON_MAPPING = "typeHandler=com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler";
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final CustomerArchiveDao customers;
    private final PartnerArchiveDao suppliers;
    private final SalesService sales;
    private final MaterialItemDao materials;
    private final DataScopeOperations scopes;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final PackagingSnapshotDao snapshots;
    private final AuditEventPublisher publisher;

    /** 核验请求权限快照 -> 仅登录管理员或具有明确授权的人员可访问。 */
    private boolean allowed(String permission) {
        // 使用本次请求的角色和个人权限并集。
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(permission));
    }

    /** 检查主资源字段 -> 来源名称另外检查来源入口与名称授权。 */
    private boolean sees(String key) {
        // 关联资料只有键和名称均获得授权才允许使用。
        return fields.canView(RESOURCE, key) && switch (key) {
            case "customerId" -> allowed(CustomerStatusEnum.PERM_QUERY) && fields.canView("customer", "name");
            case "supplierId" -> allowed("partner:supplier:query") && fields.canView("partnerSupplier", "name");
            default -> true;
        };
    }

    /** 校验条件 -> 失败仅记录拒绝原因，不记录客户、单价或公式值。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 业务失败直接终止并由外层事务回滚。
            log.error("客户包装 - 校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 校验角色和来源可见性 -> 不区分无权与来源不可访问。 */
    private static void permit(boolean valid) {
        if (!valid) {
            // 仅返回通用权限提示，避免泄露档案状态。
            log.error("客户包装 - 权限不足, module: {}", RESOURCE);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对包装方案、订单及来源字段权限");
        }
    }

    /** 分页前核对筛选项 -> 应用公司表头和动态条件 -> 批量投影。 */
    @Transactional(readOnly = true)
    public PageResult<PackagingVO> queryPage(PackagingQueryDTO query) {
        // 清除旧的自由排序，限制分页尺寸。
        log.info("客户包装 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "分页参数无效");
        permit((StringUtils.isBlank(query.getKeyword()) || sees("name"))
                && (query.getCustomerId() == null && query.getGeneral() == null || sees("customerId"))
                && (query.getDisabledFlag() == null || sees("disabledFlag")));
        query.setSortItemList(null);
        // 公司共享参数没有单据部门范围，关联名称在组装时独立核验。
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        if (filtersParts(query.getExtensionFilter())) {
            // 动态列可用于筛选包装物，命中隐藏行不得改变用户看到的总数。
            permit(sees("lines") && sees("materialId"));
            var candidates = super.list(wrapper.select(PackagingEntity::getId, PackagingEntity::getParts));
            var hidden = new ArrayList<Long>();
            // 每批最多 100 个方案、2 万个物料键，避免长 IN 列表。
            for (int from = 0; from < candidates.size(); from += 100) {
                var batch = candidates.subList(from, Math.min(from + 100, candidates.size()));
                var keys = batch.stream().flatMap(r -> r.getParts().stream()).map(Part::getMaterialId).distinct().toList();
                var sources = materialSources(keys, false, false);
                for (var row : batch) {
                    if (row.getParts().stream().anyMatch(p -> !sources.containsKey(p.getMaterialId()))) hidden.add(row.getId());
                }
            }
            // 按同一条件重新生成完整投影，避免克隆含有未序列化回调的查询对象。
            wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
            wrapper.notIn(!hidden.isEmpty(), PackagingEntity::getId, hidden);
        }
        var page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false, false));
    }

    /** 只有按明细动态列筛选时才额外检查各行来源，主档动态列沿用公司共享。 */
    private boolean filtersParts(String raw) {
        if (StringUtils.isBlank(raw)) return false;
        var codes = design.filters(RESOURCE, raw).stream().map(PageDesignService.Filter::code).collect(Collectors.toSet());
        return design.schema(RESOURCE).fields().stream().map(PageDesignService.Visible::field)
                .anyMatch(f -> f.detail() && codes.contains(f.code()));
    }

    /** 按主键读取 -> 复用列表字段投影和审计姓名裁剪。 */
    public PackagingVO queryDetail(Long id) {
        // 不返回持久化实体。
        log.info("客户包装 - 详情, id: {}", id);
        var row = super.getById(id);
        check(row != null, "方案不存在或已删除");
        return views(List.of(row), true, false).getFirst();
    }

    /** 按原档读取 -> 要求完整包装物组和原料权限 -> 写入预览另查停用和可修改状态。 */
    public PackagingVO workbook(Long id, boolean writing) {
        // 明细工作簿不允许按隐藏的行或不完整集合处理。
        permit(sees("lines") && sees("materialId"));
        var row = queryDetail(id);
        permit(row.getLines() != null);
        if (writing) {
            permit(sees("disabledFlag") && fields.canEdit(RESOURCE, "lines"));
            check(Boolean.TRUE.equals(row.getDisabledFlag()), "请先停用方案再导入");
        }
        return row;
    }

    /** 只投影方案树需要的客户、编码及名称，复核来源后交前端按客户分组。 */
    public List<PackagingVO> queryTree() {
        // 没有客户字段时不允许按客户分组。
        permit(sees("customerId") && sees("name"));
        log.info("客户包装 - 方案树, userId: {}", RequestUtil.getRequestUserId());
        var rows = super.lambdaQuery().select(PackagingEntity::getId, PackagingEntity::getCustomerId, PackagingEntity::getName,
                PackagingEntity::getCode, PackagingEntity::getDisabledFlag, PackagingEntity::getVersion)
                .orderByDesc(PackagingEntity::getCreateTime, PackagingEntity::getId).list();
        // 不向树接口加载价格、包装物或动态值。
        var keys = rows.stream().map(PackagingEntity::getCustomerId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> names = keys.isEmpty() ? Map.of() : customers.selectList(
                Wrappers.lambdaQuery(CustomerArchiveEntity.class).select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                        .in(CustomerArchiveEntity::getId, keys)).stream()
                .collect(Collectors.toMap(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName));
        // 已删除的客户不能显示成通用节点。
        return rows.stream().filter(r -> r.getCustomerId() == null || names.containsKey(r.getCustomerId())).map(row -> {
            var node = BeanUtil.copy(row, PackagingVO.class);
            if (row.getCustomerId() != null) node.setCustomerName(names.get(row.getCustomerId()));
            return node;
        }).toList();
    }

    /** 按原档校验 -> 加载已冻结的版本 -> 按当前权限过滤，禁止用当前动态值污染历史。 */
    public List<PackagingVO> querySnapshots(Long id) {
        // 禁止跨方案查询，历史读不再试算原始来源价格。
        log.info("客户包装 - 查询启用历史, id: {}", id);
        permit(allowed("sales:packaging:history") && allowed("sales:packaging:query"));
        check(super.getById(id) != null, "原方案不存在");
        var versions = snapshots.selectList(Wrappers.lambdaQuery(PackagingSnapshotEntity.class)
                .eq(PackagingSnapshotEntity::getPackagingId, id)
                .orderByDesc(PackagingSnapshotEntity::getCreateTime, PackagingSnapshotEntity::getId));
        // 历史显示启用时的操作者和实际版本。
        for (var history : versions) {
            var row = history.getContent();
            row.setUpdateBy(history.getCreateBy());
            row.setUpdateTime(history.getCreateTime());
            row.setVersion(history.getSchemeVersion());
        }
        var result = views(versions.stream().map(PackagingSnapshotEntity::getContent).toList(), true, false, true);
        // 同一方案多次启用的业务主键相同，按方案内唯一版本号取各自的历史键。
        var histories = versions.stream().collect(Collectors.toMap(PackagingSnapshotEntity::getSchemeVersion, PackagingSnapshotEntity::getId));
        // 主表动态值按当前字段权限和人员范围投影，老版本无留存时保持空白。
        design.fill(RESOURCE, result, row -> histories.get(row.getVersion()));
        // 仅以启用历史的独立记录键回填当次保存的包装物动态列，按当前权限再次裁剪。
        var groups = new LinkedHashMap<Long, List<PackagingVO.Line>>();
        for (int i = 0; i < result.size(); i++) {
            var lines = result.get(i).getLines();
            if (lines != null && !lines.isEmpty()) groups.put(versions.get(i).getId(), lines);
        }
        design.fillSnapshots(RESOURCE, "lines", groups, PackagingVO.Line::getId);
        return result;
    }

    /** 当前值读取 -> 按请求类型填充动态列。 */
    private List<PackagingVO> views(List<PackagingEntity> rows, boolean detail, boolean quote) {
        return views(rows, detail, quote, false);
    }

    /** 按页提取来源键 -> 批量复核客户与供应商 -> 订单试算排除停用来源，档案保留历史名称。 */
    private List<PackagingVO> views(List<PackagingEntity> rows, boolean detail, boolean quote, boolean historical) {
        // 避免空 IN 变为无限制查询。
        if (rows.isEmpty()) return List.of();
        // 无名称权限时不执行来源查询。
        var customerIds = rows.stream().map(PackagingEntity::getCustomerId).filter(Objects::nonNull).distinct().toList();
        var supplierIds = rows.stream().map(PackagingEntity::getSupplierId).filter(Objects::nonNull).distinct().toList();
        // 客户和供应商为共享主档，仅取名称和定位键。
        Map<Long, String> customerNames = !sees("customerId") || customerIds.isEmpty() ? Map.of()
                : customers.selectList(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                        .select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                        .in(CustomerArchiveEntity::getId, customerIds)
                        .eq(quote, CustomerArchiveEntity::getStatus, CustomerStatusEnum.ENABLED.getValue()))
                .stream().collect(Collectors.toMap(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName));
        // 共表的加工厂不能作为供应商使用。
        Map<Long, String> supplierNames = !sees("supplierId") || supplierIds.isEmpty() ? Map.of()
                : suppliers.selectList(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                        .in(PartnerArchiveEntity::getId, supplierIds)
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER_VALUE)
                        .eq(quote, PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED))
                .stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName));
        // 计算结果本身和参与运算的字段都必须可见。
        boolean pricing = List.of("boxPrice", "basePrice", "length", "width", "height", "unit", "formula", "boxType")
                .stream().allMatch(this::sees);
        // 在批量转换后再填充授权的关联值。
        List<PackagingVO> result = new ArrayList<>();
        // 原档范围决定可见的整组明细，禁止按部分明细计算总价。
        var keys = rows.stream().flatMap(r -> r.getParts().stream()).map(Part::getMaterialId).distinct().toList();
        var sources = materialSources(keys, quote, false);
        for (var row : rows) {
            // 实时来源不可用时清除关联键，避免显示原始 ID。
            boolean client = row.getCustomerId() == null || customerNames.containsKey(row.getCustomerId());
            boolean supplier = row.getSupplierId() == null || supplierNames.containsKey(row.getSupplierId());
            if (quote && (!client || !supplier)) continue;
            // 仅将已核准名称映射到受控输出。
            var vo = BeanUtil.copy(row, PackagingVO.class);
            if (!client) {
                // 已失效的专用客户不得被误标为通用方案。
                vo.setCustomerId(null);
                if (sees("customerId")) vo.setCustomerName("原客户已失效");
            }
            if (!supplier) {
                // 仅有来源名称权时才提示原供应商已失效。
                vo.setSupplierId(null);
                if (sees("supplierId")) vo.setSupplierName("原供应商已失效");
            }
            if (vo.getCustomerId() != null) vo.setCustomerName(customerNames.get(vo.getCustomerId()));
            if (vo.getSupplierId() != null) vo.setSupplierName(supplierNames.get(vo.getSupplierId()));
            boolean complete = projectParts(row, vo, sources, detail || quote, historical);
            if (quote && !complete) continue;
            if (pricing && supplier && complete && (row.getParts().isEmpty() || vo.getMaterialTotal() != null)) {
                // 原纸箱公式只计箱材本身，其他包装物按每箱用量累加。
                vo.setBoxPrice(price(row).add(Objects.requireNonNullElse(vo.getMaterialTotal(), BigDecimal.ZERO)));
            }
            result.add(vo);
        }
        // 动态字段和人员姓名复用主档统一权限。
        users.fillAuditNames(result, RESOURCE, detail);
        if (!historical) design.fill(RESOURCE, result);
        return result;
    }

    /** 复核销售订单及来源 -> 读取全部适用档位 -> 输出每种可选方案的短溢和箱价，不做自动拦单。 */
    @Transactional(readOnly = true)
    public List<PackagingVO> quote(Long id, BigDecimal packedQty) {
        // 被装箱模块内部调用时也要复核操作授权。
        log.info("客户包装 - 订单试算, id: {}", id);
        permit(allowed("sales:packaging:query") && allowed("sales:packaging:quote"));
        sales.require("query");
        permit(List.of("name", "customerId", "packMethod", "qtyStart", "qtyEnd", "disabledFlag", "orderQty")
                .stream().allMatch(this::sees));
        // 原销售服务会在任一明细来源不可见时移除总量。
        var doc = sales.detail(id);
        permit(doc.containsKey("customerId") && doc.containsKey("totalQuantity"));
        // 不接受调用方传入订单客户或计划量。
        var client = Long.valueOf(doc.get("customerId").toString());
        var planned = new BigDecimal(doc.get("totalQuantity").toString());
        check(planned.signum() > 0 && (packedQty == null || packedQty.signum() >= 0), "请核对订单和装箱数量");
        // 停用客户不能套用通用方案。
        customer(client, false);
        // 通用与客户专用同时列出，避免自动套用不确定的档位。
        var rows = super.lambdaQuery().eq(PackagingEntity::getDisabledFlag, false)
                .and(q -> q.eq(PackagingEntity::getCustomerId, client).or().isNull(PackagingEntity::getCustomerId))
                .le(PackagingEntity::getQtyStart, planned).ge(PackagingEntity::getQtyEnd, planned)
                .orderByDesc(PackagingEntity::getCreateTime, PackagingEntity::getId).list();
        // 计算后交由统一字段序列化裁剪只读结果。
        var result = views(rows, false, true);
        for (var view : result) {
            // 结果只使用当前人有权查看的原始值。
            if (!sees("lowLimit")) view.setLowLimit(null);
            if (!sees("upLimit")) view.setUpLimit(null);
            if (!sees("capacity")) view.setCapacity(null);
            estimate(view, planned, packedQty);
            // 内部装箱调用也只取得有权查看的字段，不能依赖 HTTP 序列化代为隐藏。
            var projection = new BeanWrapperImpl(view);
            for (var key : INPUT) {
                if (!sees(key)) projection.setPropertyValue(key, null);
            }
            if (!sees("minimumQty")) view.setMinimumQty(null);
            if (!sees("maximumQty")) view.setMaximumQty(null);
            if (!sees("difference")) view.setDifference(null);
            if (!sees("boxCount")) view.setBoxCount(null);
            if (!sees("boxCount") || !sees("totalPrice")) view.setTotalPrice(null);
        }
        return result;
    }

    /** 原订单量与用户试装量分开 -> 短装下界向上取整，溢装上界向下取整 -> 尾箱也按一箱计价。 */
    static void estimate(PackagingVO view, BigDecimal planned, BigDecimal actual) {
        // 未填实装量时仅按原单预估箱数，不伪造实装差量。
        view.setOrderQty(planned);
        if (actual != null) view.setDifference(actual.subtract(planned));
        // 两侧分别计算，以免缺少一侧查看权时推导另一侧的规则。
        if (view.getLowLimit() != null) view.setMinimumQty(planned.multiply(BigDecimal.ONE.subtract(
                view.getLowLimit().movePointLeft(2))).setScale(0, RoundingMode.CEILING));
        if (view.getUpLimit() != null) view.setMaximumQty(planned.multiply(BigDecimal.ONE.add(
                view.getUpLimit().movePointLeft(2))).setScale(0, RoundingMode.FLOOR));
        if (view.getCapacity() != null) {
            // 每箱装量为严格正整数。
            var boxes = (actual == null ? planned : actual).divide(BigDecimal.valueOf(view.getCapacity()), 0, RoundingMode.CEILING);
            view.setBoxCount(boxes);
            if (view.getBoxPrice() != null) view.setTotalPrice(boxes.multiply(view.getBoxPrice()).setScale(MONEY_SCALE, RoundingMode.HALF_UP));
        }
    }

    /** 查询当前有权引用的物料 -> 区分面料与辅料的字段和部门范围。 */
    private Map<Long, MaterialItemEntity> materialSources(Collection<Long> keys, boolean active, boolean lock) {
        // 匹配原档必须能看编码和名称，价格另验。
        if (keys.isEmpty() || !sees("lines") || !sees("materialId")) return Map.of();
        var result = new HashMap<Long, MaterialItemEntity>();
        for (var kind : MaterialArchive.values()) {
            // 来源按真实类别判断，不信任浏览器提交的类别。
            if (!allowed(kind.permission + "query") || !fields.canView(kind.resource, "name")
                    || !fields.canView(kind.resource, "code") || !fields.canView(kind.resource, "disabledFlag")) continue;
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName,
                            MaterialItemEntity::getCostPrice, MaterialItemEntity::getPurchaseUnitId, MaterialItemEntity::getAccessoryFlag)
                    .eq(MaterialItemEntity::getAccessoryFlag, kind.accessory())
                    .eq(active, MaterialItemEntity::getDisabledFlag, false)
                    .in(MaterialItemEntity::getId, keys).orderByAsc(MaterialItemEntity::getId);
            // 范围校验禁止携带原始 SQL，先限定范围，再为引用和启用追加共享锁。
            var scoped = scopes.query(q, kind.scope, MaterialItemEntity::getDepartmentId);
            if (lock) scoped.last("FOR SHARE");
            for (var row : materials.selectList(scoped)) {
                result.put(row.getId(), row);
            }
        }
        return result;
    }

    /** 原始成本与包装单价都可见才允许使用金额。 */
    private boolean seesPrice(MaterialItemEntity source) {
        // 按当前原档类别核验成本字段。
        return sees("unitPrice") && fields.canView(MaterialArchive.of(source.getAccessoryFlag()).resource, "costPrice");
    }

    /** 完整读取原行 -> 当引用停用则停止启用和复制，不自动重算过去的成本。 */
    private void verifyParts(List<Part> parts, boolean active) {
        // 明细属于公司共享方案，但物料可见范围独立生效。
        if (parts.isEmpty()) return;
        var materials = materialSources(parts.stream().map(Part::getMaterialId).toList(), active, true);
        permit(materials.size() == parts.size());
    }

    /** 在固定金额精度逐行结算 -> 累计单箱包装物总额。 */
    static BigDecimal cost(List<Part> parts) {
        // 零用量可保留，源档没有成本不隐式补零。
        return parts.stream().map(part -> part.getUsageQty().multiply(part.getUnitPrice())
                        .setScale(PRICE_SCALE, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 校验全部来源 -> 裁剪物料、单价、合计与动态列 -> 失败不返回部分合计。 */
    private boolean projectParts(PackagingEntity row, PackagingVO vo, Map<Long, MaterialItemEntity> sources,
                                 boolean detail, boolean historical) {
        // 空方案可由有权用户添加首行。
        var parts = row.getParts();
        if (parts.stream().anyMatch(part -> !sources.containsKey(part.getMaterialId()))) return false;
        if (sees("materialTotal") && sees("lineAmount") && sees("usageQty") && sees("lines")
                && parts.stream().allMatch(part -> seesPrice(sources.get(part.getMaterialId())))) {
            vo.setMaterialTotal(cost(parts));
        }
        if (!detail || !sees("lines")) return true;
        var lines = new ArrayList<PackagingVO.Line>();
        for (var part : parts) {
            // 使用冻结的名称和价格，当前原档仅作权限和范围校验。
            var material = sources.get(part.getMaterialId());
            var line = BeanUtil.copy(part, PackagingVO.Line.class);
            if (!fields.canView(MaterialArchive.of(material.getAccessoryFlag()).resource, "purchaseUnitId")) line.setUnitId(null);
            if (!seesPrice(material)) line.setUnitPrice(null);
            if (!sees("lineRemark")) line.setLineRemark(null);
            if (!sees("usageQty")) line.setUsageQty(null);
            if (line.getUsageQty() != null && line.getUnitPrice() != null && sees("lineAmount")) line.setLineAmount(cost(List.of(part)));
            lines.add(line);
        }
        // 历史不混入当下明细动态值。
        if (!historical) design.fillRows(RESOURCE, row.getId(), "lines", lines, PackagingVO.Line::getId);
        vo.setLines(lines);
        return true;
    }

    /** 从有权来源复制整组明细 -> 禁止带原行主键和无新增权的动态列。 */
    private List<PackagingUpdateDTO.Line> copiedLines(PackagingEntity old, boolean create) {
        // 禁止借复制清空或夹带不可见的来源行。
        verifyParts(old.getParts(), true);
        if (old.getParts().isEmpty()) return List.of();
        permit(sees("lineRemark") && sees("usageQty") && fields.canEdit(create ? CREATE : RESOURCE, "lines"));
        var lines = BeanUtil.copyList(old.getParts(), PackagingUpdateDTO.Line.class);
        design.fillRows(RESOURCE, old.getId(), "lines", lines, PackagingUpdateDTO.Line::getId);
        for (var line : lines) {
            // 每个复制件需要新的行身份与来源校验。
            line.setId(null);
            var values = line.getRowExtensions();
            if (values == null) continue;
            var patch = new HashMap<String, List<String>>();
            values.forEach((key, value) -> {
                if (fields.canEdit(RESOURCE, key + "_new")) patch.put(key, value);
            });
            line.setRowExtensions(patch);
        }
        return lines;
    }

    /** 先验主档和每行身份 -> 锁定物料并冻结单位成本 -> 保存整组及动态值，不改未提交行字段。 */
    private boolean replaceParts(PackagingEntity row, List<PackagingUpdateDTO.Line> input, boolean create) {
        // 非新建时检查原档完整性，以免缺权裁剪造成误删。
        var resource = create ? CREATE : RESOURCE;
        permit(sees("lines") && fields.canEdit(resource, "lines"));
        verifyParts(row.getParts(), false);
        var remaining = row.getParts().stream().collect(Collectors.toMap(Part::getId, value -> value));
        var previousKeys = input.stream().map(PackagingUpdateDTO.Line::getId).toList();
        // 批量解析本次新增的引用。
        var requested = input.stream().filter(line -> line.getId() == null).map(PackagingUpdateDTO.Line::getMaterialId)
                .filter(Objects::nonNull).distinct().toList();
        var requestedMaterials = materialSources(requested, true, true);
        var selected = new HashSet<Long>();
        var parts = new ArrayList<Part>();
        // 同一方案含有重复物料时拒绝整组。
        boolean changed = input.size() != row.getParts().size();
        for (var item : input) {
            boolean fresh = item.getId() == null;
            var source = fresh ? null : remaining.remove(item.getId());
            check(fresh || source != null, "包装物行重复或不属于本方案");
            var part = fresh ? new Part() : BeanUtil.copy(source, Part.class);
            if (fresh) {
                // 新行必须读取真实来源的成本价，不允许请求体指定历史价格。
                permit(fields.canEdit(resource, "materialId") && sees("materialId"));
                check(item.getMaterialId() != null && item.getUsageQty() != null, "请选择包装物并填写用量");
                var material = requestedMaterials.get(item.getMaterialId());
                permit(material != null && seesPrice(material));
                check(material.getCostPrice() != null && material.getCostPrice().signum() >= 0, "包装物缺少有效的成本价");
                part.setId(ids.nextLongId());
                part.setMaterialId(material.getId());
                part.setMaterialCode(material.getCode());
                part.setMaterialName(material.getName());
                part.setUnitPrice(material.getCostPrice());
                part.setUnitId(material.getPurchaseUnitId());
                changed = true;
            } else {
                // 原行不可换料，避免移走原物料的金额与动态值。
                check(item.getMaterialId() == null || source.getMaterialId().equals(item.getMaterialId()), "请先移除原行再选用其他包装物");
                if (!changed && !source.getId().equals(row.getParts().get(parts.size()).getId())) changed = true;
            }
            // 省略用量保留原值，零是明确输入。
            if (item.getUsageQty() != null) {
                permit(sees("usageQty") && fields.canEdit(resource, "usageQty"));
                if (fresh || item.getUsageQty().compareTo(part.getUsageQty()) != 0) changed = true;
                part.setUsageQty(item.getUsageQty());
            }
            if (item.getLineRemark() != null) {
                permit(sees("lineRemark") && fields.canEdit(resource, "lineRemark"));
                var remark = StringUtils.stripToNull(item.getLineRemark());
                if (!Objects.equals(remark, part.getLineRemark())) changed = true;
                part.setLineRemark(remark);
            }
            check(selected.add(part.getMaterialId()), "同一方案不可重复添加同一包装物");
            parts.add(part);
        }
        // 只有所有可写列都已授权时允许移除原行。
        if (!remaining.isEmpty()) {
            permit(List.of("materialId", "usageQty", "lineRemark").stream()
                    .allMatch(key -> sees(key) && fields.canEdit(resource, key)));
        }
        // 没有提交的动态列由统一服务按原行键保留，删除、替换和复制同事务。
        boolean dynamic = design.saveRows(RESOURCE, row.getId(), "lines", input, previousKeys,
                parts.stream().map(Part::getId).toList(), create);
        row.setParts(parts);
        return changed || dynamic;
    }

    /** 仅按固定词法取值 -> 以两个栈处理括号和优先级 -> 拒绝非法标识、零分母与负价。 */
    static BigDecimal price(PackagingEntity row) {
        // 所有输入均为十进制值，公式不进入脚本引擎。
        var symbols = Map.of("Length", row.getLength(), "Wide", row.getWidth(), "High", row.getHeight(),
                "BasePrice", row.getBasePrice());
        // 一个表达式至多 255 个字符，处理时间和栈空间由输入上限约束。
        var text = row.getFormula().strip();
        var tokens = TOKEN.matcher(text);
        var values = new ArrayDeque<BigDecimal>();
        var operators = new ArrayDeque<String>();
        // 每个值前必须有运算符、左括号或行首。
        boolean expectValue = true;
        int consumed = 0;
        while (tokens.find()) {
            // 只消费连续匹配的字符，右侧多余文本在末尾拒绝。
            consumed = tokens.end();
            var token = tokens.group(1);
            if (expectValue) {
                // 只允许已登记变量与数值，不接受隐式乘号。
                if ("(".equals(token)) operators.push(token);
                else {
                    var key = token.replace("【", "").replace("】", "");
                    check(symbols.containsKey(key) || Character.isDigit(key.charAt(0)), "箱价公式缺少数值或变量");
                    values.push(symbols.containsKey(key) ? symbols.get(key) : new BigDecimal(key));
                    expectValue = false;
                }
            } else if (")".equals(token)) {
                // 右括号完成最近一对括号内的运算。
                while (!operators.isEmpty() && !"(".equals(operators.peek())) reduce(values, operators.pop());
                check(!operators.isEmpty(), "箱价公式括号不匹配");
                operators.pop();
            } else {
                // 同级运算由左至右，乘除优先于加减。
                check(token.length() == 1 && "+-*/".contains(token), "箱价公式缺少运算符");
                while (!operators.isEmpty() && !"(".equals(operators.peek())
                        && ("+-".contains(token) || "*/".contains(operators.peek()))) reduce(values, operators.pop());
                operators.push(token);
                expectValue = true;
            }
        }
        // 不允许部分求值或额外指令。
        check(!expectValue && consumed == text.length(), "箱价公式包含非法字符或未完成");
        while (!operators.isEmpty()) reduce(values, operators.pop());
        // 单箱金额按十二位整数、六位小数限制，防止异常放大。
        var result = values.pop().setScale(PRICE_SCALE, RoundingMode.HALF_UP);
        check(result.signum() >= 0 && result.precision() <= 18, "箱价超出有效金额范围");
        return result;
    }

    /** 先取右操作数 -> 复核除数与括号 -> 用十进制精度返回本次运算结果。 */
    private static void reduce(Deque<BigDecimal> values, String op) {
        // 未闭合括号不能被当作算术操作。
        check(!"(".equals(op) && values.size() >= 2, "箱价公式括号不匹配");
        var right = values.pop();
        var left = values.pop();
        check(!"/".equals(op) || right.signum() != 0, "箱价公式除数不能为零");
        // 除法使用十进制 34 位有效数字，避免无限循环小数。
        values.push(switch (op) {
            case "+" -> left.add(right, MathContext.DECIMAL128);
            case "-" -> left.subtract(right, MathContext.DECIMAL128);
            case "*" -> left.multiply(right, MathContext.DECIMAL128);
            default -> left.divide(right, MathContext.DECIMAL128);
        });
    }

    /** 有客户的方案检查客户权限及启用状态 -> 写操作持有来源共享锁至提交。 */
    private void customer(Long id, boolean lock) {
        if (id == null) return;
        // 同步复核选择器来源，不按名称反查或回填。
        permit(sees("customerId"));
        var query = Wrappers.lambdaQuery(CustomerArchiveEntity.class).select(CustomerArchiveEntity::getId)
                .eq(CustomerArchiveEntity::getId, id)
                .eq(CustomerArchiveEntity::getStatus, CustomerStatusEnum.ENABLED.getValue());
        if (lock) query.last("FOR SHARE");
        check(customers.selectOne(query) != null, "客户不存在或已停用");
    }

    /** 先校验数量闭区间 -> 按旧端保存条件复核两个非负百分比。 */
    static void validateRange(PackagingEntity row) {
        // BaCustomerMlSetService.save 明确拒绝 upLimit 大于 lowLimit 的行。
        check(row.getQtyStart().compareTo(row.getQtyEnd()) <= 0, "起始数量不能超过截止数量");
        check(row.getUpLimit().compareTo(row.getLowLimit()) <= 0, "溢装率不能大于短装率");
    }

    /** 规范名称和公式 -> 核对数量、客户、供应商 -> 试算并校验公司自定义必填规则。 */
    private void validate(PackagingEntity row, PackagingEntity old) {
        // 名称唯一性由数据库兜底。
        row.setName(row.getName().strip());
        row.setFormula(row.getFormula().strip());
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        validateRange(row);
        customer(row.getCustomerId(), true);
        if (row.getSupplierId() != null) {
            // 共享表中只允许真实启用的供应商。
            permit(sees("supplierId"));
            check(suppliers.selectOne(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                    .select(PartnerArchiveEntity::getId)
                    .eq(PartnerArchiveEntity::getId, row.getSupplierId())
                    .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER_VALUE)
                    .eq(PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED)
                    .last("FOR SHARE")) != null, "供应商不存在或已停用");
        }
        // 不把未经试算的公式带入启用方案。
        price(row);
        design.validateRequired(RESOURCE, row, old);
    }


    /** 在当前事务锁定有效方案 -> 核对提交版本，过期则拒绝操作。 */
    private PackagingEntity lock(Long id, Integer version) {
        // 复制与修改都按锁定后的最新记录执行。
        var row = super.lambdaQuery().eq(PackagingEntity::getId, id).last("FOR UPDATE").one();
        check(row != null && version.equals(row.getVersion()), "方案已变更或被删除，请刷新");
        return row;
    }

    /** 新增先核对可见字段 -> 服务端写入停用状态 -> 记录动态值和审计。 */
    @Transactional(rollbackFor = Exception.class)
    public String create(PackagingAddDTO input) {
        // 自定义新增权限不允许绕过主资源查看权限。
        log.info("客户包装 - 新增, userId: {}", RequestUtil.getRequestUserId());
        var properties = new BeanWrapperImpl(input);
        for (var key : INPUT) {
            // 对表单中传入的业务值复核权限。
            if (properties.getPropertyValue(key) != null) permit(sees(key) && fields.canEdit(CREATE, key));
        }
        return insert(BeanUtil.copy(input, PackagingEntity.class), input.getExtensions(), input.getLines(), "新增包装方案");
    }

    /** 锁定复制来源 -> 检查每个被复制的字段和新客户 -> 重置身份、名称和状态后新增。 */
    @Transactional(rollbackFor = Exception.class)
    public String copy(PackagingUpdateDTO.Copy input) {
        // 读取最新原值，拒绝复制越权原值，避免跨客户泄漏。
        log.info("客户包装 - 复制, id: {}", input.id());
        var old = lock(input.id(), input.version());
        // 原客户被停用后不能借复制改为通用，历史记录仍能查询。
        customer(old.getCustomerId(), true);
        var source = new BeanWrapperImpl(old);
        for (var key : INPUT) {
            // 仅非空字段实际携带到新方案，客户改为通用也必须获授权。
            if (source.getPropertyValue(key) != null || "customerId".equals(key)) {
                permit(sees(key) && fields.canEdit(CREATE, key));
            }
        }
        // 旧端复制到已有方案只替换包装物，不覆盖箱规或客户。
        if (input.targetId() != null) {
            permit(allowed("sales:packaging:update"));
            check(!input.targetId().equals(input.id()) && input.targetVersion() != null, "请选择另一个目标并提供目标版本");
            var target = lock(input.targetId(), input.targetVersion());
            check(target.getDisabledFlag(), "目标方案必须先停用");
            permit(sees("lines") && fields.canEdit(RESOURCE, "lines"));
            validate(target, target);
            var copied = copiedLines(old, false);
            replaceParts(target, copied, false);
            var update = condition(target);
            update.set(true, PackagingEntity::getParts, target.getParts(), JSON_MAPPING);
            persist(target, update, "复制包装物到已有方案");
            return target.getId().toString();
        }
        // 通过新增 DTO 排除主键、版本和人员信息。
        var row = BeanUtil.copy(BeanUtil.copy(old, PackagingAddDTO.class), PackagingEntity.class);
        row.setName(input.name());
        row.setCustomerId(input.customerId());
        // 仅复制可见且有新增填写权的扩展字段。
        var values = views(List.of(old), true, false).getFirst().getExtensions();
        Map<String, List<String>> patch = new LinkedHashMap<>();
        if (values != null) values.forEach((key, value) -> {
            // 字段来源已由设计服务按查看权限裁剪。
            if (fields.canEdit(RESOURCE, key + "_new")) patch.put(key, value);
        });
        return insert(row, patch, copiedLines(old, true), "复制包装方案");
    }

    /** 强制停用 -> 检查来源和会话 -> 同事务插入方案、动态值并登记提交后审计。 */
    private String insert(PackagingEntity row, Map<String, List<String>> extensions, List<PackagingUpdateDTO.Line> lines, String operation) {
        // 首次建档一定是待启用状态。
        row.setDisabledFlag(true);
        row.setVersion(0);
        validate(row, null);
        // 动态行依赖真实主键与行键，插入前使用统一雪花机分配。
        row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.SALES_PACKAGING));
        row.setParts(List.of());
        if (lines != null && !lines.isEmpty()) {
            row.setId(ids.nextLongId());
            replaceParts(row, lines, true);
        }
        RequestUtil.verifyCurrentSession();
        try {
            // 同名并发创建仅允许一条成功。
            check(super.save(row), "包装方案创建失败");
        } catch (DuplicateKeyException ex) {
            // 不暴露数据库约束原文。
            throw duplicate();
        }
        // 扩展失败则整笔回滚。
        design.save(RESOURCE, row.getId(), extensions, true);
        audit(row, DataChangeLogActionEnum.INSERT, operation);
        return row.getId().toString();
    }

    /** 锁定停用记录 -> 合并有权修改的字段 -> 仅保存变化并同步推进版本。 */
    @Transactional(rollbackFor = Exception.class)
    public String update(PackagingUpdateDTO input) {
        // 启用方案不允许直接修改价量条件。
        log.info("客户包装 - 修改, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        check(old.getDisabledFlag(), "请先停用包装方案");
        // 原记录保留未提交与无权字段，主动清空通过显式 SET NULL 实现。
        var merged = fields.merge(BeanUtil.copy(old, PackagingUpdateDTO.class), input);
        // 即使提交空值解除绑定，仍须拥有原关联的来源权限。
        for (var key : List.of("customerId", "supplierId")) {
            if (fields.submitted(input, key)) permit(sees(key));
        }
        var row = BeanUtil.copy(merged, PackagingEntity.class);
        row.setDisabledFlag(true);
        validate(row, old);
        var patch = condition(old);
        // 只有显式提交明细才整体合并，避免旧客户端或权限裁剪清空。
        row.setParts(old.getParts());
        if (input.getLines() != null && replaceParts(row, input.getLines(), false)) {
            patch.set(true, PackagingEntity::getParts, row.getParts(), JSON_MAPPING);
        }
        patch.set(!Objects.equals(old.getName(), row.getName()), PackagingEntity::getName, row.getName());
        patch.set(!Objects.equals(old.getCustomerId(), row.getCustomerId()), PackagingEntity::getCustomerId, row.getCustomerId());
        patch.set(!Objects.equals(old.getSupplierId(), row.getSupplierId()), PackagingEntity::getSupplierId, row.getSupplierId());
        patch.set(!Objects.equals(old.getPackMethod(), row.getPackMethod()), PackagingEntity::getPackMethod, row.getPackMethod());
        patch.set(old.getQtyStart().compareTo(row.getQtyStart()) != 0, PackagingEntity::getQtyStart, row.getQtyStart());
        patch.set(old.getQtyEnd().compareTo(row.getQtyEnd()) != 0, PackagingEntity::getQtyEnd, row.getQtyEnd());
        patch.set(old.getLowLimit().compareTo(row.getLowLimit()) != 0, PackagingEntity::getLowLimit, row.getLowLimit());
        patch.set(old.getUpLimit().compareTo(row.getUpLimit()) != 0, PackagingEntity::getUpLimit, row.getUpLimit());
        patch.set(!Objects.equals(old.getCapacity(), row.getCapacity()), PackagingEntity::getCapacity, row.getCapacity());
        patch.set(!Objects.equals(old.getBoxType(), row.getBoxType()), PackagingEntity::getBoxType, row.getBoxType());
        patch.set(!Objects.equals(old.getUnit(), row.getUnit()), PackagingEntity::getUnit, row.getUnit());
        patch.set(old.getLength().compareTo(row.getLength()) != 0, PackagingEntity::getLength, row.getLength());
        patch.set(old.getWidth().compareTo(row.getWidth()) != 0, PackagingEntity::getWidth, row.getWidth());
        patch.set(old.getHeight().compareTo(row.getHeight()) != 0, PackagingEntity::getHeight, row.getHeight());
        patch.set(old.getBasePrice().compareTo(row.getBasePrice()) != 0, PackagingEntity::getBasePrice, row.getBasePrice());
        patch.set(!Objects.equals(old.getFormula(), row.getFormula()), PackagingEntity::getFormula, row.getFormula());
        patch.set(!Objects.equals(old.getRemark(), row.getRemark()), PackagingEntity::getRemark, row.getRemark());
        // 无变化不更新主记录时间和版本。
        RequestUtil.verifyCurrentSession();
        boolean changed = design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (changed || StringUtils.isNotBlank(patch.getSqlSet())) persist(old, patch, "修改包装方案");
        return old.getId().toString();
    }

    /** 复核单独启停权 -> 启用时重验依赖，停用不受来源停用影响 -> 带原状态更新。 */
    @Transactional(rollbackFor = Exception.class)
    public String changeStatus(PackagingUpdateDTO.Status input) {
        // 重复提交相同目标不产生额外审计或版本。
        log.info("客户包装 - 启停, id: {}", input.id());
        fields.requireEdit(RESOURCE, "disabledFlag");
        var old = lock(input.id(), input.version());
        if (!old.getDisabledFlag().equals(input.disabledFlag())) {
            // 启用前按当前来源复核。
            if (!input.disabledFlag()) {
                validate(old, old);
                verifyParts(old.getParts(), true);
            }
            persist(old, condition(old).set(PackagingEntity::getDisabledFlag, input.disabledFlag()),
                    input.disabledFlag() ? "停用包装方案" : "启用包装方案");
            // 历史与启用同一事务，任一失败不保留已启用状态。
            if (!input.disabledFlag()) {
                var history = new PackagingSnapshotEntity();
                var content = super.getById(input.id());
                history.setPackagingId(input.id());
                history.setSchemeVersion(content.getVersion());
                // 公共时间由历史记录自己承载，不依赖 JSON 的日期序列化配置。
                content.setCreateTime(null);
                content.setUpdateTime(null);
                content.setCreateBy(null);
                content.setUpdateBy(null);
                history.setContent(content);
                check(snapshots.insert(history) == 1, "保存启用历史失败");
                // 没有包装物的箱价方案也需要留存当次主表动态值。
                design.saveHeaderSnapshot(RESOURCE, content.getId(), history.getId());
                if (!content.getParts().isEmpty()) {
                    // 以原行键拷贝已有动态值，不接受启用请求中夹带的明细修改。
                    var keys = content.getParts().stream().map(Part::getId).toList();
                    var lines = BeanUtil.copyList(content.getParts(), PackagingUpdateDTO.Line.class);
                    design.saveRowSnapshot(RESOURCE, content.getId(), history.getId(), "lines", lines, keys, keys);
                }
            }
        }
        return input.id().toString();
    }

    /** 仅停用方案可逻辑删除 -> 条件中保留状态和版本 -> 成功后投递审计。 */
    @Transactional(rollbackFor = Exception.class)
    public String delete(PackagingUpdateDTO.Key input) {
        // 锁定同一条记录，避免与启用并发。
        log.info("客户包装 - 删除, id: {}", input.id());
        permit(sees("disabledFlag"));
        var old = lock(input.id(), input.version());
        check(old.getDisabledFlag(), "请先停用包装方案");
        check(old.getParts().isEmpty(), "请先移除包装物明细");
        check(!snapshots.exists(Wrappers.lambdaQuery(PackagingSnapshotEntity.class)
                .eq(PackagingSnapshotEntity::getPackagingId, old.getId())), "已有启用记录，请保留停用方案以供追溯");
        RequestUtil.verifyCurrentSession();
        check(super.remove(Wrappers.lambdaQuery(PackagingEntity.class).eq(PackagingEntity::getId, input.id())
                .eq(PackagingEntity::getVersion, input.version()).eq(PackagingEntity::getDisabledFlag, true)), "删除失败，请刷新");
        audit(old, DataChangeLogActionEnum.DELETE, "删除包装方案");
        return input.id().toString();
    }

    /** 固定目标和原启停状态 -> 并发版本交由实体乐观锁维护。 */
    private LambdaUpdateWrapper<PackagingEntity> condition(PackagingEntity old) {
        // 不能从客户端接收状态前置条件。
        return Wrappers.lambdaUpdate(PackagingEntity.class).eq(PackagingEntity::getId, old.getId())
                .eq(PackagingEntity::getDisabledFlag, old.getDisabledFlag());
    }

    /** 绑定乐观锁 -> 复核会话、写入 -> 只在成功时记录新版本。 */
    private void persist(PackagingEntity old, LambdaUpdateWrapper<PackagingEntity> patch, String operation) {
        // @Version 在实体参数上生效。
        var entity = new PackagingEntity();
        entity.setId(old.getId());
        entity.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            // 行数异常时同步回滚动态字段。
            check(super.update(entity, patch), "方案已变更，请刷新");
        } catch (DuplicateKeyException ex) {
            throw duplicate();
        }
        // 此时新版本已由插件回写。
        audit(entity, DataChangeLogActionEnum.UPDATE, operation);
    }

    /** 唯一约束冲突 -> 返回固定提示，隐藏其他方案详情。 */
    private BusinessException duplicate() {
        // 只记录业务归属。
        log.error("客户包装 - 名称重复, module: {}", RESOURCE);
        return new BusinessException(UserErrorCode.PARAM_ERROR, "该客户或通用范围内已有同名方案");
    }

    /** 按实际调用来源冻结操作与版本 -> 仅事务提交后发布，不含客户、公式或金额明文。 */
    private void audit(PackagingEntity row, DataChangeLogActionEnum action, String operation) {
        // 所有写入均由网页或受控开放接口进入。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var version = row.getVersion();
        var change = AuditFieldChange.builder().field("version").label("方案版本")
                .before(action == DataChangeLogActionEnum.INSERT ? null :
                        Integer.toString(action == DataChangeLogActionEnum.UPDATE ? version - 1 : version))
                .after(action == DataChangeLogActionEnum.DELETE ? null : version.toString()).build();
        // 事件不携带完整业务对象。
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), row.getId(),
                DataChangeLogBusinessTypeEnum.SALES_PACKAGING.getValue(), action.getValue(), source.getValue(),
                null, operation, null, null, null, null, operation, List.of(change));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 提交成功 -> 统一队列落库。 */
            @Override
            public void afterCommit() {
                // 共享审计发布器。
                publisher.publish(event);
            }
        });
    }

    /**
     * 登记客户包装方案的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.salesPackaging);
    }

    /**
     * 验证客户包装方案主键所属的可见记录。
     * 执行流程：检查当前方案入口 -> 空请求只校验授权 -> 有键时批查未删除的主档，不从历史版本补值。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 方案主档共享，历史快照属于独立授权及键空间。
        permit(module == PageModule.salesPackaging && allowed(module.queryPermission()));
        if (ids.isEmpty()) return List.of();
        // 沿用详情的逻辑删除规则，不查询快照、客户、供应商或用料。
        return super.list(Wrappers.lambdaQuery(PackagingEntity.class)
                        .select(PackagingEntity::getId).in(PackagingEntity::getId, ids))
                .stream().map(PackagingEntity::getId).toList();
    }
}
