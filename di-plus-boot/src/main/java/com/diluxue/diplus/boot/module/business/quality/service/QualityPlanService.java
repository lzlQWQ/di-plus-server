package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.service.ProductCategoryService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityPlanDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityPlanEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 方案主键标识不可变发布版本。检验单按送检日首次匹配，后续读取只认原主键。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityPlanService {
    private static final String RESOURCE = "qualityPlan";
    private static final String QUERY = "quality:plan:query";
    private static final String EXPIRED = "方案已变化，请刷新后再试";
    private static final Map<String, String> KINDS = Map.of(
            "FABRIC", "面料", "ACCESSORY", "辅料", "FINISHED", "成品", "AQL", "AQL 档位");
    private static final List<String> RULE = List.of("samplingLevel", "qualityLevel", "firstQty",
            "lastQty", "sampleQty", "acceptLimit", "rejectLimit");
    private static final List<String> MATCH = List.of("kind", "effectiveDate", "published");
    private static final List<String> EDITABLE = List.of("name", "kind", "effectiveDate", "customerId",
            "brandId", "categoryId", "materialCategoryId", "minQty", "maxQty", "inspectionMethod", "inspectionRate",
            "fixedQty", "flawStandard", "sortOrder",
            "requirement", "tolerance", "samplingLevel", "qualityLevel", "firstQty", "lastQty", "sampleQty",
            "acceptLimit", "rejectLimit");
    private final QualityPlanDao dao;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final CustomerArchiveService customers;
    private final UserService users;
    private final DataChangeLogDao logs;
    private final DataScopeOperations scopes;
    private final ProductBrandService brands;
    private final ProductCategoryService categories;
    private final ProductItemService items;
    private final MaterialCategoryService materialCategories;
    private final MaterialItemDao materials;
    private final ObjectProvider<QualityPlanService> self;

    /** 方案共享，客户来源单独复核，分页前应用扩展过滤。 */
    @Transactional(readOnly = true)
    public PageResult<QualityPlanVO> page(QualityPlanQueryDTO input) {
        Page<QualityPlanEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filtered(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords()));
    }

    /** 查看特定版本。未授权客户与不存在的记录使用相同响应。 */
    @Transactional(readOnly = true)
    public QualityPlanVO detail(Long id) {
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id));
        check(row != null, "方案不存在或不可见");
        return views(List.of(row)).getFirst();
    }

    /** 旧检验单按原主键查询。权限撤销时保留单据，隐藏整个方案。 */
    @Transactional(readOnly = true)
    public QualityPlanVO history(Long id) {
        if (id == null || !granted(QUERY)) return null;
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id)
                .eq(QualityPlanEntity::getPublished, true));
        return row == null ? null : project(row);
    }

    /** 手工预览只接受有权选择的分类和品牌，不能将成品范围套用到面辅料。 */
    @Transactional(rollbackFor = Exception.class)
    public QualityPlanVO preview(QualityPlanDTO.Match request) {
        check("FINISHED".equals(request.kind()) || request.brandId() == null && request.categoryId() == null,
                "只有成品检验可以选择品牌和款号分类");
        require(granted(QUERY));
        check(!"FINISHED".equals(request.kind()) || request.materialId() == null
                && request.materialCategoryId() == null && request.quantity() == null, "成品试算不能指定物料范围");
        check(request.materialId() == null || request.materialCategoryId() == null, "物料与分类不能同时指定");
        if (request.materialCategoryId() != null) verifyMaterialCategory(request.materialCategoryId(), request.kind(), true);
        return lookup(request, null);
    }

    /** 面辅料或未指定范围的试算仅匹配通用版本。 */
    @Transactional(rollbackFor = Exception.class)
    public QualityPlanVO match(String kind, Long customerId, LocalDate inspectionDate) {
        return lookup(new QualityPlanDTO.Match(kind, customerId, null, null, inspectionDate, null, null, null), null);
    }

    /** 面辅料从已复核的检验来源取物料及数量，不接受客户端指定分类。 */
    @Transactional(rollbackFor = Exception.class)
    public QualityPlanVO matchMaterial(String kind, Long customerId, Long materialId, BigDecimal quantity, LocalDate date) {
        check(materialId != null && quantity != null && quantity.signum() > 0, "请先核对送检物料与数量");
        return lookup(new QualityPlanDTO.Match(kind, customerId, null, null, date, materialId, null, quantity), null);
    }

    /** 仅在成品首次送检时调用，订单与明细由成品检验服务复核并锁定。 */
    @Transactional(rollbackFor = Exception.class)
    public QualityPlanVO matchFinished(Long customerId, Long brandId, Long itemId, LocalDate inspectionDate) {
        check(itemId != null, "请核对成品检验的款号来源");
        return lookup(new QualityPlanDTO.Match("FINISHED", customerId, brandId, null, inspectionDate, null, null, null), itemId);
    }

    /** 先确定适用版本，再检查读取权。禁止因隐藏了适用版本而悄悄降级到通用方案。 */
    private QualityPlanVO lookup(QualityPlanDTO.Match request, Long itemId) {
        var kind = request.kind();
        var customerId = request.customerId();
        var brandId = request.brandId();
        var inspectionDate = request.inspectionDate();
        if (itemId == null) verifyBrand(brandId, true);
        var categories = lineage(request.categoryId());
        check(kind != null && KINDS.containsKey(kind) && !"AQL".equals(kind) && validDate(inspectionDate),
                "请核对适用类型与送检日");
        if (customerId != null) {
            require(granted(QUERY));
            verifyCustomer(customerId, true);
        }
        var query = Wrappers.lambdaQuery(QualityPlanEntity.class)
                .eq(QualityPlanEntity::getPublished, true).eq(QualityPlanEntity::getKind, kind)
                .le(QualityPlanEntity::getEffectiveDate, inspectionDate);
        if (customerId == null) query.isNull(QualityPlanEntity::getCustomerId);
        else query.and(group -> group.eq(QualityPlanEntity::getCustomerId, customerId)
                .or().isNull(QualityPlanEntity::getCustomerId));
        if (brandId == null) query.isNull(QualityPlanEntity::getBrandId);
        else query.and(group -> group.eq(QualityPlanEntity::getBrandId, brandId)
                .or().isNull(QualityPlanEntity::getBrandId));
        QualityPlanEntity row;
        if (request.materialId() != null || request.materialCategoryId() != null || request.quantity() != null) {
            row = materialPlan(query, request);
        } else if (itemId == null && categories.isEmpty() && brandId == null) {
            query.isNull(QualityPlanEntity::getMaterialCategoryId).isNull(QualityPlanEntity::getMinQty);
            row = dao.selectOne(query.isNull(QualityPlanEntity::getCategoryId)
                    .orderByDesc(QualityPlanEntity::getCustomerId, QualityPlanEntity::getEffectiveDate,
                            QualityPlanEntity::getId).last("LIMIT 1"));
        } else {
            // 只读取候选版本的范围和主键。没有相应限定时，旧方案不额外要求档案权限。
            var versions = dao.selectList(query.select(QualityPlanEntity::getId, QualityPlanEntity::getCustomerId,
                    QualityPlanEntity::getBrandId, QualityPlanEntity::getCategoryId, QualityPlanEntity::getEffectiveDate));
            if (itemId != null && versions.stream().anyMatch(v -> v.getCategoryId() != null)) {
                require(granted(QUERY) && categoryAllowed());
                categories = lineage(itemCategory(itemId));
            }
            var selected = best(versions, categories);
            if (selected != null && selected.getBrandId() != null) {
                require(granted(QUERY));
                if (itemId != null) {
                    require(granted("order:productionorder:query") && fields.canView("productionOrder", "brandId"));
                    verifyBrand(brandId, true);
                }
            }
            row = selected == null ? null : dao.selectById(selected.getId());
            check(selected == null || row != null, "方案已失效，请重新选择");
        }
        if (row == null && customerId == null && !granted(QUERY)) return null;
        require(granted(QUERY) && MATCH.stream().allMatch(key -> fields.canView(RESOURCE, key)));
        return row == null ? null : views(List.of(row)).getFirst();
    }

    /** 按客户、物料分类、批量区间选取适用的版本，按比例抽检的同日重叠段沿用较高比例。 */
    private QualityPlanEntity materialPlan(LambdaQueryWrapper<QualityPlanEntity> query, QualityPlanDTO.Match request) {
        check("FABRIC".equals(request.kind()) || "ACCESSORY".equals(request.kind()), "请选择面料或辅料检验");
        var quantity = request.quantity();
        if (quantity == null) query.isNull(QualityPlanEntity::getMinQty);
        else query.and(g -> g.isNull(QualityPlanEntity::getMinQty).or().le(QualityPlanEntity::getMinQty, quantity))
                .and(g -> g.isNull(QualityPlanEntity::getMaxQty).or().ge(QualityPlanEntity::getMaxQty, quantity));
        var candidates = dao.selectList(query.select(QualityPlanEntity::getId, QualityPlanEntity::getCustomerId,
                QualityPlanEntity::getMaterialCategoryId, QualityPlanEntity::getMinQty, QualityPlanEntity::getMaxQty,
                QualityPlanEntity::getEffectiveDate, QualityPlanEntity::getInspectionRate));
        Long category = request.materialCategoryId();
        if (request.materialId() != null && candidates.stream().anyMatch(row -> row.getMaterialCategoryId() != null)) {
            require(granted(QUERY) && materialAllowed());
            var archive = MaterialArchive.of("ACCESSORY".equals(request.kind()));
            require(granted(archive.permission + "query") && fields.canView(archive.resource, "categoryId"));
            var source = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCategoryId)
                    .eq(MaterialItemEntity::getId, request.materialId()).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false);
            var item = materials.selectOne(scopes.query(source, archive.scope, MaterialItemEntity::getDepartmentId).last("FOR SHARE"));
            check(item != null, "送检物料不可用或不可见");
            category = item.getCategoryId();
            verifyMaterialCategory(category, request.kind(), true);
        }
        var selected = bestMaterial(candidates, category);
        if (selected == null) return null;
        if (selected.getMinQty() != null) require(fields.canView(RESOURCE, "minQty") && fields.canView(RESOURCE, "maxQty"));
        var row = dao.selectById(selected.getId());
        check(row != null, "方案已失效，请重新选择");
        return row;
    }

    /** 空分类与未限定批量分别为分类、批量的默认行。 */
    static QualityPlanEntity bestMaterial(List<QualityPlanEntity> rows, Long category) {
        Comparator<QualityPlanEntity> rank = Comparator
                .comparing((QualityPlanEntity row) -> row.getCustomerId() != null)
                .thenComparing(row -> row.getMaterialCategoryId() != null)
                .thenComparing(row -> row.getMinQty() != null)
                .thenComparing(QualityPlanEntity::getEffectiveDate)
                .thenComparing(QualityPlanEntity::getInspectionRate, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(QualityPlanEntity::getMinQty, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(QualityPlanEntity::getId);
        return rows.stream().filter(row -> row.getMaterialCategoryId() == null || row.getMaterialCategoryId().equals(category))
                .max(rank).orElse(null);
    }

    /** 已按送检日排除未来和草稿。客户、品牌依次优先，再按最近分类、同范围最新生效日选定。 */
    static QualityPlanEntity best(List<QualityPlanEntity> versions, List<Long> categories) {
        Comparator<QualityPlanEntity> rank = Comparator
                .comparing((QualityPlanEntity row) -> row.getCustomerId() != null)
                .thenComparing(row -> row.getBrandId() != null)
                .thenComparingInt(row -> row.getCategoryId() == null ? -categories.size() : -categories.indexOf(row.getCategoryId()))
                .thenComparing(QualityPlanEntity::getEffectiveDate).thenComparing(QualityPlanEntity::getId);
        return versions.stream().filter(row -> row.getCategoryId() == null || categories.contains(row.getCategoryId()))
                .max(rank).orElse(null);
    }

    /** 旧版只读字码档位，不与后续发布的覆盖版本混合。 */
    public List<QualityPlanVO> baselines(QualityPlanDTO.Baseline input) {
        require(granted(QUERY) && RULE.stream().allMatch(key -> fields.canView(RESOURCE, key)));
        return dao.baselines(input.samplingLevel(), input.qualityLevel());
    }

    /** 检验单试算与实际保存共用来源鉴权，不允许通过试算探测受控的档位。 */
    public static boolean canViewAql(FieldAccess access) {
        return granted(QUERY) && MATCH.stream().allMatch(key -> access.canView(RESOURCE, key))
                && RULE.stream().allMatch(key -> access.canView(RESOURCE, key));
    }

    /** 客户档案权限。当前单据的客户列由各自入口额外复核。 */
    public boolean customerAllowed() {
        return granted("customer:archive:query") && fields.canView("customer", "name");
    }

    /** 已停用客户仍可回显历史，已删除客户不返回标识。 */
    public String customerName(Long id) {
        if (id == null || !customerAllowed()) return null;
        var row = customers.lambdaQuery().select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                .eq(CustomerArchiveEntity::getId, id).one();
        return row == null ? null : row.getName();
    }

    /** 名称与主键共用单据权限，再复核档案来源。 */
    boolean brandAllowed() {
        return fields.canView(RESOURCE, "brandId") && granted("product:brand:query")
                && fields.canView("productBrand", "name");
    }

    /** 分类树的上级关系在向上匹配时另行检查。 */
    boolean categoryAllowed() {
        return fields.canView(RESOURCE, "categoryId") && granted("product:category:query")
                && fields.canView("productCategory", "name");
    }

    /** 仅取已被引用且有权读取的档案主键。分页、计数、授权导出与历史共用同一过滤条件。 */
    void restrictSources(LambdaQueryWrapper<QualityPlanEntity> query) {
        var brandIds = brandAllowed() ? scopes.query(brands.lambdaQuery().select(ProductBrandEntity::getId)
                .inSql(ProductBrandEntity::getId, "SELECT brand_id FROM quality_plan WHERE deleted=0 AND brand_id IS NOT NULL"),
                DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId).list().stream()
                .map(ProductBrandEntity::getId).toList() : List.<Long>of();
        var categoryIds = categoryAllowed() ? scopes.query(categories.lambdaQuery().select(ProductCategoryEntity::getId)
                .inSql(ProductCategoryEntity::getId, "SELECT category_id FROM quality_plan WHERE deleted=0 AND category_id IS NOT NULL"),
                DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId).list().stream()
                .map(ProductCategoryEntity::getId).toList() : List.<Long>of();
        restrictSources(query, QualityPlanEntity::getBrandId, brandIds);
        restrictSources(query, QualityPlanEntity::getCategoryId, categoryIds);
    }

    /** 空范围仅允许未引用该类档案的方案。 */
    private static void restrictSources(LambdaQueryWrapper<QualityPlanEntity> query, SFunction<QualityPlanEntity, Long> column,
                                 List<Long> ids) {
        if (ids.isEmpty()) query.isNull(column);
        else query.and(g -> g.isNull(column).or().in(column, ids));
    }

    /** 只有解除草稿旧关联时允许停用品牌，仍需校验范围。 */
    void verifyBrand(Long id, boolean active) {
        if (id == null) return;
        require(brandAllowed());
        var query = brands.lambdaQuery().select(ProductBrandEntity::getId).eq(ProductBrandEntity::getId, id)
                .eq(active, ProductBrandEntity::getDisabledFlag, false);
        check(scopes.query(query, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId).last("FOR SHARE").one() != null,
                "适用品牌已失效或不可见，请重新选择");
    }

    /** 锁定分类，避免送检或发布时被移走。 */
    ProductCategoryEntity verifyCategory(Long id, boolean parent) {
        if (id == null) return null;
        require(categoryAllowed() && (!parent || fields.canView("productCategory", "parentId")));
        var query = categories.lambdaQuery().eq(ProductCategoryEntity::getId, id);
        if (parent) query.select(ProductCategoryEntity::getId, ProductCategoryEntity::getParentId);
        else query.select(ProductCategoryEntity::getId);
        var row = scopes.query(query, DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId).last("FOR SHARE").one();
        check(row != null, "款号分类已失效或不可见，请重新选择");
        return row;
    }

    /** 模板范围不采用客户端上送的款号类别，使用已授权来源行的款号实时取得。 */
    Long itemCategory(Long itemId) {
        require(granted("product:item:query") && fields.canView("productItem", "categoryId"));
        var query = items.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getCategoryId)
                .eq(ProductItemEntity::getId, itemId);
        var row = scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).last("FOR SHARE").one();
        check(row != null, "检验款号已失效或不可见，请核对来源");
        return row.getCategoryId();
    }

    /** 由近到远列出实际分类及祖先。树损坏或祖先不可见时禁止静默退为通用方案。 */
    List<Long> lineage(Long categoryId) {
        var path = new LinkedHashSet<Long>();
        while (categoryId != null && categoryId != 0) {
            check(path.add(categoryId), "款号分类出现循环，请核对上级分类");
            categoryId = verifyCategory(categoryId, true).getParentId();
        }
        return List.copyOf(path);
    }

    /** 按当前档案权限批量取名，历史允许展示停用品牌。 */
    void fillSources(List<QualityPlanVO> rows) {
        var brandIds = rows.stream().map(QualityPlanVO::getBrandId).filter(Objects::nonNull).distinct().toList();
        if (!brandIds.isEmpty()) {
            require(brandAllowed());
            var query = brands.lambdaQuery().select(ProductBrandEntity::getId, ProductBrandEntity::getName)
                    .in(ProductBrandEntity::getId, brandIds);
            var names = scopes.query(query, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId)
                    .list().stream().collect(Collectors.toMap(ProductBrandEntity::getId, ProductBrandEntity::getName));
            require(names.size() == brandIds.size());
            for (var row : rows) row.setBrandName(names.get(row.getBrandId()));
        }
        var categoryIds = rows.stream().map(QualityPlanVO::getCategoryId).filter(Objects::nonNull).distinct().toList();
        if (!categoryIds.isEmpty()) {
            require(categoryAllowed());
            var query = categories.lambdaQuery().select(ProductCategoryEntity::getId, ProductCategoryEntity::getName)
                    .in(ProductCategoryEntity::getId, categoryIds);
            var names = scopes.query(query, DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId)
                    .list().stream().collect(Collectors.toMap(ProductCategoryEntity::getId, ProductCategoryEntity::getName));
            require(names.size() == categoryIds.size());
            for (var row : rows) row.setCategoryName(names.get(row.getCategoryId()));
        }
    }
    /** 物料分类公司共享，名称受档案查看权保护。 */
    private boolean materialAllowed() {
        return fields.canView(RESOURCE, "materialCategoryId") && granted("material:category:query")
                && fields.canView("materialCategory", "name");
    }

    /** 复核分类存在、启用和面辅料归属。停用分类仅可解除旧绑定。 */
    private void verifyMaterialCategory(Long id, String kind, boolean active) {
        if (id == null) return;
        require(materialAllowed() && fields.canView("materialCategory", "kindId") && fields.canView("materialCategory", "disabledFlag"));
        var category = materialCategories.lambdaQuery().select(MaterialCategoryEntity::getId)
                .eq(MaterialCategoryEntity::getId, id).eq(active, MaterialCategoryEntity::getDisabledFlag, false)
                .last("FOR SHARE").one();
        check(category != null && (!active || Boolean.valueOf("ACCESSORY".equals(kind)).equals(materials.categoryAccessory(id))),
                "物料分类已失效或与检验类型不符");
    }

    /** 草稿、发布及工作簿复用来源锁。 */
    private void verifySources(QualityPlanEntity row) {
        verifyCustomer(row.getCustomerId(), true);
        verifyBrand(row.getBrandId(), true);
        verifyCategory(row.getCategoryId(), false);
        verifyMaterialCategory(row.getMaterialCategoryId(), row.getKind(), true);
    }

    /** 仅解绑旧客户允许已停用，仍需复核来源权限并锁定真实客户。 */
    private void verifyCustomer(Long id, boolean active) {
        if (id == null) return;
        require(fields.canView(RESOURCE, "customerId") && customerAllowed());
        var row = customers.lambdaQuery().select(CustomerArchiveEntity::getId)
                .eq(CustomerArchiveEntity::getId, id).eq(active, CustomerArchiveEntity::getStatus, 1)
                .last("FOR SHARE").one();
        check(row != null, "客户已失效，请重新选择");
    }

    /** 列表、详情、导出与动态工作簿按相同规则排除未获授权的客户方案。 */
    private LambdaQueryWrapper<QualityPlanEntity> visible() {
        require(granted(QUERY));
        var query = Wrappers.lambdaQuery(QualityPlanEntity.class)
                .isNull(!fields.canView(RESOURCE, "customerId") || !customerAllowed(), QualityPlanEntity::getCustomerId);
        query.isNull(!materialAllowed(), QualityPlanEntity::getMaterialCategoryId);
        restrictSources(query);
        return query;
    }

    /** 只允许通过可见字段筛选，隐藏字段不能成为数量侧信道。 */
    private LambdaQueryWrapper<QualityPlanEntity> filtered(QualityPlanQueryDTO input) {
        var query = visible();
        if (StringUtils.isNotBlank(input.getKeyword())) {
            require(fields.canView(RESOURCE, "name"));
            query.like(QualityPlanEntity::getName, input.getKeyword().strip());
        }
        if (input.getKind() != null) {
            require(fields.canView(RESOURCE, "kind"));
            query.eq(QualityPlanEntity::getKind, input.getKind());
        }
        if (input.getPublished() != null) {
            require(fields.canView(RESOURCE, "published"));
            query.eq(QualityPlanEntity::getPublished, input.getPublished());
        }
        if (input.getCustomerId() != null) {
            require(fields.canView(RESOURCE, "customerId") && customerAllowed());
            query.eq(QualityPlanEntity::getCustomerId, input.getCustomerId());
        }
        if (input.getBrandId() != null) {
            require(brandAllowed());
            query.eq(QualityPlanEntity::getBrandId, input.getBrandId());
        }
        if (input.getMaterialCategoryId() != null) {
            require(materialAllowed());
            query.eq(QualityPlanEntity::getMaterialCategoryId, input.getMaterialCategoryId());
        }
        if (input.getCategoryId() != null) {
            require(categoryAllowed());
            query.eq(QualityPlanEntity::getCategoryId, input.getCategoryId());
        }
        var columns = Map.<String, SFunction<QualityPlanEntity, ?>>of("kind", QualityPlanEntity::getKind,
                "name", QualityPlanEntity::getName, "effectiveDate", QualityPlanEntity::getEffectiveDate,
                "published", QualityPlanEntity::getPublished);
        PageUtil.applyHeaders(input, query, columns).orderByAsc(QualityPlanEntity::getSortOrder)
                .orderByDesc(QualityPlanEntity::getCreateTime, QualityPlanEntity::getId);
        return design.restrict(query, RESOURCE, input.getExtensionFilter());
    }

    /** 跨模块调用无法依赖 HTTP 结果处理器，投影阶段即剔除受限字段。 */
    private QualityPlanVO project(QualityPlanEntity row) {
        var value = new QualityPlanVO();
        BeanUtils.copyProperties(row, value);
        if (!fields.canView(RESOURCE, "name")) value.setName(null);
        if (!fields.canView(RESOURCE, "kind")) value.setKind(null);
        if (!fields.canView(RESOURCE, "effectiveDate")) value.setEffectiveDate(null);
        if (!fields.canView(RESOURCE, "customerId")) value.setCustomerId(null);
        if (!brandAllowed()) value.setBrandId(null);
        if (!categoryAllowed()) value.setCategoryId(null);
        if (!materialAllowed()) value.setMaterialCategoryId(null);
        if (!fields.canView(RESOURCE, "minQty")) value.setMinQty(null);
        if (!fields.canView(RESOURCE, "maxQty")) value.setMaxQty(null);
        if (!fields.canView(RESOURCE, "inspectionMethod")) value.setInspectionMethod(null);
        if (!fields.canView(RESOURCE, "inspectionRate")) value.setInspectionRate(null);
        if (!fields.canView(RESOURCE, "fixedQty")) value.setFixedQty(null);
        if (!fields.canView(RESOURCE, "flawStandard")) value.setFlawStandard(null);
        if (!fields.canView(RESOURCE, "sortOrder")) value.setSortOrder(null);
        if (!fields.canView(RESOURCE, "requirement")) value.setRequirement(null);
        if (!fields.canView(RESOURCE, "tolerance")) value.setTolerance(null);
        if (!fields.canView(RESOURCE, "samplingLevel")) value.setSamplingLevel(null);
        if (!fields.canView(RESOURCE, "qualityLevel")) value.setQualityLevel(null);
        if (!fields.canView(RESOURCE, "firstQty")) value.setFirstQty(null);
        if (!fields.canView(RESOURCE, "lastQty")) value.setLastQty(null);
        if (!fields.canView(RESOURCE, "sampleQty")) value.setSampleQty(null);
        if (!fields.canView(RESOURCE, "acceptLimit")) value.setAcceptLimit(null);
        if (!fields.canView(RESOURCE, "rejectLimit")) value.setRejectLimit(null);
        if (!fields.canView(RESOURCE, "published")) value.setPublished(null);
        if (!fields.canView(RESOURCE, "createBy")) value.setCreateBy(null);
        if (!fields.canView(RESOURCE, "createTime")) value.setCreateTime(null);
        if (!fields.canView(RESOURCE, "updateBy")) value.setUpdateBy(null);
        if (!fields.canView(RESOURCE, "updateTime")) value.setUpdateTime(null);
        return value;
    }

    /** 批量取得已授权客户、人员名称与动态值。 */
    private List<QualityPlanVO> views(List<QualityPlanEntity> rows) {
        if (rows.isEmpty()) return List.of();
        var values = rows.stream().map(this::project).toList();
        var ids = values.stream().map(QualityPlanVO::getCustomerId).filter(Objects::nonNull).distinct().toList();
        if (!ids.isEmpty()) {
            require(customerAllowed());
            var names = customers.lambdaQuery().select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                    .in(CustomerArchiveEntity::getId, ids).list().stream().collect(Collectors.toMap(
                            CustomerArchiveEntity::getId, CustomerArchiveEntity::getName));
            for (var value : values) value.setCustomerName(names.get(value.getCustomerId()));
        }
        var categoryIds = values.stream().map(QualityPlanVO::getMaterialCategoryId).filter(Objects::nonNull).distinct().toList();
        if (!categoryIds.isEmpty()) {
            require(materialAllowed());
            var names = materialCategories.lambdaQuery().select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getName)
                    .in(MaterialCategoryEntity::getId, categoryIds).list().stream().collect(Collectors.toMap(
                            MaterialCategoryEntity::getId, MaterialCategoryEntity::getName));
            require(names.size() == categoryIds.size());
            for (var value : values) value.setMaterialCategoryName(names.get(value.getMaterialCategoryId()));
        }
        fillSources(values);
        design.fill(RESOURCE, values);
        users.fillAuditNames(values, RESOURCE, false);
        return values;
    }

    /** 固定列和动态列按同一顺序投影。 */
    public record ExportData(List<QualityPlanExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /**
     * 复用方案列表筛选 -> 转换业务中文名 -> 仅输出动态字段的可见显示值。
     * @param input 品质参数与抽检方案筛选条件
     * @return 固定列和动态列已对齐的报表
     */
    @Transactional(readOnly = true)
    public ExportData exportRows(QualityPlanQueryDTO input) {
        require(granted("quality:plan:export"));
        var rows = views(dao.selectList(filtered(input)));
        check(!rows.isEmpty(), "当前筛选没有可导出的记录");
        var fixed = rows.stream().map(row -> {
            var value = new QualityPlanExcelVO();
            BeanUtils.copyProperties(row, value);
            if (row.getKind() != null) value.setKind(KINDS.get(row.getKind()));
            if (row.getInspectionMethod() != null) value.setInspectionMethod(switch (row.getInspectionMethod()) {
                case "FULL" -> "全检";
                case "RATE" -> "比例抽检";
                case "FIXED" -> "定额抽检";
                default -> "AQL 抽检";
            });
            if (row.getPublished() != null) value.setPublished(row.getPublished() ? "已发布" : "草稿");
            return value;
        }).toList();
        // 方案的动态值只依据当前授权的人员和字典选项显示。
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 查询权限和来源均通过时，最多返回最近一百次操作，隐藏原始差异与用户信息。 */
    @Transactional(readOnly = true)
    public List<QualityPlanVO.History> changes(Long id) {
        require(granted("quality:plan:history") && fields.canView(RESOURCE, "published"));
        check(dao.selectOne(visible().eq(QualityPlanEntity::getId, id)) != null, "方案不存在或不可见");
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new QualityPlanVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 复核工作簿范围，空集合不能放大到全量。 */
    public List<Long> extensionIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        var query = visible().select(QualityPlanEntity::getId);
        if (subset != null) query.in(QualityPlanEntity::getId, subset);
        return dao.selectList(query).stream().map(QualityPlanEntity::getId).toList();
    }

    /** 工作簿仅更新动态值，原记录同样受发布状态、来源锁和乐观锁保护。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#id", operation = "修改检验方案动态字段")
    public boolean updateExtensions(Long id, Integer version, Map<String, List<String>> extensions) {
        writable("update");
        var row = draft(id, version);
        verifySources(row);
        if (!design.save(RESOURCE, id, extensions, false)) return false;
        // 与普通修改使用完整的已锁行，避免可空列被清除。
        write(row);
        return true;
    }

    /** 逐一校验已发布的原版本，再经原事务代理逐单创建草稿，任一项失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public List<String> copies(QualityPlanDTO.Copies request) {
        writable("add");
        require(fields.canView(RESOURCE, "published") && fields.canView(RESOURCE, "kind")
                && fields.canEdit("qualityPlanCreate", "customerId") && fields.canEdit("qualityPlanCreate", "effectiveDate"));
        check(request.customerId() != null && validDate(request.effectiveDate()), "请指定目标客户和生效日");
        verifyCustomer(request.customerId(), true);
        var ids = request.rows().stream().map(QualityPlanDTO.Publish::id).distinct().sorted().toList();
        check(!ids.isEmpty() && ids.size() <= 50 && ids.size() == request.rows().size(), "请选 1 至 50 个不重复的版本");
        var rows = dao.selectList(visible().in(QualityPlanEntity::getId, ids)
                .eq(QualityPlanEntity::getPublished, true).ne(QualityPlanEntity::getKind, "AQL")
                .orderByAsc(QualityPlanEntity::getId).last("FOR SHARE"));
        check(rows.size() == ids.size(), "请选择可见的已发布检验方案");
        var versions = request.rows().stream().collect(Collectors.toMap(QualityPlanDTO.Publish::id, QualityPlanDTO.Publish::version));
        var seen = new HashSet<List<Object>>();
        var values = rows.stream().map(this::project).toList();
        design.fill(RESOURCE, values);
        var result = new ArrayList<String>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            check(Objects.equals(versions.get(row.getId()), row.getVersion()), EXPIRED);
            verifySources(row);
            var draft = new QualityPlanDTO();
            var from = PropertyAccessorFactory.forBeanPropertyAccess(row);
            var to = PropertyAccessorFactory.forBeanPropertyAccess(draft);
            for (var key : EDITABLE) {
                var value = from.getPropertyValue(key);
                if (value == null) continue;
                require(fields.canView(RESOURCE, key) && fields.canEdit("qualityPlanCreate", key));
                to.setPropertyValue(key, value);
            }
            check(seen.add(Arrays.asList(row.getKind(), row.getBrandId(), row.getCategoryId(),
                    row.getMaterialCategoryId(), row.getMinQty())), "所选版本的目标范围重复，请每个范围只选一版");
            draft.setEffectiveDate(request.effectiveDate());
            draft.setCustomerId(request.customerId());
            draft.setExtensions(values.get(i).getExtensions());
            result.add(self.getObject().create(draft).toString());
        }
        log.info("检验方案 - 批量复制草稿, 数量: {}", result.size());
        return result;
    }

    /** 新建草稿，每次换版均生成独立主键。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增检验方案草稿")
    public Long create(QualityPlanDTO input) {
        writable("add");
        check(input.getId() == null && input.getVersion() == null, "新方案不能指定主键和版本");
        return save(input, null);
    }

    /** 锁定来源及草稿，复核版本再合并显式补丁。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改检验方案草稿")
    public Long update(QualityPlanDTO input) {
        writable("update");
        return save(input, draft(input.getId(), input.getVersion()));
    }

    /** 先鉴权再读取待写内容，新增和修改分别校验各自的写权限。 */
    private Long save(QualityPlanDTO input, QualityPlanEntity old) {
        boolean create = old == null;
        var keys = input.supplied();
        check(!keys.isEmpty() || input.getExtensions() != null && !input.getExtensions().isEmpty(), "请提交修改内容");
        for (String key : keys) {
            require(fields.canView(RESOURCE, key) && fields.canEdit(create ? "qualityPlanCreate" : RESOURCE, key));
            if ("brandId".equals(key)) require(brandAllowed());
            if ("categoryId".equals(key)) require(categoryAllowed());
            if ("materialCategoryId".equals(key)) require(materialAllowed());
        }
        var row = merged(input, old);
        validate(row);
        if (!create) {
            if (!Objects.equals(row.getCustomerId(), old.getCustomerId())) verifyCustomer(old.getCustomerId(), false);
            if (!Objects.equals(row.getMaterialCategoryId(), old.getMaterialCategoryId()))
                verifyMaterialCategory(old.getMaterialCategoryId(), old.getKind(), false);
            if (!Objects.equals(row.getBrandId(), old.getBrandId())) verifyBrand(old.getBrandId(), false);
            if (!Objects.equals(row.getCategoryId(), old.getCategoryId())) verifyCategory(old.getCategoryId(), false);
        }
        verifySources(row);
        design.validateRequired(RESOURCE, row, old);
        if (create) {
            RequestUtil.verifyCurrentSession();
            check(dao.insert(row) == 1, "新增方案失败，请重试");
            design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        } else {
            // 原单已锁定。同值补丁与动态值均未变化时，避免空操作推进版本或投递事件。
            boolean dynamic = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
            check(dynamic || !row.equals(old), "请提交实际变更");
            write(row);
        }
        log.info("检验方案 - 保存草稿, 主键: {}, 新增: {}", row.getId(), create);
        return row.getId();
    }

    /** 仅复制白名单中实际提交的字段。类型切换时由调用方显式清空不适用的字段。 */
    static QualityPlanEntity merged(QualityPlanDTO input, QualityPlanEntity old) {
        var row = new QualityPlanEntity();
        if (old != null) BeanUtils.copyProperties(old, row);
        else {
            row.setPublished(false);
            row.setVersion(0);
            row.setDeleted(0);
        }
        var keys = input.supplied();
        var ignored = new ArrayList<>(List.of("id", "version"));
        EDITABLE.stream().filter(key -> !keys.contains(key)).forEach(ignored::add);
        BeanUtils.copyProperties(input, row, ignored.toArray(String[]::new));
        if (keys.contains("name")) row.setName(StringUtils.stripToNull(row.getName()));
        if (keys.contains("flawStandard")) row.setFlawStandard(StringUtils.stripToNull(row.getFlawStandard()));
        if (keys.contains("requirement")) row.setRequirement(StringUtils.stripToNull(row.getRequirement()));
        if (old != null && old.getTolerance() != null && row.getTolerance() != null
                && row.getTolerance().compareTo(old.getTolerance()) == 0) {
            row.setTolerance(old.getTolerance());
        }
        return row;
    }

    /** 草稿与发布执行相同的数量、来源和类型校验。 */
    static void validate(QualityPlanEntity row) {
        check(row.getKind() != null && KINDS.containsKey(row.getKind()) && validDate(row.getEffectiveDate())
                && StringUtils.isNotBlank(row.getName()), "请填写名称、适用类型和生效日");
        check("FINISHED".equals(row.getKind()) || row.getBrandId() == null && row.getCategoryId() == null,
                "只有成品检验可以设置品牌或款号分类");
        validateMaterials(row);
        boolean aql = "AQL".equals(row.getKind());
        if (aql || row.getSamplingLevel() != null || row.getQualityLevel() != null) {
            check(row.getSamplingLevel() != null && Set.of("I", "II", "III").contains(row.getSamplingLevel())
                    && row.getQualityLevel() != null && Set.of("1.0", "1.5", "2.5", "4.0", "6.5", "10")
                    .contains(row.getQualityLevel()), "请成对填写抽样水平和接收质量限");
        }
        if (!aql) {
            check(StringUtils.isNotBlank(row.getRequirement()), "请填写检验要求");
            check(row.getFirstQty() == null && row.getLastQty() == null && row.getSampleQty() == null
                    && row.getAcceptLimit() == null && row.getRejectLimit() == null, "检验方案不能填写抽检档位数量");
            check(row.getTolerance() == null || row.getTolerance().signum() >= 0, "色差容限不能为负数");
            return;
        }
        check(row.getCustomerId() == null && row.getTolerance() == null, "抽检档位全公司共用，不能填写客户或色差");
        check(row.getFirstQty() != null && row.getLastQty() != null && row.getFirstQty() >= 2
                && row.getFirstQty() <= row.getLastQty() && row.getLastQty() <= 99999999, "请输入有效的批量区间");
        check(row.getSampleQty() != null && row.getSampleQty() > 0 && row.getSampleQty() <= row.getFirstQty(),
                "应抽数量须为正整数且不能超过批量起点");
        check(row.getAcceptLimit() != null && row.getRejectLimit() != null && row.getAcceptLimit() >= 0
                && row.getAcceptLimit() + 1L == row.getRejectLimit() && row.getRejectLimit() <= row.getSampleQty(),
                "拒收下限须比接收上限多 1 且不能超过应抽数量");
    }

    /** 面辅料的推荐方式、区间、比例和定额互斥。 */
    static void validateMaterials(QualityPlanEntity row) {
        var method = row.getInspectionMethod();
        var min = row.getMinQty();
        var max = row.getMaxQty();
        var rate = row.getInspectionRate();
        var fixed = row.getFixedQty();
        if (!Set.of("FABRIC", "ACCESSORY").contains(row.getKind())) {
            check(row.getMaterialCategoryId() == null && min == null && max == null && rate == null && fixed == null
                    && method == null && row.getFlawStandard() == null && row.getSortOrder() == null, "该方案不适用面辅料抽检规则");
            return;
        }
        check((min == null || min.signum() >= 0) && (max == null || min != null && max.signum() > 0 && max.compareTo(min) >= 0),
                "截止数量必须大于零且不小于起始数量");
        check(method == null || Set.of("FULL", "RATE", "FIXED", "AQL").contains(method), "建议检验方式无效");
        check("RATE".equals(method) ? rate != null && rate.signum() > 0 && rate.compareTo(BigDecimal.valueOf(100)) <= 0
                : rate == null, "仅比例抽检可填抽检率，须大于零且不超过 100%");
        check("FIXED".equals(method) ? fixed != null && fixed.signum() > 0 && (max == null || fixed.compareTo(max) <= 0)
                : fixed == null, "仅定额抽检可填抽检数，须大于零且不超过区间上限");
        if ("AQL".equals(method)) check("ACCESSORY".equals(row.getKind()) && row.getSamplingLevel() != null
                && row.getQualityLevel() != null, "AQL 仅适用于辅料，请填写检验水平和接收质量限");
        else if (method != null) check(row.getSamplingLevel() == null && row.getQualityLevel() == null,
                "全检、比例及定额抽检不能同时指定 AQL 等级");
    }

    /** 发布不接受业务字段，原草稿发布后永久只读。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "发布检验方案版本")
    public Long publish(QualityPlanDTO.Publish input) {
        writable("publish");
        var row = draft(input.id(), input.version());
        verifySources(row);
        validate(row);
        if ("AQL".equals(row.getKind())) {
            // 同水平发布先锁一条固定的基础档位，再当前读已发布的重叠段，防止两个空段同时通过。
            check(dao.lockLevel(row.getSamplingLevel()) != null, "基础抽样水平缺失，请核对初始数据");
            var overlap = Wrappers.lambdaQuery(QualityPlanEntity.class).eq(QualityPlanEntity::getKind, "AQL")
                    .eq(QualityPlanEntity::getSamplingLevel, row.getSamplingLevel())
                    .eq(QualityPlanEntity::getQualityLevel, row.getQualityLevel())
                    .eq(QualityPlanEntity::getPublished, true)
                    .eq(QualityPlanEntity::getEffectiveDate, row.getEffectiveDate())
                    .le(QualityPlanEntity::getFirstQty, row.getLastQty())
                    .ge(QualityPlanEntity::getLastQty, row.getFirstQty()).last("LIMIT 1 FOR UPDATE");
            check(dao.selectOne(overlap) == null, "同一生效日已有重叠的抽检档位");
        }
        row.setPublished(true);
        try {
            write(row);
        } catch (DuplicateKeyException conflict) {
            log.error("检验方案 - 同日发布冲突, 主键: {}", row.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "相同适用范围及生效日已有发布版本");
        }
        log.info("检验方案 - 发布, 主键: {}", row.getId());
        return row.getId();
    }

    /** 锁定授权可见行，复核发布状态。写入前由调用点按是否更换来源复核客户。 */
    private QualityPlanEntity draft(Long id, Integer version) {
        require(fields.canView(RESOURCE, "published"));
        check(id != null && version != null, EXPIRED);
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id).last("FOR UPDATE"));
        check(row != null && Objects.equals(version, row.getVersion()), EXPIRED);
        check(Boolean.FALSE.equals(row.getPublished()), "已发布方案只读，请新增版本");
        return row;
    }

    /** 新版本号由框架生成，受影响行数必须为一。 */
    private void write(QualityPlanEntity row) {
        // 等待草稿、客户或档位锁期间角色可能变化，事务内最后一次写入前复核。
        RequestUtil.verifyCurrentSession();
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(dao.updateById(row) == 1, EXPIRED);
    }

    /** 写入前复核当前登录会话与操作权限。 */
    private static void writable(String action) {
        require(granted(QUERY) && granted("quality:plan:" + action));
        RequestUtil.verifyCurrentSession();
    }

    /** 业务与开放平台使用同一个权限上下文。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains(permission);
    }

    /** 数据库日期支持范围。 */
    private static boolean validDate(LocalDate value) {
        return value != null && value.getYear() >= 1000 && value.getYear() <= 9999;
    }

    /** 权限错误不返回受控的客户或参数。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("检验方案 - 无操作权限, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对检验方案、关联档案和字段权限");
        }
    }

    /** 业务错误统一转换为可操作提示。 */
    private static void check(boolean condition, String reason) {
        if (!condition) {
            log.error("检验方案 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }
}
