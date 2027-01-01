package com.diluxue.diplus.boot.module.business.annual.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualPlanDao;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import static com.diluxue.diplus.boot.module.business.annual.service.AnnualAccess.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.*;

/**
 * 企划所用的款号分类、系列、季节、设计师和实际生成款。标签查询和写入校验沿用各来源的原有范围。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
public class AnnualSources {
    private static final Map<String, String> DICT = Map.of("productYear", "material_year", "seasonId", "product_season",
            "seriesId", "product_series", "genderId", "product_gender", "waveId", "product_wave");
    private final AnnualAccess access;
    private final AnnualPlanDao plans;
    private final ProductCategoryDao categories;
    private final ProductItemDao products;
    private final DepartmentDao departments;
    private final UserDao users;
    private final DataScopeOperations scopes;

    /** 查有效字典，主键与字典分类配对。即使值恰好相同也不能跨分类选取。 */
    static boolean available(DictDataVO row, String key) {
        return row != null && DICT.containsKey(key) && DICT.get(key).equals(row.getDictCode())
                && Boolean.FALSE.equals(row.getDictDisabledFlag()) && Boolean.FALSE.equals(row.getDisabledFlag())
                && StringUtils.isNotBlank(row.getDataLabel()) && StringUtils.isNotBlank(row.getDataValue());
    }

    /** 页面无权通读所有字典，每次只返回选定字段可用项。 */
    private boolean dictAccess(String key) {
        return DICT.containsKey(key) && access.can(PLAN, key) && granted("product:item:query")
                && access.can("productItem", key);
    }

    /** 关联标签不能越过原生款号字典路由。 */
    Map<Long, DictDataVO> dictionaries(boolean lock) {
        var keys = DICT.keySet().stream().filter(this::dictAccess).map(DICT::get).toList();
        if (keys.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/product/item/options");
        return (lock ? plans.lockOptions() : products.optionRows(keys)).stream()
                .filter(row -> keys.contains(row.getDictCode()))
                .collect(Collectors.toMap(DictDataVO::getId, Function.identity()));
    }

    /** 历史只展示当前授权的真实标签，停用字典只允许追溯。 */
    static String label(Map<Long, DictDataVO> rows, String key, Long id) {
        var row = id == null ? null : rows.get(id);
        return row == null || !row.getDictCode().equals(DICT.get(key)) ? null : row.getDataLabel();
    }

    /** 分类层级使用当前权限范围。 */
    private LambdaQueryWrapper<ProductCategoryEntity> categoryScope() {
        permit(granted("product:category:query"));
        access.view("productCategory", "name", "parentId");
        RequestUtil.requireOpenRoute("GET /openapi/product/category/list");
        return scopes.query(Wrappers.lambdaQuery(ProductCategoryEntity.class), PRODUCT_CATEGORY,
                ProductCategoryEntity::getDepartmentId);
    }

    /** 读取已授权的分类名称及父子关系。 */
    Map<Long, ProductCategoryEntity> categories(List<AnnualQuotaEntity> rows, boolean lock) {
        if (rows.isEmpty() || !granted("product:category:query") || !access.can("productCategory", "name")
                || !access.can("productCategory", "parentId")) return Map.of();
        var ids = new TreeSet<Long>();
        for (var row : rows) {
            if (row.getMiddleId() != null && access.can(PLAN, "middleId")) ids.add(row.getMiddleId());
            if (row.getCategoryId() != null && access.can(PLAN, "categoryId")) ids.add(row.getCategoryId());
        }
        if (ids.isEmpty()) return Map.of();
        var q = categoryScope().in(ProductCategoryEntity::getId, ids).orderByAsc(ProductCategoryEntity::getId);
        if (lock) q.last("FOR SHARE");
        return categories.selectList(q).stream().collect(Collectors.toMap(ProductCategoryEntity::getId, Function.identity()));
    }

    /** 只选真实系统员工账号。开放应用主体、停用、无部门或无姓名的账号均不参加分配。 */
    private LambdaQueryWrapper<UserEntity> userScope() {
        permit(granted("system:user:query"));
        access.view(BATCH, "designerId");
        access.view("systemUser", "realName");
        var q = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getDepartmentId, UserEntity::getRealName)
                .eq(UserEntity::getDeleted, 0).eq(UserEntity::getDisabledFlag, false)
                .notLikeRight(UserEntity::getUserUid, "open:").isNotNull(UserEntity::getDepartmentId)
                .inSql(UserEntity::getDepartmentId, "SELECT id FROM department WHERE deleted=0")
                .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName, "");
        return scopes.query(q, USER, UserEntity::getDepartmentId, UserEntity::getId);
    }

    /** 同时验证系统员工与其当前部门。在用部门为空时不能接收分配。 */
    Map<Long, UserEntity> staff(List<AnnualAssignmentEntity> rows, boolean lock) {
        if (!granted("system:user:query") || !access.can(BATCH, "designerId") || !access.can("systemUser", "realName")) return Map.of();
        var ids = rows.stream().map(AnnualAssignmentEntity::getDesignerId).filter(Objects::nonNull).distinct().sorted().toList();
        if (ids.isEmpty()) return Map.of();
        var q = userScope().in(UserEntity::getId, ids).orderByAsc(UserEntity::getId);
        if (lock) q.last("FOR SHARE");
        var people = users.selectList(q);
        if (people.isEmpty()) return Map.of();
        var d = Wrappers.lambdaQuery(DepartmentEntity.class).select(DepartmentEntity::getId)
                .in(DepartmentEntity::getId, people.stream().map(UserEntity::getDepartmentId).distinct().sorted().toList())
                .eq(DepartmentEntity::getDeleted, 0).orderByAsc(DepartmentEntity::getId);
        if (lock) d.last("FOR SHARE");
        var active = departments.selectList(d).stream().map(DepartmentEntity::getId).collect(Collectors.toSet());
        return people.stream().filter(p -> active.contains(p.getDepartmentId()) && StringUtils.isNotBlank(p.getRealName()))
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
    }

    /** 只能在原始人员和原始部门均匹配时继续审核或生成。 */
    static boolean sameDesigner(AnnualAssignmentEntity row, UserEntity user) {
        return user != null && Objects.equals(user.getId(), row.getDesignerId())
                && Objects.equals(user.getDepartmentId(), row.getDesignerDepartmentId())
                && Objects.equals(user.getRealName(), row.getDesignerName());
    }

    /** 新增或显式重选时建立人员快照，旧档查询不会改写。 */
    void validateStaff(List<AnnualAssignmentEntity> rows) {
        validateStaff(rows, true);
    }

    /** 工作簿预览只读复核设计师和所属部门，实际保存及审核在原事务中加共享锁。 */
    void validateStaff(List<AnnualAssignmentEntity> rows, boolean lock) {
        access.view(BATCH, "designerId", "quotaId", "itemName", "lines");
        var pool = staff(rows, lock);
        for (var row : rows) {
            var user = pool.get(row.getDesignerId());
            check(user != null && user.getRealName().length() <= 100, STALE);
            if (lock && row.getDesignerDepartmentId() == null) {
                row.setDesignerDepartmentId(user.getDepartmentId());
                row.setDesignerName(user.getRealName());
            }
            check(sameDesigner(row, user), STALE);
        }
    }

    /** 修改前核对原行仍在操作人的分类范围内。不能利用删除或改选绕过原来源权限。 */
    void priorCategories(List<AnnualQuotaEntity> original) {
        if (original.isEmpty()) return;
        var visible = categories(original, true);
        for (var row : original) {
            permit(visible.containsKey(row.getMiddleId()) && visible.containsKey(row.getCategoryId())
                    || Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag()));
        }
    }

    /** 校验分类仍为原中类下的小类，系列与季节的字典主键、标签和业务值一致。 */
    void validatePlan(AnnualPlanEntity doc, List<AnnualQuotaEntity> rows) {
        validatePlan(doc, rows, true);
    }

    /** 工作簿预览只读复核年度、季节、系列和分类，实际保存及审核在原事务中加共享锁。 */
    void validatePlan(AnnualPlanEntity doc, List<AnnualQuotaEntity> rows, boolean lock) {
        access.view(PLAN, "lines", "productYear", "seasonId", "seriesId", "middleId", "categoryId", "quantity");
        check(!rows.isEmpty() && StringUtils.isNotBlank(doc.getName()) && doc.getProductYear() != null, "请填写企划名称、年度及额度");
        var options = dictionaries(lock);
        check(options.values().stream().anyMatch(opt -> available(opt, "productYear")
                && doc.getProductYear().toString().equals(opt.getDataValue())), STALE);
        var season = doc.getSeasonId() == null ? null : options.get(doc.getSeasonId());
        check(available(season, "seasonId"), STALE);
        if (lock && doc.getSeasonValue() == null) {
            doc.setSeasonLabel(season.getDataLabel());
            doc.setSeasonValue(season.getDataValue());
        }
        check(season.getDataLabel().equals(doc.getSeasonLabel()) && season.getDataValue().equals(doc.getSeasonValue()), STALE);
        var cats = categories(rows, lock);
        for (var row : rows) {
            check(row.getQuantity() != null && row.getQuantity() > 0 && row.getQuantity() <= 99999
                    && row.getMiddleId() != null && row.getCategoryId() != null && row.getSeriesId() != null, "请填写完整额度");
            var middle = cats.get(row.getMiddleId());
            var category = cats.get(row.getCategoryId());
            check(middle != null && category != null && !middle.getId().equals(category.getId())
                    && middle.getId().equals(category.getParentId()), STALE);
            if (lock && row.getMiddleVersion() == null) row.setMiddleVersion(middle.getVersion());
            if (lock && row.getCategoryVersion() == null) row.setCategoryVersion(category.getVersion());
            check(middle.getVersion().equals(row.getMiddleVersion()) && category.getVersion().equals(row.getCategoryVersion()), STALE);
            var series = options.get(row.getSeriesId());
            check(available(series, "seriesId"), STALE);
            if (lock && row.getSeriesValue() == null) {
                row.setSeriesLabel(series.getDataLabel());
                row.setSeriesValue(series.getDataValue());
            }
            check(series.getDataValue().equals(row.getSeriesValue()) && series.getDataLabel().equals(row.getSeriesLabel()), STALE);
            if (row.getWaveId() != null) check(available(options.get(row.getWaveId()), "waveId"), STALE);
            if (row.getGenderId() != null) check(available(options.get(row.getGenderId()), "genderId"), STALE);
        }
    }

    /** 款号可见性必须同时包含公司款类、部门与本人范围，不能用分配单上的主键替代。 */
    Map<Long, String> styles(List<AnnualAssignmentEntity> rows) {
        if (!granted("product:item:query") || !access.can("productItem", "code") || !access.can(BATCH, "styleId")) return Map.of();
        var ids = rows.stream().map(AnnualAssignmentEntity::getStyleId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        var q = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId, ProductItemEntity::getCode)
                .in(ProductItemEntity::getId, ids).isNull(ProductItemEntity::getOwnerSetId);
        return products.selectList(scopes.query(q, PRODUCT_ITEM, ProductItemEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(ProductItemEntity::getId, ProductItemEntity::getCode));
    }

    /** 分配单候选仅限可见的已审核企划，用户仅按获准字段检索。 */
    List<SelectOptionVO> batchOptions(String source, String text) {
        action(BATCH, "query");
        String keyword = StringUtils.stripToNull(text);
        if ("designerId".equals(source)) {
            var q = userScope().like(keyword != null, UserEntity::getRealName, keyword).orderByAsc(UserEntity::getId);
            return users.selectList(new Page<>(1, 100, false), q).stream().map(user ->
                    new SelectOptionVO(user.getId(), user.getRealName())).toList();
        }
        permit("planId".equals(source));
        access.view(BATCH, "planId");
        access.view(PLAN, "number", "status");
        var q = access.planScope().eq(AnnualPlanEntity::getStatus, "APPROVED")
                .like(keyword != null, AnnualPlanEntity::getNumber, keyword).orderByDesc(AnnualPlanEntity::getId);
        return plans.selectList(new Page<>(1, 100, false), q).stream().map(row ->
                new SelectOptionVO(row.getId(), row.getNumber())).toList();
    }

    /** 真实中小类和字典来源。不接受任意来源名、越权父级或跨字典的关联。 */
    List<SelectOptionVO> planOptions(String source, Long parentId, String text) {
        action(PLAN, "query");
        permit(source != null && (DICT.containsKey(source) || "middleId".equals(source) || "categoryId".equals(source)));
        access.view(PLAN, source);
        String word = StringUtils.stripToNull(text);
        if (DICT.containsKey(source)) {
            permit(parentId == null && dictAccess(source));
            return dictionaries(false).values().stream().filter(row -> available(row, source))
                    .filter(row -> word == null || StringUtils.containsIgnoreCase(row.getDataLabel(), word))
                    .filter(row -> !"productYear".equals(source) || row.getDataValue().matches("[1-9][0-9]{3}"))
                    .sorted(Comparator.comparing(DictDataVO::getId)).map(row -> new SelectOptionVO(
                            "productYear".equals(source) ? Long.valueOf(row.getDataValue()) : row.getId(), row.getDataLabel())).toList();
        }
        if ("categoryId".equals(source)) {
            access.view(PLAN, "middleId");
            permit(parentId != null && categories.exists(categoryScope().eq(ProductCategoryEntity::getId, parentId)));
        } else permit(parentId == null);
        var q = categoryScope().eq(parentId != null, ProductCategoryEntity::getParentId, parentId)
                .like(word != null, ProductCategoryEntity::getName, word).orderByAsc(ProductCategoryEntity::getId);
        return categories.selectList(new Page<>(1, 100, false), q).stream().map(row ->
                new SelectOptionVO(row.getId(), row.getName())).toList();
    }
}
