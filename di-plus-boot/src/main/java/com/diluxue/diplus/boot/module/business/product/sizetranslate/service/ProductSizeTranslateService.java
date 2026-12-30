package com.diluxue.diplus.boot.module.business.product.sizetranslate.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.diluxue.diplus.boot.module.business.product.sizetranslate.dao.ProductSizeTranslateDao;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.query.ProductSizeTranslateQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.entity.ProductSizeTranslateEntity;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateVO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateExcelVO;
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

/**
 * 码制翻译授权查询与版本化维护。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductSizeTranslateService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "productSizeTranslate";
    private final ProductSizeTranslateDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final ProductSkuService skus;
    private final ProductItemService items;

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
    private LambdaQueryWrapper<ProductSizeTranslateEntity> conditions(ProductSizeTranslateQueryDTO query, Map<Long, String> stores, Map<Long, String> types) {
        // 禁止请求自定义排序，表头排序已由静态映射处理。
        query.setSortItemList(null);
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        return wrapper;
    }

    /** 校验页码与筛选权限，返回同一条件的记录和总数。 */
    public PageResult<ProductSizeTranslateVO> queryPage(ProductSizeTranslateQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查页码和页大小");
        // 避免逐行查询关联资料。
        var stores = Map.<Long, String>of();
        var types = Map.<Long, String>of();
        var filter = conditions(query, stores, types);
        Page<ProductSizeTranslateEntity> page = dao.selectPage(PageUtil.convert2PageQuery(query), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), stores, types, false));
    }

    /** 与列表采用相同授权边界，详情额外允许管理员查看审计身份。 */
    public ProductSizeTranslateVO queryDetail(Long id) {
        var stores = Map.<Long, String>of();
        var types = Map.<Long, String>of();
        var filter = conditions(new ProductSizeTranslateQueryDTO(), stores, types);
        var row = dao.selectOne(filter.eq(ProductSizeTranslateEntity::getId, id));
        check(row != null, "参数不存在或无权读取");
        return views(List.of(row), stores, types, true).getFirst();
    }

    /** 审计姓名和动态字段按本页主键批量装配。 */
    private List<ProductSizeTranslateVO> views(List<ProductSizeTranslateEntity> rows, Map<Long, String> stores, Map<Long, String> types, boolean detail) {
        var result = BeanUtil.copyList(rows, ProductSizeTranslateVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 导出全部命中行，沿用旧端单次上限，超限不截断。 */
    public ProductSizeTranslateExcelVO.Sheet exportRows(ProductSizeTranslateQueryDTO query) {
        var stores = Map.<Long, String>of();
        var types = Map.<Long, String>of();
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(query, stores, types));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        var values = views(source, stores, types, false);
        var rows = values.stream().map(v -> {
            // 只输出授权的可读文本，不导出人员主键。
            var result = new ProductSizeTranslateExcelVO();
            result.setSizeCode(v.getSizeCode());
            result.setTranslation(v.getTranslation());
            result.setAddNumber(v.getAddNumber() ? "是" : "否");
            result.setAddClothingNotes(v.getAddClothingNotes() ? "是" : "否");
            result.setCreateTime(Objects.toString(v.getCreateTime(), null));
            result.setUpdateTime(Objects.toString(v.getUpdateTime(), null));
            result.setCreateByName(v.getCreateByName());
            result.setUpdateByName(v.getUpdateByName());
            return result;
        }).toList();
        return new ProductSizeTranslateExcelVO.Sheet(rows, dynamicColumns(design.schema(RESOURCE), values));
    }

    /** 只追加启用、授权且在公司列表展示的列，字典及人员按显示名导出。 */
    static List<ExcelUtil.DynamicColumn> dynamicColumns(PageDesignService.Schema schema, List<ProductSizeTranslateVO> values) {
        return PageWorkbook.reportColumns(schema).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
    }

    /** 去除编码和文本两端空白，避免空格绕过业务键校验。 */
    private void normalize(ProductSizeTranslateEntity row) {
        row.setSizeCode(StringUtils.stripToNull(row.getSizeCode()));
        row.setTranslation(StringUtils.stripToNull(row.getTranslation()));
    }

    /** 新增和动态列在同一事务，业务键冲突由数据库最终拒绝。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_TRANSLATE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增码制翻译")
    public String create(ProductSizeTranslateAddDTO input) {
        log.info("码制翻译新增，操作人 {}", RequestUtil.getRequestUserId());
        // 必填列与可选列分别校验新增填写和原字段查看权。
        var row = BeanUtil.copy(input, ProductSizeTranslateEntity.class);
        view(RESOURCE, "sizeCode");
        view(RESOURCE, "translation");
        view(RESOURCE, "addNumber");
        view(RESOURCE, "addClothingNotes");
        normalize(row);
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
    private ProductSizeTranslateEntity lock(Long id, Integer version) {
        var row = dao.selectOne(Wrappers.lambdaQuery(ProductSizeTranslateEntity.class).eq(ProductSizeTranslateEntity::getId, id).last("FOR UPDATE"));
        check(row != null && row.getVersion().equals(version), "参数已变更或不可访问，请刷新");
        return row;
    }

    /** 仅写当前授权且实际变化的字段，动态值变化也推进版本。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_TRANSLATE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改码制翻译")
    public void update(ProductSizeTranslateUpdateDTO input) {
        log.info("码制翻译修改，主键 {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, ProductSizeTranslateUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, ProductSizeTranslateEntity.class);
        normalize(row);
        var patch = Wrappers.lambdaUpdate(ProductSizeTranslateEntity.class).eq(ProductSizeTranslateEntity::getId, old.getId())
                .eq(ProductSizeTranslateEntity::getVersion, old.getVersion());
        patch.set(!Objects.equals(old.getSizeCode(), row.getSizeCode()), ProductSizeTranslateEntity::getSizeCode, row.getSizeCode());
        patch.set(!Objects.equals(old.getTranslation(), row.getTranslation()), ProductSizeTranslateEntity::getTranslation, row.getTranslation());
        patch.set(!Objects.equals(old.getAddNumber(), row.getAddNumber()), ProductSizeTranslateEntity::getAddNumber, row.getAddNumber());
        patch.set(!Objects.equals(old.getAddClothingNotes(), row.getAddClothingNotes()), ProductSizeTranslateEntity::getAddClothingNotes, row.getAddClothingNotes());
        // 动态值失败回滚整次编辑。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        patch.set(ProductSizeTranslateEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new ProductSizeTranslateEntity(), patch) == 1, "参数已变更，请刷新");
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "编码已存在");
        }
    }

    /** 删除已校验的单一版本，保留历史记录。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_TRANSLATE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除码制翻译")
    public void delete(ProductSizeTranslateUpdateDTO.Action input) {
        var old = lock(input.getId(), input.getVersion());
        RequestUtil.verifyCurrentSession();
        check(dao.update(new ProductSizeTranslateEntity(), Wrappers.lambdaUpdate(ProductSizeTranslateEntity.class)
                .eq(ProductSizeTranslateEntity::getId, old.getId()).eq(ProductSizeTranslateEntity::getVersion, old.getVersion())
                .set(ProductSizeTranslateEntity::getDeleted, true).set(ProductSizeTranslateEntity::getVersion, old.getVersion() + 1)) == 1, "删除失败，请刷新");
    }

    /** 复核授权规格和款码，严格按款码编码取同一公司唯一译文。 */
    public ProductSizeTranslateVO.Result resolve(ProductSizeTranslateQueryDTO.Lookup input) {
        view(RESOURCE, "sizeCode", "translation", "addNumber", "addClothingNotes");
        view("productBarcode", "itemId", "itemSizeId", "disabledFlag", "barcodeApprovedFlag");
        view("productItem", "code", "sizes", "disabledFlag");
        view("productItemSize", "disabledFlag");
        RequestUtil.requireOpenRoute("GET /openapi/product/barcode/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        // 来源必须是同一款的已审核且可用条码。
        var sku = skus.queryBarcode(input.getSkuId());
        check(Boolean.FALSE.equals(sku.getDisabledFlag()) && Boolean.TRUE.equals(sku.getBarcodeApprovedFlag())
                && sku.getItemId() != null && sku.getItemSizeId() != null, "请选用已审核的有效条码");
        var item = items.queryDetail(sku.getItemId(), null);
        check(Boolean.FALSE.equals(item.getDisabledFlag()) && item.getSizes() != null, "款号不可用");
        var size = item.getSizes().stream().filter(s -> sku.getItemSizeId().equals(s.getId())
                && Boolean.FALSE.equals(s.getDisabledFlag())).findFirst().orElseThrow(
                        () -> new BusinessException(UserErrorCode.PARAM_ERROR, "规格对应的尺码已移除或停用"));
        var rule = dao.selectOne(Wrappers.lambdaQuery(ProductSizeTranslateEntity.class)
                .eq(ProductSizeTranslateEntity::getSizeCode, size.getCode()));
        check(rule != null, "未设置该尺码编码的译文");
        return new ProductSizeTranslateVO.Result(translate(rule, input.getClothingNotes()));
    }

    /** 旧码的数字仅按开关保留，加服饰备注时不得静默漏印。 */
    static String translate(ProductSizeTranslateEntity rule, String notes) {
        check(!rule.getAddClothingNotes() || StringUtils.isNotBlank(notes), "该尺码需填写服饰备注");
        String prefix = rule.getAddNumber() ? rule.getSizeCode() : rule.getSizeCode().replaceAll("[0-9]", "");
        return (prefix + " " + (rule.getAddClothingNotes() ? notes.strip() : "") + rule.getTranslation()).strip();
    }

    /** 仅公开码制翻译对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.productSizeTranslate);
    }

    /**
     * 复核码制翻译的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("码制翻译 - 复核引用范围, size: {}", ids.size());
        // 标准尺码、尺码组、款码均不等同于码制翻译记录。
        if (module != PageModule.productSizeTranslate) {
            log.error("码制翻译 - 引用来源未登记, module: {}", module);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (ids.isEmpty()) return List.of();
        // 复用原详情入口的固定条件，按真实翻译记录主键过滤，不按尺码文本查找。
        var query = conditions(new ProductSizeTranslateQueryDTO(), Map.of(), Map.of())
                .select(ProductSizeTranslateEntity::getId).in(ProductSizeTranslateEntity::getId, ids);
        // 实体逻辑删除条件由映射器统一执行。
        return dao.selectList(query).stream().map(ProductSizeTranslateEntity::getId).toList();
    }
}
