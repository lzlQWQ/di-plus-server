package com.diluxue.diplus.boot.module.business.product.priceratio.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.product.priceratio.dao.ProductPriceRatioDao;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioAddDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.query.ProductPriceRatioQueryDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductPriceRatioEntity;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioVO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.Map;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.product.category.service.ProductCategoryService;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.query.ProductCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.dao.ProductDispatchChargeDao;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductDispatchChargeEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;

/**
 * 价格系数授权查询与版本化维护。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductPriceRatioService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "productPriceRatio";
    private final ProductPriceRatioDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final ProductSkuService skus;
    private final ProductItemService items;
    private final BizNoUtil numbers;
    private final ProductCategoryService categories;
    private final BasicWarehouseService warehouses;
    private final ProductDispatchChargeDao charges;
    private final TransportService transport;

    /** 业务拒绝统一回滚，不回显权限外的来源资料。 */
    private static void check(boolean ok, String reason) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 来源与目标的所有参与字段必须可见。 */
    private void view(String resource, String... keys) {
        for (var key : keys) {
            if (!fields.canView(resource, key)) throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少计价或翻译所需的字段查看权");
        }
    }

    /** 分页与导出共享范围和筛选；关联名称按当前可见来源批量回填。 */
    private LambdaQueryWrapper<ProductPriceRatioEntity> conditions(ProductPriceRatioQueryDTO query, Map<Long, String> stores, Map<Long, String> types) {
        // 禁止请求自定义排序，表头排序已由静态映射处理。
        query.setSortItemList(null);
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        // 先应用两种来源的交集，再做计数和分页。
        references(stores, types);
        if (stores.isEmpty() || types.isEmpty()) wrapper.isNull(ProductPriceRatioEntity::getId);
        else wrapper.in(ProductPriceRatioEntity::getWarehouseId, stores.keySet())
                .in(ProductPriceRatioEntity::getCategoryId, types.keySet());
        return wrapper;
    }

    /** 校验页码与筛选权限，返回同一条件的记录和总数。 */
    public PageResult<ProductPriceRatioVO> queryPage(ProductPriceRatioQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查页码和页大小");
        // 避免逐行查询关联资料。
        var stores = new HashMap<Long, String>();
        var types = new HashMap<Long, String>();
        var filter = conditions(query, stores, types);
        Page<ProductPriceRatioEntity> page = dao.selectPage(PageUtil.convert2PageQuery(query), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), stores, types, false));
    }

    /** 与列表采用相同授权边界，详情额外允许管理员查看审计身份。 */
    public ProductPriceRatioVO queryDetail(Long id) {
        var stores = new HashMap<Long, String>();
        var types = new HashMap<Long, String>();
        var filter = conditions(new ProductPriceRatioQueryDTO(), stores, types);
        var row = dao.selectOne(filter.eq(ProductPriceRatioEntity::getId, id));
        check(row != null, "参数不存在或无权读取");
        return views(List.of(row), stores, types, true).getFirst();
    }

    /** 审计姓名和动态字段按本页主键批量装配。 */
    private List<ProductPriceRatioVO> views(List<ProductPriceRatioEntity> rows, Map<Long, String> stores, Map<Long, String> types, boolean detail) {
        var result = BeanUtil.copyList(rows, ProductPriceRatioVO.class);
        for (var row : result) {
            row.setWarehouseName(stores.get(row.getWarehouseId()));
            row.setCategoryName(types.get(row.getCategoryId()));
        }
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 导出全部命中行，沿用旧端单次上限，超限不截断。 */
    public ProductPriceRatioExcelVO.Sheet exportRows(ProductPriceRatioQueryDTO query) {
        var stores = new HashMap<Long, String>();
        var types = new HashMap<Long, String>();
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(query, stores, types));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        var values = views(source, stores, types, false);
        var rows = values.stream().map(v -> {
            // 只输出授权的可读文本，不导出人员主键。
            var result = new ProductPriceRatioExcelVO();
            result.setCode(v.getCode());
            result.setLink(v.getLink());
            result.setNoticeType(v.getNoticeType());
            result.setOrderType(v.getOrderType());
            result.setDispatchType(v.getDispatchType());
            result.setWarehouseName(v.getWarehouseName());
            result.setCategoryName(v.getCategoryName());
            result.setMultiple(Objects.toString(v.getMultiple(), null));
            result.setMinQty(Objects.toString(v.getMinQty(), null));
            result.setMaxQty(Objects.toString(v.getMaxQty(), null));
            result.setEffectiveDate(Objects.toString(v.getEffectiveDate(), null));
            result.setSpecialType(List.of("普通", "时间", "分类", "零值").get(v.getSpecialType()));
            result.setState(List.of("待启用", "启用", "停用").get(v.getState()));
            result.setCreateTime(Objects.toString(v.getCreateTime(), null));
            result.setUpdateTime(Objects.toString(v.getUpdateTime(), null));
            result.setCreateByName(v.getCreateByName());
            result.setUpdateByName(v.getUpdateByName());
            return result;
        }).toList();
        return new ProductPriceRatioExcelVO.Sheet(rows, dynamicColumns(design.schema(RESOURCE), values));
    }

    /** 只追加启用、授权且在公司列表展示的列，字典及人员按显示名导出。 */
    static List<ExcelUtil.DynamicColumn> dynamicColumns(PageDesignService.Schema schema, List<ProductPriceRatioVO> values) {
        return PageWorkbook.reportColumns(schema).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
    }

    /** 去除编码和文本两端空白，避免空格绕过业务键校验。 */
    private void normalize(ProductPriceRatioEntity row) {
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setLink(StringUtils.stripToNull(row.getLink()));
        row.setNoticeType(StringUtils.stripToNull(row.getNoticeType()));
        row.setOrderType(StringUtils.stripToNull(row.getOrderType()));
        row.setDispatchType(StringUtils.stripToNull(row.getDispatchType()));
        check(row.getMinQty().compareTo(row.getMaxQty()) < 0, "数量下限必须小于上限");
        interval(row);
    }

    /** 新增和动态列在同一事务，业务键冲突由数据库最终拒绝。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增价格系数")
    public String create(ProductPriceRatioAddDTO input) {
        log.info("价格系数新增，操作人 {}", RequestUtil.getRequestUserId());
        // 必填列与可选列分别校验新增填写和原字段查看权。
        var row = BeanUtil.copy(input, ProductPriceRatioEntity.class);
        if (input.getCode() != null) view(RESOURCE, "code");
        if (input.getLink() != null) view(RESOURCE, "link");
        if (input.getNoticeType() != null) view(RESOURCE, "noticeType");
        if (input.getOrderType() != null) view(RESOURCE, "orderType");
        view(RESOURCE, "dispatchType");
        view(RESOURCE, "warehouseId");
        view(RESOURCE, "categoryId");
        view(RESOURCE, "multiple");
        view(RESOURCE, "minQty");
        view(RESOURCE, "maxQty");
        view(RESOURCE, "effectiveDate");
        view(RESOURCE, "specialType");
        normalize(row);
        row.setAutoCode(row.getCode() == null);
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_PRICE_RATIO));
        row.setState(0);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.insert(row) == 1, "保存记录失败");
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "编码已存在");
        }
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId().toString();
    }

    /** 主键行锁与版本检查保证旧请求不能覆盖新记录。 */
    private ProductPriceRatioEntity lock(Long id, Integer version) {
        // 包括修改和删除在内，状态受限时不允许借动作判断原值。
        view(RESOURCE, "state");
        var row = dao.selectOne(Wrappers.lambdaQuery(ProductPriceRatioEntity.class).eq(ProductPriceRatioEntity::getId, id).last("FOR UPDATE"));
        check(row != null && row.getVersion().equals(version), "参数已变更或不可访问，请刷新");
        accessible(row);
        unused(id);
        return row;
    }

    /** 仅写当前授权且实际变化的字段，动态值变化也推进版本。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改价格系数")
    public void update(ProductPriceRatioUpdateDTO input) {
        log.info("价格系数修改，主键 {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        check(old.getState() != 1, "启用中的系数请先停用");
        var merged = fields.merge(BeanUtil.copy(old, ProductPriceRatioUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, ProductPriceRatioEntity.class);
        normalize(row);
        check(row.getCode() != null, "编码不可清空");
        var patch = Wrappers.lambdaUpdate(ProductPriceRatioEntity.class).eq(ProductPriceRatioEntity::getId, old.getId())
                .eq(ProductPriceRatioEntity::getVersion, old.getVersion());
        if (!Objects.equals(old.getCode(), row.getCode())) {
            patch.set(ProductPriceRatioEntity::getCode, row.getCode()).set(ProductPriceRatioEntity::getAutoCode, false);
        }
        patch.set(!Objects.equals(old.getLink(), row.getLink()), ProductPriceRatioEntity::getLink, row.getLink());
        patch.set(!Objects.equals(old.getNoticeType(), row.getNoticeType()), ProductPriceRatioEntity::getNoticeType, row.getNoticeType());
        patch.set(!Objects.equals(old.getOrderType(), row.getOrderType()), ProductPriceRatioEntity::getOrderType, row.getOrderType());
        patch.set(!Objects.equals(old.getDispatchType(), row.getDispatchType()), ProductPriceRatioEntity::getDispatchType, row.getDispatchType());
        patch.set(!Objects.equals(old.getWarehouseId(), row.getWarehouseId()), ProductPriceRatioEntity::getWarehouseId, row.getWarehouseId());
        patch.set(!Objects.equals(old.getCategoryId(), row.getCategoryId()), ProductPriceRatioEntity::getCategoryId, row.getCategoryId());
        patch.set(!Objects.equals(old.getMultiple(), row.getMultiple()), ProductPriceRatioEntity::getMultiple, row.getMultiple());
        patch.set(!Objects.equals(old.getMinQty(), row.getMinQty()), ProductPriceRatioEntity::getMinQty, row.getMinQty());
        patch.set(!Objects.equals(old.getMaxQty(), row.getMaxQty()), ProductPriceRatioEntity::getMaxQty, row.getMaxQty());
        patch.set(!Objects.equals(old.getEffectiveDate(), row.getEffectiveDate()), ProductPriceRatioEntity::getEffectiveDate, row.getEffectiveDate());
        patch.set(!Objects.equals(old.getSpecialType(), row.getSpecialType()), ProductPriceRatioEntity::getSpecialType, row.getSpecialType());
        // 动态值失败回滚整次编辑。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        patch.set(ProductPriceRatioEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new ProductPriceRatioEntity(), patch) == 1, "参数已变更，请刷新");
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "编码已存在");
        }
    }

    /** 删除已校验的单一版本，保留历史记录。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除价格系数")
    public void delete(ProductPriceRatioUpdateDTO.Action input) {
        var old = lock(input.getId(), input.getVersion());
        check(old.getState() != 1, "启用中的系数请先停用");
        RequestUtil.verifyCurrentSession();
        check(dao.update(new ProductPriceRatioEntity(), Wrappers.lambdaUpdate(ProductPriceRatioEntity.class)
                .eq(ProductPriceRatioEntity::getId, old.getId()).eq(ProductPriceRatioEntity::getVersion, old.getVersion())
                .set(ProductPriceRatioEntity::getDeleted, true).set(ProductPriceRatioEntity::getVersion, old.getVersion() + 1)) == 1, "删除失败，请刷新");
    }

    /**
     * 执行流程：对开放应用依次复核仓库和分类来源路由 -> 按最终白名单核验两项来源名称。
     *
     * @throws BusinessException 来源字段或相关业务接口缺少授权
     */
    private void requireReferenceAccess() {
        // 即使只查显示列，也不能从应用单独开放的其他入口推导权限。
        RequestUtil.requireOpenRoute("GET /openapi/basic/warehouse/tree");
        RequestUtil.requireOpenRoute("GET /openapi/product/category/list");
        // 任一路径都可限制另一资源。按最终交集判断，禁止沿用先前可见的仓库或分类名。
        view("basicWarehouse", "name");
        view("productCategory", "name");
    }

    /** 批量获取本次授权的仓库和分类名称，不以提交的名称作为数据来源。 */
    private void references(Map<Long, String> stores, Map<Long, String> types) {
        // 先校验原始双来源字段权和应用路由，随后按真实可见集合取交集。
        requireReferenceAccess();
        // 仓库档案将只读权限逐仓应用，不沿父级继承。
        warehouses.queryTree(new BasicWarehouseQueryDTO()).forEach(x -> stores.put(x.getId(), x.getName()));
        categories.queryList(new ProductCategoryQueryDTO()).forEach(x -> types.put(x.getId(), x.getName()));
    }

    /** 保存和状态变化都按原始来源重新检查。 */
    private void accessible(ProductPriceRatioEntity row) {
        var stores = new HashMap<Long, String>();
        var types = new HashMap<Long, String>();
        references(stores, types);
        check(stores.containsKey(row.getWarehouseId()) && types.containsKey(row.getCategoryId()), "仓库或款号分类不可用");
    }

    /** 相同匹配维度区间不重叠，相邻边界允许相等。 */
    private void interval(ProductPriceRatioEntity row) {
        accessible(row);
        check(dao.lockWarehouse(row.getWarehouseId()) != null, "仓库已停用或移除");
        // 锁定后做当前读，避免等待并发提交前的旧视图。
        var conflicts = dao.selectList(Wrappers.lambdaQuery(ProductPriceRatioEntity.class)
                .eq(ProductPriceRatioEntity::getWarehouseId, row.getWarehouseId())
                .eq(ProductPriceRatioEntity::getCategoryId, row.getCategoryId())
                .eq(ProductPriceRatioEntity::getDispatchType, row.getDispatchType())
                .ne(row.getId() != null, ProductPriceRatioEntity::getId, row.getId())
                .lt(ProductPriceRatioEntity::getMinQty, row.getMaxQty())
                .gt(ProductPriceRatioEntity::getMaxQty, row.getMinQty()).last("FOR UPDATE"));
        check(conflicts.isEmpty(), "同仓库、款号分类和派工类型下的数量区间不允许重叠");
    }

    /** 已确认计价的规则不可变更。 */
    private void unused(Long id) {
        check(charges.selectList(Wrappers.lambdaQuery(ProductDispatchChargeEntity.class)
                .eq(ProductDispatchChargeEntity::getRatioId, id).last("LIMIT 1 FOR UPDATE")).isEmpty(), "已用于派工计价，请先撤销计价");
    }

    /** 独立授权的激活操作。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启用价格系数")
    public void enable(ProductPriceRatioUpdateDTO.Action input) {
        status(input, 1);
    }

    /** 独立授权的停用操作。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "停用价格系数")
    public void disable(ProductPriceRatioUpdateDTO.Action input) {
        status(input, 2);
    }

    /** 同时比较版本和状态，禁止通过普通编辑绕过状态动作。 */
    private void status(ProductPriceRatioUpdateDTO.Action input, int target) {
        var row = lock(input.getId(), input.getVersion());
        check(target == 1 ? row.getState() == 0 || row.getState() == 2 : row.getState() == 1, "当前状态不允许该操作");
        if (target == 1) interval(row);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new ProductPriceRatioEntity(), Wrappers.lambdaUpdate(ProductPriceRatioEntity.class)
                .eq(ProductPriceRatioEntity::getId, row.getId()).eq(ProductPriceRatioEntity::getVersion, row.getVersion())
                .eq(ProductPriceRatioEntity::getState, row.getState()).set(ProductPriceRatioEntity::getState, target)
                .set(ProductPriceRatioEntity::getVersion, row.getVersion() + 1)) == 1, "状态已变化，请刷新");
    }

    /** 试算只使用当前规格的已审核出货价。 */
    public ProductPriceRatioVO.Result quote(ProductPriceRatioQueryDTO.Lookup input) {
        var row = calculate(input, false);
        return new ProductPriceRatioVO.Result(row.getBasePrice(), row.getMultiple(), row.getAdjustPrice(), row.getAmount());
    }

    /** 价格、款号、系数三个来源同时校验，避免通过试算反推隐藏的价格。 */
    private void priceAccess() {
        view(RESOURCE,"multiple","state","warehouseId","categoryId","dispatchType","effectiveDate","minQty","maxQty",
                "basePrice","adjustPrice","amount","quantity","skuId");
        view("productPrice","itemId","outPrice","priceApprovedFlag","disabledFlag","effectiveFrom","effectiveTo");
        view("productItem","code","categoryId","disabledFlag");
        RequestUtil.requireOpenRoute("GET /openapi/product/price/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
    }

    /** 计算时重新匹配，正式计价另锁规格和规则，客户端不得回传价格。 */
    private ProductDispatchChargeEntity calculate(ProductPriceRatioQueryDTO.Lookup input, boolean persist) {
        priceAccess();
        // 审核及期间由服务端按业务时区判定。
        var date = LocalDate.now(DateUtil.ZONE_ID);
        var sku = skus.queryPrice(input.getSkuId());
        check(input.getSkuVersion().equals(sku.getVersion()) && sku.getItemId() != null && sku.getOutPrice() != null
                && Boolean.TRUE.equals(sku.getPriceApprovedFlag()) && Boolean.FALSE.equals(sku.getDisabledFlag())
                && (sku.getEffectiveFrom() == null || !date.isBefore(sku.getEffectiveFrom()))
                && (sku.getEffectiveTo() == null || !date.isAfter(sku.getEffectiveTo())), "规格价已变化、未审核或不在有效期内");
        var item = items.queryDetail(sku.getItemId(), null);
        check(Boolean.FALSE.equals(item.getDisabledFlag()) && item.getCategoryId() != null, "款号不可用或尚未设置分类");
        if (persist) check(Objects.equals(dao.lockSku(sku.getId()), sku.getVersion()), "规格价已更新，请重新试算");
        // 旧端匹配约定为下开上闭，按派工类型、仓库和当前款号分类匹配。
        var rules = dao.selectList(Wrappers.lambdaQuery(ProductPriceRatioEntity.class)
                .eq(ProductPriceRatioEntity::getWarehouseId, input.getWarehouseId())
                .eq(ProductPriceRatioEntity::getCategoryId, item.getCategoryId())
                .eq(ProductPriceRatioEntity::getDispatchType, input.getDispatchType().strip())
                .eq(ProductPriceRatioEntity::getState, 1).le(ProductPriceRatioEntity::getEffectiveDate, date)
                .lt(ProductPriceRatioEntity::getMinQty, input.getQuantity())
                .ge(ProductPriceRatioEntity::getMaxQty, input.getQuantity()).last(persist, "FOR UPDATE"));
        check(rules.size() == 1, "未匹配唯一有效的价格系数");
        var rule = rules.getFirst();
        accessible(rule);
        check(warehouses.queryTree(warehouseSelection()).stream().anyMatch(x -> x.getId().equals(rule.getWarehouseId())), "请选择启用的车间仓库");
        // 保留原值与全精度计算结果，历史查询不按新价重算。
        var row = new ProductDispatchChargeEntity();
        row.setRatioId(rule.getId());
        row.setSkuId(sku.getId());
        row.setSkuVersion(sku.getVersion());
        row.setQuantity(input.getQuantity());
        row.setBasePrice(sku.getOutPrice());
        row.setMultiple(rule.getMultiple());
        row.setAdjustPrice(adjusted(row.getBasePrice(), row.getMultiple()));
        row.setAmount(row.getAdjustPrice().multiply(row.getQuantity()));
        return row;
    }

    /** 营业库排除根节点及停用仓。 */
    private BasicWarehouseQueryDTO warehouseSelection() {
        var q = new BasicWarehouseQueryDTO();
        q.setPurpose("material");
        return q;
    }

    /** 旧衣智派工按基价加上基价乘以系数计价。 */
    static BigDecimal adjusted(BigDecimal base, BigDecimal multiple) {
        return base.multiply(BigDecimal.ONE.add(multiple));
    }

    /** 派工单撤回或作废前，须先解开实际计价。 */
    public void guardDispatch(Long dispatchId) {
        check(charges.selectList(Wrappers.lambdaQuery(ProductDispatchChargeEntity.class)
                .eq(ProductDispatchChargeEntity::getDispatchId, dispatchId).last("FOR UPDATE")).isEmpty(), "请先撤销派工计价");
    }

    /** 查询时复核历史来源和字段，派工单范围由原模块限定。 */
    public ProductPriceRatioVO.Charge queryCharge(ProductPriceRatioQueryDTO.Dispatch input) {
        priceAccess();
        view(RESOURCE, "dispatchId");
        RequestUtil.requireOpenRoute("GET /openapi/stock/transport/{id}");
        var doc = transport.detail(input.dispatchId(), false).fields();
        check("DISPATCH".equals(doc.get("kind")) && doc.get("number") != null, "无权读取派工单");
        var stored = charges.selectOne(Wrappers.lambdaQuery(ProductDispatchChargeEntity.class)
                .eq(ProductDispatchChargeEntity::getDispatchId, input.dispatchId()));
        if (stored == null) return null;
        queryDetail(stored.getRatioId());
        skus.queryPrice(stored.getSkuId());
        return BeanUtil.copy(stored, ProductPriceRatioVO.Charge.class);
    }

    /** 锁定派工单，按当前授权重新计价并写入唯一关联。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_DISPATCH_CHARGE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "确认派工计价")
    public String charge(ProductPriceRatioQueryDTO.Charge input) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/transport/{id}");
        view(RESOURCE, "dispatchId");
        for (var key : List.of("dispatchId","quantity","skuId")) fields.requireEdit(RESOURCE + "Create", key);
        transport.lockDispatch(input.dispatchId());
        guardDispatch(input.dispatchId());
        var row = calculate(input.lookup(), true);
        row.setDispatchId(input.dispatchId());
        RequestUtil.verifyCurrentSession();
        check(charges.insert(row) == 1, "未能确认计价");
        return row.getId().toString();
    }

    /** 撤销复核单据及当前计价标识，不允许旧请求撤销他人重新建立的计价。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_DISPATCH_CHARGE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id()", operation = "撤销派工计价")
    public void uncharge(ProductPriceRatioQueryDTO.Reversal input) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/transport/{id}");
        transport.lockDispatch(input.dispatchId());
        var row = queryCharge(new ProductPriceRatioQueryDTO.Dispatch(input.dispatchId()));
        check(row != null && row.getId().equals(input.id()), "计价记录已变更");
        RequestUtil.verifyCurrentSession();
        check(charges.deleteById(input.id()) == 1, "计价记录已变更");
    }

    /** 仅公开价格系数对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.productPriceRatio);
    }

    /**
     * 复核价格系数的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("价格系数 - 复核引用范围, size: {}", ids.size());
        // 原档查询同时依赖仓库和款号分类。即使仅查看字段目录也须有这些入口。
        if (module != PageModule.productPriceRatio || !StpAdminUtil.hasPermission("basic:warehouse:query")
                || !StpAdminUtil.hasPermission("product:category:query")) {
            log.error("价格系数 - 引用入口无权查看, module: {}", module);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (ids.isEmpty()) {
            // 空批次不加载仓库树或分类目录，仍复核关联字段及开放应用路由。
            requireReferenceAccess();
            return List.of();
        }
        // 与原详情共用仓库和款号分类两个范围，任一为空时原服务返回不可命中条件。
        var query = conditions(new ProductPriceRatioQueryDTO(), new HashMap<>(), new HashMap<>())
                .select(ProductPriceRatioEntity::getId).in(ProductPriceRatioEntity::getId, ids);
        // 仅批量读取有效的价格系数主键，不查询或返回计价数据。
        return dao.selectList(query).stream().map(ProductPriceRatioEntity::getId).toList();
    }
}
