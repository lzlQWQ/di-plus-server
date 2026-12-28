package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductPriceSourceEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductCustomerPriceEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductCustomerPriceService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 客户授权及等级价格独立于规格原价，所有写操作沿用款号、规格的父子锁序。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCustomerPriceServiceImpl implements ProductCustomerPriceService {

    /** 读模型和修改共用的字段资源。 */
    private static final String PRICE = "productCustomerPrice";

    /** 规格原价字段资源。 */
    private static final String ORIGINAL = "productPrice";

    /** 条码来源字段资源。 */
    private static final String BARCODE = "productBarcode";

    /** 款号主档字段资源。 */
    private static final String ITEM = "productItem";

    /** 与常规规格价格一致的同步导出上限。 */
    private static final int EXPORT_LIMIT = 10_000;

    private final ProductCustomerPriceDao prices;
    private final ProductItemDao items;
    private final DataScopeResolver scopes;
    private final FieldAccess fields;

    /**
     * 统一处理业务约束，提示中不含无权查看的记录内容。
     * @param condition 操作条件
     * @param message 失败提示
     * @throws BusinessException 条件不成立
     */
    private static void check(boolean condition, String message) {
        if (!condition) {
            // 业务失败交由统一异常处理器转成标准响应。
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /**
     * 核验全部必需字段。任一字段不可见即拒绝。
     * @param resource 所属资源
     * @param keys 需要查看的字段
     * @throws BusinessException 缺少字段权
     */
    private void require(String resource, String... keys) {
        // 输入条件与返回数据使用同一授权来源。
        for (String key : keys) {
            if (!fields.canView(resource, key)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用所选定价或关联字段");
            }
        }
    }

    /**
     * 核对客户及规格查询权，防止绕过控制器从其他模块调用。
     */
    private void authorize() {
        // 产品、价格、客户和授权价四项分别授权。
        StpAdminUtil.checkPermission("product:item:query");
        StpAdminUtil.checkPermission("product:price:query");
        StpAdminUtil.checkPermission(CustomerStatusEnum.PERM_QUERY);
        StpAdminUtil.checkPermission("product:customerPrice:query");
        require(ITEM, "skus");
    }

    /**
     * 校验可用于定价的最小规格身份。
     * @param resource 价格或条码来源
     */
    private void identity(String resource) {
        // 无权查看款、色、码时不可选择、操作具体组合。
        require(ITEM, "code", "colors", "sizes");
        require(resource, "itemId", "itemColorId", "itemSizeId");
        if (ORIGINAL.equals(resource)) {
            require(PRICE, "skuId", "itemId", "colorName", "sizeName");
        }
    }

    /**
     * 核验目标的来源权限，客户类型与客户本人独立。
     * @param customer 是否针对一个客户
     */
    private void target(boolean customer) {
        // 所有客户当前公司共享；姓名、价格类型仍受档案字段权控制。
        require(PRICE, customer ? "customerId" : "priceType");
        require(CustomerStatusEnum.RESOURCE_CUSTOMER, customer ? "name" : "priceType");
    }

    /**
     * 为所有规格定位操作生成不可由前端覆盖的范围约束。非空子款号必须可区分。
     * @param resource 价格或条码来源
     * @return 品牌授权及子款号是否可识别
     */
    private Visibility visibility(String resource) {
        // 价格入口要求三处子款号读权及条码查询权，库存扫码只取条码入口字段授权。
        boolean subItem = fields.canView(BARCODE, "subItemCode") && (BARCODE.equals(resource)
                || (fields.canView(PRICE, "subItemCode") && fields.canView(ORIGINAL, "subItemCode")
                && StpAdminUtil.hasPermission("product:barcode:query")));
        // 在 SQL 计数、候选查询、锁定及销售取价前统一应用。
        return new Visibility(brands(resource), subItem);
    }

    /**
     * 复核品牌独立来源。
     * @param resource 条码或规格原价
     * @return 无权时传空范围，仅能查无品牌的组合
     */
    private ResolvedDataScope brands(String resource) {
        // 品牌关联不能脱离原主档的操作、字段及范围授权。
        if (!fields.canView(resource, "itemBrandId") || !fields.canView(ITEM, "brands")
                || !fields.canView("productBrand", "name") || !StpAdminUtil.hasPermission("product:brand:query")
                || (ORIGINAL.equals(resource) && !fields.canView(PRICE, "brandName"))) {
            return null;
        }
        // 按品牌主档自身授权解析，不能以款号范围替代。
        return scopes.resolve(DataScopeTypeEnum.PRODUCT_BRAND);
    }

    /**
     * 检查规格条码来源。
     * @return 映射及条码来源均可见时为真
     */
    private boolean barcodeVisible() {
        // 规格价格页面的条码查看权不自动授予条码来源。
        return fields.canView(PRICE, "barcode") && fields.canView(ORIGINAL, "barcode")
                && fields.canView(BARCODE, "barcode") && StpAdminUtil.hasPermission("product:barcode:query");
    }

    /**
     * 核验筛选范围，禁止通过筛选和统计推测隐藏值。
     * @param query 已校验的查询输入
     * @param candidates 是否仅选择货品规格
     */
    private void prepare(ProductCustomerPriceQueryDTO query, boolean candidates) {
        // 查询、导出和候选复用授权，关闭旧排序参数。
        authorize();
        query.setSortItemList(null);
        PageUtil.validateHeaders(query);
        if (query.getBarcode() != null && !barcodeVisible()) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用条码筛选");
        }
        // 候选读取完整身份，列表的普通字段按实际条件复核。
        if (candidates) {
            identity(ORIGINAL);
            // 表头查排和来源选取的身份权限相同，款名、条码、品牌及子款号仍需各自的来源授权。
            if (query.getHeaderFilters() != null) {
                query.getHeaderFilters().forEach(filter -> checkSkuHeader(filter.getField()));
            }
            if (query.getHeaderSort() != null) checkSkuHeader(query.getHeaderSort().getField());
            return;
        }
        // 定价身份仅允许选择一种，拒绝未识别的分支。
        boolean customer = ProductPriceSourceEnum.CUSTOMER.equalsValue(query.getKind());
        check(customer || ProductPriceSourceEnum.TIER.equalsValue(query.getKind()), "请选择客户授权价或等级价");
        check(customer ? query.getPriceType() == null : query.getCustomerId() == null, "筛选目标与价格分类不符");
        target(customer);
        // 主列表与导出使用同一入口白名单及逐列授权，不跨客户和等级两种价格身份。
        if (query.getHeaderFilters() != null) {
            query.getHeaderFilters().forEach(filter -> checkPriceHeader(filter.getField(), customer));
        }
        if (query.getHeaderSort() != null) checkPriceHeader(query.getHeaderSort().getField(), customer);
        // 主档关联键及名称按来源字段分别复核。
        if (query.getSkuId() != null) require(PRICE, "skuId");
        if (query.getItemId() != null || query.getKeyword() != null) {
            require(PRICE, "itemId");
            require(ORIGINAL, "itemId");
            require(ITEM, "code");
        }
        if (query.getColorName() != null) {
            require(PRICE, "colorName");
            require(ORIGINAL, "itemColorId");
            require(ITEM, "colors");
        }
        if (query.getSizeName() != null) {
            require(PRICE, "sizeName");
            require(ORIGINAL, "itemSizeId");
            require(ITEM, "sizes");
        }
        // 生效日查询须同时能看见两端。
        if (query.getEffectiveDate() != null) require(PRICE, "effectiveFrom", "effectiveTo");
        if (query.getApprovedFlag() != null) require(PRICE, "approvedFlag");
    }

    /**
     * 复核页面查看权 -> 检查原价及档案来源 -> 未授权的筛选和排序均在分页前拒绝。
     * @param field 经白名单校验的候选列
     */
    private void checkSkuHeader(String field) {
        // 款号编码与款号主键共用权限，必备的款、色、码身份已由 identity 校验。
        require(PRICE, "itemCode".equals(field) ? "itemId" : field);
        switch (field) {
            case "itemName" -> {
                require(ORIGINAL, "itemName");
                require(ITEM, "name");
            }
            case "barcode" -> check(barcodeVisible(), "无权使用条码表头");
            case "subItemCode" -> check(visibility(ORIGINAL).subItem(), "无权使用子款号表头");
            case "brandName" -> check(brands(ORIGINAL) != null, "无权使用品牌表头");
            case "itemCode" -> {
                require(ORIGINAL, "itemId");
                require(ITEM, "code");
            }
            case "colorName" -> {
                require(ORIGINAL, "itemColorId");
                require(ITEM, "colors");
            }
            case "sizeName" -> {
                require(ORIGINAL, "itemSizeId");
                require(ITEM, "sizes");
            }
            default -> throw new BusinessException(UserErrorCode.NO_PERMISSION, "不可用的规格表头");
        }
    }

    /**
     * 按已授权的价格类型匹配目标 -> 校验价格自有列或规格共享来源。
     * @param field 经过白名单校验的表头字段
     * @param customer 是否客户授权价
     */
    private void checkPriceHeader(String field, boolean customer) {
        switch (field) {
            // 客户名称、等级字典的字段权已由 target 复核。
            case "customerName" -> check(customer, "等级价不能按客户查询");
            case "priceType" -> check(!customer, "客户授权价不能按等级查询");
            case "price", "approvedFlag", "effectiveFrom", "effectiveTo", "remark", "approveTime",
                    "createTime", "updateTime" -> require(PRICE, field);
            default -> checkSkuHeader(field);
        }
    }

    /**
     * 统一裁剪来源资料。最终输出和 Excel 另由字段管理执行页面授权。
     * @param rows 已按款号和品牌过滤的列表
     */
    private void protect(List<ProductCustomerPriceVO> rows) {
        // 批量确认，避免逐行解析来源操作权限。
        boolean code = fields.canView(ORIGINAL, "itemId") && fields.canView(ITEM, "code");
        // 款名独立授权。
        boolean name = fields.canView(ORIGINAL, "itemName") && fields.canView(ITEM, "name");
        // 款内颜色和尺码分别校验来源。
        boolean color = fields.canView(ORIGINAL, "itemColorId") && fields.canView(ITEM, "colors");
        boolean size = fields.canView(ORIGINAL, "itemSizeId") && fields.canView(ITEM, "sizes");
        // 不能区分子款的记录已在查询前剔除，条码另按其来源裁剪。
        boolean barcode = barcodeVisible();
        for (var row : rows) {
            // 显示名必须和关联键一起收敛。
            if (!code) {
                row.setItemId(null);
                row.setItemCode(null);
            }
            if (!name) row.setItemName(null);
            if (!color) row.setColorName(null);
            if (!size) row.setSizeName(null);
            if (!barcode) row.setBarcode(null);
        }
    }

    /** {@inheritDoc} */
    @Override
    public PageResult<ProductCustomerPriceVO> queryPrices(ProductCustomerPriceQueryDTO query, boolean candidates) {
        // 所有分页数据均先校验筛选，再裁剪展示。
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "分页参数必须为正数");
        prepare(query, candidates);
        // 禁用连接消除，保证品牌范围和客户状态也参与总数统计。
        Page<?> page = PageUtil.convert2PageQuery(query);
        page.setOptimizeJoinOfCountSql(false);
        // 本人关联只用于查询，不能由列表带入修改授权。
        var scope = scopes.read(DataScopeTypeEnum.PRODUCT_ITEM);
        // 只查候选时不关联价格及客户表。
        var rows = candidates ? prices.querySkus(page, query, scope, visibility(ORIGINAL), true)
                : prices.queryPrices(page, query, scope, visibility(ORIGINAL), null);
        protect(rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /** {@inheritDoc} */
    @Override
    public ProductCustomerPriceVO queryPrice(Long id) {
        // 与分页共用范围，不接受用户指定客户或候选条件。
        authorize();
        check(id != null && id > 0, "请指定价格记录");
        // 无权目标与不存在使用相同提示。
        var rows = prices.queryPrices(null, new ProductCustomerPriceQueryDTO(),
                scopes.read(DataScopeTypeEnum.PRODUCT_ITEM), visibility(ORIGINAL), id);
        check(rows.size() == 1, "价格记录不存在或不可见");
        target(rows.get(0).getCustomerId() != null);
        protect(rows);
        return rows.get(0);
    }

    /** {@inheritDoc} */
    @Override
    public List<ProductCustomerPriceExcelVO> exportPrices(ProductCustomerPriceQueryDTO query) {
        // 只导出当前有权查询的完整数据集，超过上限明确拒绝。
        StpAdminUtil.checkPermission("product:customerPrice:export");
        prepare(query, false);
        // 多查一行用于检测超限。
        var rows = prices.queryPrices(new Page<>(1, EXPORT_LIMIT + 1, false), query,
                scopes.read(DataScopeTypeEnum.PRODUCT_ITEM), visibility(ORIGINAL), null);
        check(rows.size() <= EXPORT_LIMIT, "导出最多一万行，请缩小筛选范围");
        protect(rows);
        // 导出模型单独注册，按显示字段映射授权。
        return rows.stream().map(row -> {
            // 布尔审核状态使用中文。
            var out = BeanUtil.copy(row, ProductCustomerPriceExcelVO.class);
            out.setApprovedFlag(Boolean.TRUE.equals(row.getApprovedFlag()) ? "已审核" : "未审核");
            return out;
        }).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<ProductCustomerPriceVO> queryOptions(String keyword) {
        // 搜索范围仅为客户名称，避免通过隐藏编码间接筛选。
        authorize();
        target(true);
        check(keyword == null || keyword.length() <= 160, "客户关键字过长");
        return prices.queryCustomers(keyword);
    }

    /** {@inheritDoc} */
    @Override
    public ProductCustomerPriceVO queryQuote(Long skuId, Integer skuVersion, Long customerId, LocalDate date) {
        // 不以条码、款名或同色同码猜测客户和规格。
        authorize();
        StpAdminUtil.checkPermission("product:customerPrice:quote");
        check(skuId != null && skuId > 0 && skuVersion != null && skuVersion >= 0 && customerId != null && customerId > 0 && date != null,
                "请明确选择货品规格、客户和业务日期");
        identity(ORIGINAL);
        target(true);
        target(false);
        require(PRICE, "source", "price", "effectiveFrom", "effectiveTo", "approvedFlag");
        // 单次读取，避免并发撤审时组合出不一致的来源及金额。
        var result = prices.queryQuote(skuId, customerId, date, scopes.read(DataScopeTypeEnum.PRODUCT_ITEM),
                visibility(ORIGINAL));
        check(result != null, "未找到有权使用且在指定日期生效的已审价格");
        // 版本与价格由同一条 SQL 读取，避免选择后规格被换配。
        check(skuVersion.equals(result.getSkuVersion()), "货品规格已变化，请重新选择规格");
        if (ProductPriceSourceEnum.REGULAR.equalsValue(result.getSource())) {
            // 常规价回退必须具备原价及其状态、期间查看权。
            require(ORIGINAL, "outPrice", "priceApprovedFlag", "effectiveFrom", "effectiveTo");
        }
        return result;
    }

    /** {@inheritDoc} */
    @Override
    public List<ProductCustomerPriceVO> queryBarcode(String barcode) {
        // 扫码仅定位规格，价格或其他客户资料均不参与。
        StpAdminUtil.checkPermission("product:item:query");
        StpAdminUtil.checkPermission("product:barcode:query");
        require(ITEM, "skus");
        identity(BARCODE);
        require(BARCODE, "barcode", "barcodeApprovedFlag", "disabledFlag");
        check(barcode != null && !barcode.isBlank() && barcode.length() <= 160, "请输入有效条码");
        return prices.queryBarcode(barcode, scopes.read(DataScopeTypeEnum.PRODUCT_ITEM), visibility(BARCODE));
    }

    /**
     * 首次和后续保存共用校验。先核验定价目标，再校验金额和起止日期。
     * @param row 定价完整值
     * @throws BusinessException 客户、价格类型、金额或日期不合法
     */
    static void validate(ProductCustomerPriceEntity row) {
        // 客户与价格类型不可同时提供，空白不能冒充价格类型。
        check((row.getCustomerId() == null) != (row.getPriceType() == null), "请选择客户或价格类型，且仅能选择一种");
        check(row.getPriceType() == null || !row.getPriceType().isBlank(), "价格类型不能为空");
        check(row.getPrice() != null && row.getPrice().signum() >= 0, "请填写非负单价");
        // 允许无起止日和单日价格。
        check(row.getEffectiveFrom() == null || row.getEffectiveTo() == null
                || !row.getEffectiveTo().isBefore(row.getEffectiveFrom()), "截止日期不能早于生效日期");
    }

    /**
     * 与原规格维护统一锁序。先按写入范围定位，锁款号，再锁规格并复核归属。
     * @param skuId 所属规格
     * @param skuVersion 新建必须带候选版本，存量价禁止改配，不需二次传入
     * @param active 审核或保存时要求启用，撤审允许历史停用
     * @throws BusinessException 来源不可操作或已变化
     */
    private void lockSku(Long skuId, Integer skuVersion, boolean active) {
        // 选择规格要具备基础身份查看权，不使用人员关联只读范围。
        identity(ORIGINAL);
        var query = new ProductCustomerPriceQueryDTO();
        query.setSkuId(skuId);
        // 只采用写入范围。
        var scope = scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        // 同时复核品牌来源。
        var access = visibility(ORIGINAL);
        // 首次定位并锁定父款号。
        var rows = prices.querySkus(null, query, scope, access, active);
        check(rows.size() == 1, "货品规格已失效或不在可操作范围");
        var ids = List.of(rows.get(0).getItemId());
        check(items.lockItems(ids, scope).size() == 1, "所属款号不存在或不可操作");
        // 锁定后重新校验当前组合，避免读取锁等待期间失效的候选。
        check(items.lockSkus(ids, scope).stream().anyMatch(s -> skuId.equals(s.getId())), "货品规格归属已变化");
        query.setItemId(ids.get(0));
        var locked = prices.querySkus(null, query, scope, access, active);
        check(locked.size() == 1, "货品规格状态已变化");
        check(skuVersion == null || skuVersion.equals(locked.get(0).getSkuVersion()), "货品规格已变化，请重新选择规格");
        RequestUtil.verifyCurrentSession();
    }

    /**
     * 在同一事务内按范围定位价格、锁定其所属规格并读取最新原值。
     * @param id 定价主键
     * @param version 期望版本
     * @param active 是否需要启用目标
     * @return 原价及原有审计字段
     * @throws BusinessException 并发冲突或来源不可操作
     */
    private ProductCustomerPriceEntity current(Long id, Integer version, boolean active) {
        // 未校验范围前不按裸主键读取价格。
        var rows = prices.queryPrices(null, new ProductCustomerPriceQueryDTO(),
                scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility(ORIGINAL), id);
        check(rows.size() == 1, "价格不存在或不可操作");
        // 定价目标不可更换，来源按原记录核验。
        var previous = rows.get(0);
        target(previous.getCustomerId() != null);
        lockSku(previous.getSkuId(), null, active);
        // 采用读已提交，在父锁内刷新价格版本。
        var row = prices.selectById(id);
        check(row != null && Objects.equals(previous.getSkuId(), row.getSkuId())
                && Objects.equals(version, row.getVersion()), "价格已变化，请刷新后重试");
        // 允许已停用来源撤审，禁止产生新的生效价。
        if (active) check(prices.validTarget(row), "客户或价格类型不存在或已停用");
        return row;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createPrice(ProductCustomerPriceAddDTO input) {
        // 首次填写单独授权，业务值不可写入状态与审计字段。
        authorize();
        StpAdminUtil.checkPermission("product:customerPrice:add");
        var row = BeanUtil.copy(input, ProductCustomerPriceEntity.class);
        validate(row);
        target(input.getCustomerId() != null);
        // 可选字段未提交时不要求写权限，明确传值（含零）时双重校验。
        for (String key : List.of("skuId", "customerId", "priceType", "price", "effectiveFrom", "effectiveTo", "remark")) {
            if (fields.submitted(input, key)) {
                require(PRICE, key);
                fields.requireEdit("productCustomerPriceCreate", key);
            }
        }
        // 校验并锁定来源，始终以未审状态建档。
        check(input.getSkuVersion() != null && input.getSkuVersion() >= 0, "请重新选择货品规格");
        lockSku(input.getSkuId(), input.getSkuVersion(), true);
        check(prices.validTarget(row), "客户或价格类型不存在或已停用");
        row.setApprovedFlag(false);
        row.setVersion(0);
        check(prices.insert(row) == 1, "新增价格失败，请重试");
        log.info("客户及等级价 - 新增, id: {}", row.getId());
        return row.getId().toString();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updatePrice(ProductCustomerPriceUpdateDTO input) {
        // 仅允许维护未审价格，不能通过修改接口换客户或改规格。
        authorize();
        StpAdminUtil.checkPermission("product:customerPrice:update");
        require(PRICE, "approvedFlag");
        var row = current(input.getId(), input.getVersion(), true);
        check(!row.getApprovedFlag(), "请先撤销审核再修改价格");
        // 对变动的日期同时检查两端，避免根据校验错误推断隐藏日期。
        if (fields.submitted(input, "effectiveFrom") || fields.submitted(input, "effectiveTo")) {
            require(PRICE, "effectiveFrom", "effectiveTo");
        }
        // merge 分辨未提交与显式清空，并逐一执行修改权限和约束。
        var merged = fields.merge(BeanUtil.copy(row, ProductCustomerPriceUpdateDTO.class), input);
        // 仅更新业务可编辑字段。无变化不推进版本。
        if (Objects.equals(merged.getPrice(), row.getPrice()) && Objects.equals(merged.getRemark(), row.getRemark())
                && Objects.equals(merged.getEffectiveFrom(), row.getEffectiveFrom())
                && Objects.equals(merged.getEffectiveTo(), row.getEffectiveTo())) {
            return;
        }
        row.setPrice(merged.getPrice());
        row.setEffectiveFrom(merged.getEffectiveFrom());
        row.setEffectiveTo(merged.getEffectiveTo());
        row.setRemark(merged.getRemark());
        validate(row);
        check(prices.updateById(row) == 1, "价格已变化，请刷新后重试");
        log.info("客户及等级价 - 修改, id: {}", row.getId());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void reviewPrice(ProductCustomerPriceUpdateDTO.Approval input, boolean approved) {
        // 授权独立，审核人必须看得到单价、状态及作用期间。
        authorize();
        StpAdminUtil.checkPermission(approved ? "product:customerPrice:approve" : "product:customerPrice:revoke");
        require(PRICE, "price", "approvedFlag", "effectiveFrom", "effectiveTo");
        // 同一规格及其价格操作持有同一父锁，避免并发审核两条重叠价格。
        var row = current(input.getId(), input.getVersion(), approved);
        check(row.getApprovedFlag() != approved, "价格审核状态已变化，请刷新后重试");
        if (approved) {
            // 期间包含首尾两日，未审草稿不影响现行定价。
            validate(row);
            check(!prices.overlaps(row), "该规格同一目标已有生效期间重叠的已审核价格");
        }
        // 只写当前身份与服务器时间，撤销清空审签。
        row.setApprovedFlag(approved);
        row.setApproverId(approved ? RequestUtil.getRequestUserId() : null);
        row.setApproveTime(approved ? DateUtil.now() : null);
        check(prices.updateById(row) == 1, "价格已变化，请刷新后重试");
        log.info("客户及等级价 - 审核变更, id: {}, approved: {}", row.getId(), approved);
    }
}
