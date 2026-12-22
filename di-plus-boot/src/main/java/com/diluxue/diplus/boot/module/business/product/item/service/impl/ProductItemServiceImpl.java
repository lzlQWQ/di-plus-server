package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemBrandDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemImageDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemImageUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSetPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSetSkuUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSkuAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemImageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 款号聚合事务，业务关系以锁定的主档归属和版本为准。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductItemServiceImpl extends ServiceImpl<ProductItemDao, ProductItemEntity> implements ProductItemService {

    /** 主档、子表关系和专用动作共用的权限资源。 */
    private static final String ITEM = "productItem";
    /** 规格自身价格及状态权限独立于款号默认值。 */
    private static final String SKU = "productSku";

    private final ProductItemColorDao colorDao;
    private final ProductItemSizeDao sizeDao;
    private final ProductItemBrandDao brandDao;
    private final ProductItemImageDao imageDao;
    private final ProductSetPartDao partDao;
    private final ProductSkuDao skuDao;
    private final ProductSetSkuDao mappingDao;
    private final UserDao userDao;
    private final DictService dictService;
    private final FileService fileService;
    private final BizNoUtil numbers;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;

    /** 解析当前登录人的款号范围，明细以此款号为权限主体。 */
    private ResolvedDataScope scope() {
        return resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
    }

    /** 构造不携带业务资料值的统一拒绝原因。 */
    private static BusinessException failure(UserErrorCode code, String reason) {
        BusinessException error = new BusinessException(code, reason);
        log.error("款号档案 - 业务规则拒绝, reason: {}", reason, error);
        return error;
    }

    /** 跨字段、持久化状态或归属检查失败时拒绝整笔请求。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            throw failure(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 版本不符或写入未命中时回滚，禁止覆盖并发保存的资料。 */
    private static void matched(boolean success) {
        if (!success) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "款号或规格已变更，请重新读取后操作");
        }
    }

    /** 专用操作涉及多个输入来源时额外核对读取权限。 */
    private void requireView(String resource, String... names) {
        for (String name : names) {
            if (!fields.canView(resource, name)) {
                throw failure(UserErrorCode.NO_PERMISSION, "缺少操作所需的字段查看权限");
            }
        }
    }

    /** 组合保存内建款或切换款色、款码状态时也要核对独立功能点。 */
    private void requireAction(String action) {
        if (!Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())
                && !StpAdminUtil.getLogic().hasPermission("product:item:" + action)) {
            throw failure(UserErrorCode.NO_PERMISSION, "没有该操作权限");
        }
    }

    /** 范围内查询目标款号集合，供主档、子款及父级回显共用。 */
    private Map<Long, ProductItemEntity> visible(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).in(ProductItemEntity::getId, ids);
        return index(super.list(scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)),
                ProductItemEntity::getId);
    }

    /** 将主键或唯一业务键转为索引，保持数据库排序。 */
    private static <K, T> Map<K, T> index(Collection<T> rows, Function<T, K> key) {
        Map<K, T> result = new LinkedHashMap<>();
        for (T row : rows) {
            check(result.put(key.apply(row), row) == null, "存在重复的业务关系或编码");
        }
        return result;
    }

    /** 普通款仅可独立打开，内建款须绑定可见套装并核实仍为套装成员。 */
    private ProductItemEntity target(Map<Long, ProductItemEntity> items, Long id, Long owner) {
        ProductItemEntity item = items.get(id);
        if (item == null || !Objects.equals(owner, item.getOwnerSetId())
                || (owner != null && (!items.containsKey(owner) || !items.get(owner).getSetFlag()
                || super.baseMapper.readParts(owner, false, scope()).stream().noneMatch(p -> id.equals(p.getChildItemId()))))) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "款号不存在或不在可访问范围内");
        }
        return item;
    }

    /** 识别本次需同时锁定的关联款号，已有组成在加锁后由版本再次确认。 */
    private Map<Long, ProductItemEntity> lock(Long id, Integer version, Long owner, List<ProductSetPartUpdateDTO> requested) {
        Set<Long> ids = new TreeSet<>();
        if (id != null) {
            ids.add(id);
        }
        if (owner != null) {
            ids.add(owner);
        }
        if (requested != null) {
            requested.stream().map(ProductSetPartUpdateDTO::getChildItemId).filter(Objects::nonNull).forEach(ids::add);
            if (id != null) {
                super.baseMapper.readParts(id, false, scope()).forEach(part -> ids.add(part.getChildItemId()));
            }
        }
        Map<Long, ProductItemEntity> items = ids.isEmpty() ? new LinkedHashMap<>()
                : index(super.baseMapper.lockItems(ids, scope()), ProductItemEntity::getId);
        if (items.size() != ids.size()) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "目标款号或子款已删除或超出可操作范围");
        }
        if (id != null) {
            matched(version.equals(target(items, id, owner).getVersion()));
        }
        return items;
    }

    /** 专用动作先锁定聚合根，版本检查通过后复核登录代次。 */
    private ProductItemEntity current(ProductItemActionDTO input) {
        ProductItemEntity item = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), null).get(input.getId());
        RequestUtil.verifyCurrentSession();
        return item;
    }

    /** 资料、所属明细或规格有实际变化时，带旧版本和原状态推进主档。 */
    private void persist(ProductItemEntity old, ProductItemEntity patch, LambdaUpdateWrapper<ProductItemEntity> update) {
        patch.setVersion(old.getVersion());
        update.eq(ProductItemEntity::getId, old.getId()).eq(ProductItemEntity::getDisabledFlag, old.getDisabledFlag());
        matched(super.update(patch, scopes.update(update, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)));
    }

    /** 独立动作只推进聚合根版本。 */
    private void touch(ProductItemEntity item) {
        persist(item, new ProductItemEntity(), Wrappers.lambdaUpdate(ProductItemEntity.class));
    }

    /** 查询公共款号及套装，按创建时间和主键倒序，忽略客户端传入的自定义排序。 */
    @Override
    public PageResult<ProductItemVO> queryPage(ProductItemQueryDTO query) {
        log.info("款号档案 - 分页查询, page: {}", query.getPageNum());
        query.setSortItemList(null);
        Page<?> page = PageUtil.convert2PageQuery(query);
        List<ProductItemVO> items = super.baseMapper.queryPage(page, query, scope());
        return PageUtil.convert2PageResult(page, items);
    }

    /** 加载可见款号，按关联字段权补齐明细，文件及跨档案信息按来源复核。 */
    @Override
    @Transactional(readOnly = true)
    public ProductItemVO queryDetail(Long id, Long ownerSetId) {
        log.info("款号档案 - 查询详情, itemId: {}", id);
        ProductItemEntity item = target(visible(ownerSetId == null ? List.of(id) : List.of(id, ownerSetId)), id, ownerSetId);
        ProductItemVO out = BeanUtil.copy(item, ProductItemVO.class);
        if (fields.canView(ITEM, "colors")) {
            out.setColors(BeanUtil.copyList(super.baseMapper.readColors(id, false, scope()), ProductItemColorVO.class));
        }
        if (fields.canView(ITEM, "sizes")) {
            out.setSizes(BeanUtil.copyList(super.baseMapper.readSizes(id, false, scope()), ProductItemSizeVO.class));
        }
        if (fields.canView(ITEM, "images")) {
            out.setImages(BeanUtil.copyList(super.baseMapper.readImages(id, false, scope()), ProductItemImageVO.class));
        }
        if (fields.canView(ITEM, "brands")) {
            List<ProductItemBrandVO> brands = BeanUtil.copyList(super.baseMapper.readBrands(id, false, scope()), ProductItemBrandVO.class);
            if (!brands.isEmpty() && fields.canView("productBrand", "name")) {
                List<Long> ids = brands.stream().map(ProductItemBrandVO::getBrandId).toList();
                Map<Long, ProductItemBrandVO> byId = index(super.baseMapper.queryBrandNames(ids,
                        resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)), ProductItemBrandVO::getBrandId);
                for (ProductItemBrandVO link : brands) {
                    ProductItemBrandVO brand = byId.get(link.getBrandId());
                    if (brand != null) {
                        link.setBrandName(brand.getBrandName());
                    }
                }
            }
            out.setBrands(brands);
        }
        if (fields.canView(ITEM, "skus")) {
            out.setSkus(BeanUtil.copyList(skuDao.selectList(Wrappers.lambdaQuery(ProductSkuEntity.class)
                    .eq(ProductSkuEntity::getItemId, id).orderByDesc(ProductSkuEntity::getCreateTime, ProductSkuEntity::getId)),
                    ProductSkuVO.class));
        }
        if (fields.canView(ITEM, "parts") && item.getSetFlag()) {
            List<ProductSetPartVO> links = BeanUtil.copyList(super.baseMapper.readParts(id, false, scope()), ProductSetPartVO.class);
            Map<Long, ProductItemEntity> children = visible(links.stream().map(ProductSetPartVO::getChildItemId).toList());
            for (ProductSetPartVO link : links) {
                ProductItemEntity child = children.get(link.getChildItemId());
                if (child != null && (child.getOwnerSetId() == null || id.equals(child.getOwnerSetId()))) {
                    link.setChildCode(child.getCode());
                    link.setChildName(child.getName());
                    link.setOwnerSetId(child.getOwnerSetId());
                }
            }
            out.setParts(links);
            if (fields.canView(ITEM, "mappings") && fields.canView(ITEM, "skus")) {
                Set<Long> visibleParts = links.stream().filter(p -> children.containsKey(p.getChildItemId()))
                        .map(ProductSetPartVO::getId).collect(Collectors.toSet());
                out.setMappings(BeanUtil.copyList(super.baseMapper.listMappings(id, scope()).stream()
                        .filter(m -> visibleParts.contains(m.getPartId())).toList(), ProductSetSkuVO.class));
            }
        }
        attachImages(out);
        return out;
    }

    /** 同一张文件可被多个款色复用，去重后一次批量获取。 */
    private void attachImages(ProductItemVO out) {
        Set<Long> ids = new LinkedHashSet<>();
        if (out.getImages() != null) {
            out.getImages().forEach(img -> ids.add(img.getFileId()));
        }
        if (out.getColors() != null) {
            for (ProductItemColorVO color : out.getColors()) {
                ids.add(color.getImageFileId());
                ids.add(color.getGarmentFileId());
            }
        }
        ids.remove(null);
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, FileVO> files = index(fileService.getFileListByIds(List.copyOf(ids)), FileVO::getId);
        if (out.getImages() != null) {
            out.getImages().forEach(img -> img.setFile(files.get(img.getFileId())));
        }
        if (out.getColors() != null) {
            for (ProductItemColorVO color : out.getColors()) {
                color.setImageFile(files.get(color.getImageFileId()));
                color.setGarmentFile(files.get(color.getGarmentFileId()));
            }
        }
    }

    /** 统一空白选填文本，保留合法的零值。 */
    private static String trim(String value) {
        return StringUtils.stripToNull(value);
    }

    /** 校验新增或变更的人员、分类、风格、尺码组和字典，不追改原先已选资料。 */
    private void verifyReferences(ProductItemEntity old, ProductItemEntity next) {
        if (changed(old.getCategoryId(), next.getCategoryId())) {
            check(super.baseMapper.lockCategory(next.getCategoryId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY)) != null,
                    "分类不存在或不可选");
        }
        if (changed(old.getStyleId(), next.getStyleId())) {
            check(super.baseMapper.lockStyle(next.getStyleId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_STYLE)) != null,
                    "风格不存在或不可选");
        }
        if (changed(old.getSizeGroupId(), next.getSizeGroupId())) {
            check(super.baseMapper.lockSizeGroup(next.getSizeGroupId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE_GROUP)) != null,
                    "尺码组不存在、停用或不可选");
        }
        Set<Long> employees = new TreeSet<>();
        addEmployee(employees, old.getTechnologistId(), next.getTechnologistId());
        addEmployee(employees, old.getMarkerMakerId(), next.getMarkerMakerId());
        addEmployee(employees, old.getPatternMakerId(), next.getPatternMakerId());
        addEmployee(employees, old.getDraftsmanId(), next.getDraftsmanId());
        for (Long id : employees) {
            var user = userDao.lockTarget(id, resolver.resolve(DataScopeTypeEnum.USER));
            check(user != null && !user.getDisabledFlag(), "员工不可选");
        }
        Map<String, Long> expected = new HashMap<>();
        addDictionary(expected, "product_unit", old.getUnitId(), next.getUnitId());
        addDictionary(expected, "product_season", old.getSeasonId(), next.getSeasonId());
        addDictionary(expected, "product_series", old.getSeriesId(), next.getSeriesId());
        addDictionary(expected, "product_wave", old.getWaveId(), next.getWaveId());
        addDictionary(expected, "product_gender", old.getGenderId(), next.getGenderId());
        addDictionary(expected, "product_sample_stage", old.getSampleStageId(), next.getSampleStageId());
        addDictionary(expected, "product_fabric_series", old.getFabricSeriesId(), next.getFabricSeriesId());
        if (!expected.isEmpty()) {
            for (var opt : dictService.getAll()) {
                if (Boolean.FALSE.equals(opt.getDisabledFlag()) && Boolean.FALSE.equals(opt.getDictDisabledFlag())) {
                    expected.remove(opt.getDictCode(), opt.getId());
                }
            }
            check(expected.isEmpty(), "款号字典项与所属字典不符或已停用");
        }
    }

    /** 排除未改动及主动清空的可选关系。 */
    private static boolean changed(Long previous, Long replacement) {
        return replacement != null && !replacement.equals(previous);
    }

    /** 汇总新关联员工，后续按主键去重加锁。 */
    private static void addEmployee(Set<Long> ids, Long old, Long next) {
        if (changed(old, next)) {
            ids.add(next);
        }
    }

    /** 字典按期望所属编码和真实主键同时验证。 */
    private static void addDictionary(Map<String, Long> map, String code, Long old, Long next) {
        if (changed(old, next)) {
            map.put(code, next);
        }
    }

    /** 初始化建档归属与状态；独立新款、套装与内建款共用。 */
    private void insertItem(ProductItemEntity item) {
        item.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        item.setSetFlag(Boolean.TRUE.equals(item.getSetFlag()));
        item.setSplitBrandFlag(Boolean.TRUE.equals(item.getSplitBrandFlag()));
        item.setDisabledFlag(false);
        item.setVersion(0);
        matched(super.save(item));
    }

    /** 新增款号与所选明细，全部明细检查失败时一并回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long create(ProductItemAddDTO input) {
        ProductItemEntity item = BeanUtil.copy(input, ProductItemEntity.class);
        normalize(item);
        Map<Long, ProductItemEntity> children = lock(null, null, null, input.getParts());
        verifyReferences(new ProductItemEntity(), item);
        RequestUtil.verifyCurrentSession();
        insertItem(item);
        log.info("款号档案 - 创建, itemId: {}", item.getId());
        syncDetails(item, BeanUtil.copy(input, ProductItemUpdateDTO.class), children, List.of(), false);
        return item.getId();
    }

    /** 修改时复用业务字段过滤结果，校验组合不可改配和换组条件，并推进一次聚合版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(ProductItemUpdateDTO input) {
        log.info("款号档案 - 编辑, itemId: {}", input.getId());
        Map<Long, ProductItemEntity> locked = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), input.getParts());
        ProductItemEntity old = locked.get(input.getId());
        ProductItemUpdateDTO merged = fields.merge(BeanUtil.copy(old, ProductItemUpdateDTO.class), input);
        ProductItemEntity item = BeanUtil.copy(merged, ProductItemEntity.class);
        item.setDisabledFlag(old.getDisabledFlag());
        normalize(item);
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        boolean groupChanged = !Objects.equals(item.getSizeGroupId(), old.getSizeGroupId());
        check(item.getSetFlag() != null && item.getSplitBrandFlag() != null, "款号类型及品牌规则不可清空");
        check(item.getOwnerSetId() == null || !item.getSetFlag(), "内建款不能再设为套装");
        if (!skus.isEmpty()) {
            check(!groupChanged && old.getCode().equals(item.getCode()) && old.getSetFlag().equals(item.getSetFlag())
                    && old.getSplitBrandFlag().equals(item.getSplitBrandFlag()), "已有规格，不能更换款号、类型、品牌规则或尺码组");
        }
        if (old.getSetFlag() && !item.getSetFlag()) {
            check(super.baseMapper.readParts(old.getId(), false, scope()).isEmpty(), "请先移除全部组成");
        }
        verifyReferences(old, item);
        RequestUtil.verifyCurrentSession();
        boolean changed = syncDetails(item, merged, locked, skus, groupChanged);
        saveChanges(old, item, changed);
    }


    /** 同一表单中的关系整组同步，未提交的组始终保留，显式空数组清空。 */
    private boolean syncDetails(ProductItemEntity item, ProductItemUpdateDTO form, Map<Long, ProductItemEntity> children,
                                List<ProductSkuEntity> skus, boolean groupChanged) {
        boolean changed = false;
        if (form.getBrands() != null) {
            changed |= syncBrands(item, form.getBrands(), skus);
        }
        if (form.getColors() != null) {
            changed |= syncColors(item, form.getColors(), skus);
        }
        if (form.getSizes() != null) {
            changed |= syncSizes(item, form.getSizes(), skus, groupChanged);
        } else if (groupChanged) {
            check(super.baseMapper.readSizes(item.getId(), false, scope()).stream().noneMatch(s -> s.getSizeId() != null),
                    "换组须先移除原组来源款码或重新选取");
        }
        if (form.getImages() != null) {
            changed |= syncImages(item, form.getImages());
        }
        if (form.getParts() != null) {
            changed |= syncParts(item, form.getParts(), children, skus);
        }
        return changed;
    }

    /** 每条来源仅在新增或重新选择时按新范围检查，原始款色已保存的实际资料不追改。 */
    private void validateColor(ProductItemColorEntity old, ProductItemColorEntity row, List<ProductSkuEntity> skus) {
        if (changed(old.getColorId(), row.getColorId())) {
            check(super.baseMapper.lockColor(row.getColorId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR)) != null,
                    "标准色未审核、停用或不可选");
        }
        check((row.getLiningColorCode() == null) == (row.getLiningColorName() == null), "内胆色号和色名须同时填写或清空");
        for (ProductSkuEntity sku : skus) {
            if (sku.getItemColorId().equals(old.getId())) {
                check(row.getCode().equals(old.getCode()) && Objects.equals(row.getColorId(), old.getColorId()),
                        "规格已引用的款色不可变更编码或来源");
                check(!row.getDisabledFlag() || sku.getDisabledFlag(), "请先停用引用此款色的规格");
            }
        }
    }

    /** 来源尺码须仍在当前选组，换组不影响手工录入行。 */
    private void validateSize(ProductItemEntity item, ProductItemSizeEntity old, ProductItemSizeEntity row,
                              List<ProductSkuEntity> skus, boolean groupChanged) {
        if (row.getSizeId() != null && (groupChanged || changed(old.getSizeId(), row.getSizeId()))) {
            check(item.getSizeGroupId() != null
                    && super.baseMapper.lockSizeGroup(item.getSizeGroupId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE_GROUP)) != null
                    && super.baseMapper.lockSize(row.getSizeId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE), item.getSizeGroupId()) != null,
                    "来源尺码须属于当前可用尺码组");
        }
        for (ProductSkuEntity sku : skus) {
            if (sku.getItemSizeId().equals(old.getId())) {
                check(row.getCode().equals(old.getCode()) && Objects.equals(row.getSizeId(), old.getSizeId()),
                        "规格已引用的款码不可变更编码或来源");
                check(!row.getDisabledFlag() || sku.getDisabledFlag(), "请先停用引用此款码的规格");
            }
        }
    }

    /** 款色或款码启停独立校验功能与字段权，无权且未提交时保留原状态。 */
    private boolean detailStatus(Boolean previous, Boolean next, String resource) {
        boolean old = Boolean.TRUE.equals(previous);
        if (next == null || next == old) {
            return old;
        }
        requireAction("status");
        fields.requireEdit(resource, "disabledFlag");
        return next;
    }

    /** 图片必须引用真实可用的文件记录，不接受客户端拼接的文件路径。 */
    private void verifyFiles(Set<Long> ids) {
        ids.remove(null);
        if (!ids.isEmpty()) {
            List<FileVO> files = fileService.getFileListByIds(List.copyOf(ids));
            check(files.size() == ids.size(), "图片文件不存在或已删除");
        }
    }

    /** 新增内建子款与组成在同一事务，不能通过引用关系改写其他款号。 */
    private Long resolveChild(ProductItemEntity item, ProductSetPartUpdateDTO input, Map<Long, ProductItemEntity> children) {
        if (input.getChildItemId() != null) {
            ProductItemEntity child = children.get(input.getChildItemId());
            check(child != null && !child.getSetFlag() && !child.getId().equals(item.getId())
                    && (child.getOwnerSetId() == null || child.getOwnerSetId().equals(item.getId())), "不能自引、嵌套套装或借用其他内建款");
            return child.getId();
        }
        requireAction("add");
        fields.requireEdit(ITEM, "code");
        fields.requireEdit(ITEM, "name");
        check(input.getId() == null && trim(input.getChildCode()) != null && trim(input.getChildName()) != null,
                "内建款须指定新款号与款名");
        ProductItemEntity child = new ProductItemEntity();
        child.setOwnerSetId(item.getId());
        child.setCode(trim(input.getChildCode()));
        child.setName(trim(input.getChildName()));
        insertItem(child);
        return child.getId();
    }

    /** 删除组成时清理映射并使仅属于该套装的内建款退出使用。 */
    private void detach(ProductSetPartEntity part, ProductItemEntity child) {
        for (ProductSetSkuEntity link : super.baseMapper.listMappings(part.getSetItemId(), scope())) {
            if (link.getPartId().equals(part.getId())) {
                fields.requireEdit(ITEM, "mappings");
                setMappingsDeleted(link, true);
            }
        }
        if (child.getOwnerSetId() != null) {
            requireAction("delete");
            check(super.baseMapper.lockSkus(List.of(child.getId()), scope()).stream().allMatch(ProductSkuEntity::getDisabledFlag),
                    "请先停用内建款的启用规格");
            retire(child);
        }
    }

    /** 归属与乐观锁联合限制逻辑删除。 */
    private void retire(ProductItemEntity item) {
        matched(super.baseMapper.retireItem(item.getId(), item.getVersion(),
                RequestUtil.getRequestUserId(), DateUtil.now(), scope()) == 1);
    }

    /** 不允许删除已生成规格或仍被套装引用的档案。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void delete(ProductItemActionDTO input) {
        log.info("款号档案 - 删除, itemId: {}", input.getId());
        ProductItemEntity item = current(input);
        check(item.getOwnerSetId() == null, "内建款请从套装组成移除");
        check(super.baseMapper.lockSkus(List.of(item.getId()), scope()).isEmpty(), "已生成规格的款号不能删除");
        check(!partDao.exists(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                .eq(ProductSetPartEntity::getSetItemId, item.getId()).or().eq(ProductSetPartEntity::getChildItemId, item.getId())),
                "请先移除套装组成或取消套装引用");
        for (var row : super.baseMapper.readColors(item.getId(), false, scope())) {
            setColorsDeleted(row, true);
        }
        for (var row : super.baseMapper.readSizes(item.getId(), false, scope())) {
            setSizesDeleted(row, true);
        }
        for (var row : super.baseMapper.readImages(item.getId(), false, scope())) {
            setImagesDeleted(row, true);
        }
        for (var row : super.baseMapper.readBrands(item.getId(), false, scope())) {
            setBrandsDeleted(row, true);
        }
        retire(item);
    }

    /** 切换主档状态前核实该款所有有效规格均已停用。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateStatus(ProductItemActionDTO input) {
        log.info("款号档案 - 切换状态, itemId: {}", input.getId());
        fields.requireEdit(ITEM, "disabledFlag");
        ProductItemEntity item = current(input);
        check(input.getDisabledFlag() != null, "缺少目标状态");
        if (item.getDisabledFlag().equals(input.getDisabledFlag())) {
            return;
        }
        if (input.getDisabledFlag()) {
            check(super.baseMapper.lockSkus(List.of(item.getId()), scope()).stream().allMatch(ProductSkuEntity::getDisabledFlag),
                    "请先停用该款的全部规格");
        }
        ProductItemEntity patch = new ProductItemEntity();
        patch.setDisabledFlag(input.getDisabledFlag());
        persist(item, patch, Wrappers.lambdaUpdate(ProductItemEntity.class));
    }


    /** 去除款号和其他文本的首尾空白，选填空串统一落库为 NULL。 */
    private static void normalize(ProductItemEntity row) {
        row.setCode(trim(row.getCode()));
        row.setName(trim(row.getName()));
        row.setNameEn(trim(row.getNameEn()));
        row.setNameTw(trim(row.getNameTw()));
        row.setNameVi(trim(row.getNameVi()));
        row.setNameJa(trim(row.getNameJa()));
        row.setDesignNo(trim(row.getDesignNo()));
        row.setDesigner(trim(row.getDesigner()));
        row.setDesignDescription(trim(row.getDesignDescription()));
        row.setTheme(trim(row.getTheme()));
        row.setComposition1(trim(row.getComposition1()));
        row.setComposition2(trim(row.getComposition2()));
        row.setComposition3(trim(row.getComposition3()));
        row.setWashing(trim(row.getWashing()));
        row.setExecutionStandard(trim(row.getExecutionStandard()));
        row.setSafetyCategory(trim(row.getSafetyCategory()));
        row.setDescription(trim(row.getDescription()));
        row.setReferenceUrl(trim(row.getReferenceUrl()));
        row.setRemark(trim(row.getRemark()));
        check(row.getCode() != null && row.getName() != null, "款号与款名不能为空");
    }

    /** 仅更新实际变化的主表列，子项单独变更也须推进主档版本。 */
    private void saveChanges(ProductItemEntity old, ProductItemEntity row, boolean changed) {
        var update = Wrappers.lambdaUpdate(ProductItemEntity.class);
        if (!Objects.equals(old.getCode(), row.getCode())) {
            update.set(ProductItemEntity::getCode, row.getCode());
            changed = true;
        }
        if (!Objects.equals(old.getName(), row.getName())) {
            update.set(ProductItemEntity::getName, row.getName());
            changed = true;
        }
        if (!Objects.equals(old.getNameEn(), row.getNameEn())) {
            update.set(ProductItemEntity::getNameEn, row.getNameEn());
            changed = true;
        }
        if (!Objects.equals(old.getNameTw(), row.getNameTw())) {
            update.set(ProductItemEntity::getNameTw, row.getNameTw());
            changed = true;
        }
        if (!Objects.equals(old.getNameVi(), row.getNameVi())) {
            update.set(ProductItemEntity::getNameVi, row.getNameVi());
            changed = true;
        }
        if (!Objects.equals(old.getNameJa(), row.getNameJa())) {
            update.set(ProductItemEntity::getNameJa, row.getNameJa());
            changed = true;
        }
        if (!Objects.equals(old.getSetFlag(), row.getSetFlag())) {
            update.set(ProductItemEntity::getSetFlag, row.getSetFlag());
            changed = true;
        }
        if (!Objects.equals(old.getSplitBrandFlag(), row.getSplitBrandFlag())) {
            update.set(ProductItemEntity::getSplitBrandFlag, row.getSplitBrandFlag());
            changed = true;
        }
        if (!Objects.equals(old.getCategoryId(), row.getCategoryId())) {
            update.set(ProductItemEntity::getCategoryId, row.getCategoryId());
            changed = true;
        }
        if (!Objects.equals(old.getStyleId(), row.getStyleId())) {
            update.set(ProductItemEntity::getStyleId, row.getStyleId());
            changed = true;
        }
        if (!Objects.equals(old.getDesignNo(), row.getDesignNo())) {
            update.set(ProductItemEntity::getDesignNo, row.getDesignNo());
            changed = true;
        }
        if (!Objects.equals(old.getDesigner(), row.getDesigner())) {
            update.set(ProductItemEntity::getDesigner, row.getDesigner());
            changed = true;
        }
        if (!Objects.equals(old.getDesignDescription(), row.getDesignDescription())) {
            update.set(ProductItemEntity::getDesignDescription, row.getDesignDescription());
            changed = true;
        }
        if (!Objects.equals(old.getUnitId(), row.getUnitId())) {
            update.set(ProductItemEntity::getUnitId, row.getUnitId());
            changed = true;
        }
        if (!Objects.equals(old.getProductYear(), row.getProductYear())) {
            update.set(ProductItemEntity::getProductYear, row.getProductYear());
            changed = true;
        }
        if (!Objects.equals(old.getSeasonId(), row.getSeasonId())) {
            update.set(ProductItemEntity::getSeasonId, row.getSeasonId());
            changed = true;
        }
        if (!Objects.equals(old.getSeriesId(), row.getSeriesId())) {
            update.set(ProductItemEntity::getSeriesId, row.getSeriesId());
            changed = true;
        }
        if (!Objects.equals(old.getWaveId(), row.getWaveId())) {
            update.set(ProductItemEntity::getWaveId, row.getWaveId());
            changed = true;
        }
        if (!Objects.equals(old.getGenderId(), row.getGenderId())) {
            update.set(ProductItemEntity::getGenderId, row.getGenderId());
            changed = true;
        }
        if (!Objects.equals(old.getTheme(), row.getTheme())) {
            update.set(ProductItemEntity::getTheme, row.getTheme());
            changed = true;
        }
        if (!Objects.equals(old.getSampleStageId(), row.getSampleStageId())) {
            update.set(ProductItemEntity::getSampleStageId, row.getSampleStageId());
            changed = true;
        }
        if (!Objects.equals(old.getSizeGroupId(), row.getSizeGroupId())) {
            update.set(ProductItemEntity::getSizeGroupId, row.getSizeGroupId());
            changed = true;
        }
        if (!Objects.equals(old.getProductionType(), row.getProductionType())) {
            update.set(ProductItemEntity::getProductionType, row.getProductionType());
            changed = true;
        }
        if (!Objects.equals(old.getTechnologistId(), row.getTechnologistId())) {
            update.set(ProductItemEntity::getTechnologistId, row.getTechnologistId());
            changed = true;
        }
        if (!Objects.equals(old.getMarkerMakerId(), row.getMarkerMakerId())) {
            update.set(ProductItemEntity::getMarkerMakerId, row.getMarkerMakerId());
            changed = true;
        }
        if (!Objects.equals(old.getPatternMakerId(), row.getPatternMakerId())) {
            update.set(ProductItemEntity::getPatternMakerId, row.getPatternMakerId());
            changed = true;
        }
        if (!Objects.equals(old.getDraftsmanId(), row.getDraftsmanId())) {
            update.set(ProductItemEntity::getDraftsmanId, row.getDraftsmanId());
            changed = true;
        }
        if (!sameAmount(old.getProductionMinutes(), row.getProductionMinutes())) {
            update.set(ProductItemEntity::getProductionMinutes, row.getProductionMinutes());
            changed = true;
        }
        if (!Objects.equals(old.getFabricSeriesId(), row.getFabricSeriesId())) {
            update.set(ProductItemEntity::getFabricSeriesId, row.getFabricSeriesId());
            changed = true;
        }
        if (!Objects.equals(old.getComposition1(), row.getComposition1())) {
            update.set(ProductItemEntity::getComposition1, row.getComposition1());
            changed = true;
        }
        if (!Objects.equals(old.getComposition2(), row.getComposition2())) {
            update.set(ProductItemEntity::getComposition2, row.getComposition2());
            changed = true;
        }
        if (!Objects.equals(old.getComposition3(), row.getComposition3())) {
            update.set(ProductItemEntity::getComposition3, row.getComposition3());
            changed = true;
        }
        if (!Objects.equals(old.getWashing(), row.getWashing())) {
            update.set(ProductItemEntity::getWashing, row.getWashing());
            changed = true;
        }
        if (!Objects.equals(old.getExecutionStandard(), row.getExecutionStandard())) {
            update.set(ProductItemEntity::getExecutionStandard, row.getExecutionStandard());
            changed = true;
        }
        if (!Objects.equals(old.getSafetyCategory(), row.getSafetyCategory())) {
            update.set(ProductItemEntity::getSafetyCategory, row.getSafetyCategory());
            changed = true;
        }
        if (!Objects.equals(old.getDescription(), row.getDescription())) {
            update.set(ProductItemEntity::getDescription, row.getDescription());
            changed = true;
        }
        if (!Objects.equals(old.getReferenceUrl(), row.getReferenceUrl())) {
            update.set(ProductItemEntity::getReferenceUrl, row.getReferenceUrl());
            changed = true;
        }
        if (!Objects.equals(old.getRemark(), row.getRemark())) {
            update.set(ProductItemEntity::getRemark, row.getRemark());
            changed = true;
        }
        if (!sameAmount(old.getTagPrice(), row.getTagPrice())) {
            update.set(ProductItemEntity::getTagPrice, row.getTagPrice());
            changed = true;
        }
        if (!sameAmount(old.getOutPrice(), row.getOutPrice())) {
            update.set(ProductItemEntity::getOutPrice, row.getOutPrice());
            changed = true;
        }
        if (!sameAmount(old.getCostPrice(), row.getCostPrice())) {
            update.set(ProductItemEntity::getCostPrice, row.getCostPrice());
            changed = true;
        }
        if (!sameAmount(old.getProcessingPrice(), row.getProcessingPrice())) {
            update.set(ProductItemEntity::getProcessingPrice, row.getProcessingPrice());
            changed = true;
        }
        if (!sameAmount(old.getDevelopmentPrice(), row.getDevelopmentPrice())) {
            update.set(ProductItemEntity::getDevelopmentPrice, row.getDevelopmentPrice());
            changed = true;
        }
        if (!sameAmount(old.getBulkPrice(), row.getBulkPrice())) {
            update.set(ProductItemEntity::getBulkPrice, row.getBulkPrice());
            changed = true;
        }
        if (changed) {
            persist(old, new ProductItemEntity(), update);
        }
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销款号品牌，避免抢占历史唯一键。 */
    private void setBrandsDeleted(ProductItemBrandEntity row, boolean deleted) {
        matched(super.baseMapper.changeBrandsDeleted(row.getId(), row.getItemId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
        row.setPrimaryFlag(false);
    }

    /** 按款号品牌唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncBrands(ProductItemEntity item, List<ProductItemBrandUpdateDTO> forms, List<ProductSkuEntity> skus) {
        Long owner = item.getId();
        List<ProductItemBrandEntity> existing = super.baseMapper.readBrands(owner, false, scope());
        Map<Long, ProductItemBrandEntity> active = index(existing, ProductItemBrandEntity::getId);
        Map<Long, ProductItemBrandEntity> history = index(super.baseMapper.readBrands(owner, true, scope()), ProductItemBrandEntity::getBrandId);
        List<ProductItemBrandEntity> requested = new ArrayList<>();
        for (ProductItemBrandUpdateDTO form : forms) {
            ProductItemBrandEntity row = BeanUtil.copy(form, ProductItemBrandEntity.class);
            row.setItemId(owner);
            row.setPrimaryFlag(Boolean.TRUE.equals(row.getPrimaryFlag()));
            ProductItemBrandEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款号品牌行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getBrandId().equals(old.getBrandId()), "不能改配款号品牌关系，请移除后重新添加");
            }
            if (old == null) {
                old = new ProductItemBrandEntity();
            }
            if (old.getId() == null) {
                check(super.baseMapper.lockBrand(row.getBrandId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)) != null,
                        "品牌已停用或不可选");
            }
            requested.add(row);
        }
        check(requested.stream().filter(ProductItemBrandEntity::getPrimaryFlag).count() == (requested.isEmpty() ? 0 : 1), "已选品牌须指定一个主品牌");
        Map<Long, ProductItemBrandEntity> submitted = index(requested, ProductItemBrandEntity::getBrandId);
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemBrandId())), "规格已经引用款号品牌，不能移除");
            setBrandsDeleted(removed, true);
            history.put(removed.getBrandId(), removed);
        }
        requested.sort(Comparator.comparing(ProductItemBrandEntity::getPrimaryFlag));
        Map<Long, ProductItemBrandEntity> current = index(existing, ProductItemBrandEntity::getId);
        for (var row : requested) {
            ProductItemBrandEntity old = row.getId() == null ? history.get(row.getBrandId()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(brandDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setBrandsDeleted(old, false);
                changed = true;
            }
            changed |= updateBrands(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的款号品牌列。 */
    private boolean updateBrands(ProductItemBrandEntity old, ProductItemBrandEntity row) {
        var update = Wrappers.lambdaUpdate(ProductItemBrandEntity.class)
                .eq(ProductItemBrandEntity::getId, old.getId()).eq(ProductItemBrandEntity::getItemId, old.getItemId());
        update.eq(ProductItemBrandEntity::getPrimaryFlag, old.getPrimaryFlag());
        boolean changed = false;
        if (!Objects.equals(old.getPrimaryFlag(), row.getPrimaryFlag())) {
            update.set(ProductItemBrandEntity::getPrimaryFlag, row.getPrimaryFlag());
            changed = true;
        }
        if (changed) {
            ProductItemBrandEntity patch = new ProductItemBrandEntity();
            patch.setVersion(old.getVersion());
            matched(brandDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销款号图片，避免抢占历史唯一键。 */
    private void setImagesDeleted(ProductItemImageEntity row, boolean deleted) {
        matched(super.baseMapper.changeImagesDeleted(row.getId(), row.getItemId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /** 按款号图片唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncImages(ProductItemEntity item, List<ProductItemImageUpdateDTO> forms) {
        Long owner = item.getId();
        List<ProductItemImageEntity> existing = super.baseMapper.readImages(owner, false, scope());
        Map<Long, ProductItemImageEntity> active = index(existing, ProductItemImageEntity::getId);
        Map<Long, ProductItemImageEntity> history = index(super.baseMapper.readImages(owner, true, scope()), ProductItemImageEntity::getFileId);
        List<ProductItemImageEntity> requested = new ArrayList<>();
        Set<Long> files = new HashSet<>();
        for (ProductItemImageUpdateDTO form : forms) {
            ProductItemImageEntity row = BeanUtil.copy(form, ProductItemImageEntity.class);
            row.setItemId(owner);
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            ProductItemImageEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款号图片行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getFileId().equals(old.getFileId()), "不能改配款号图片关系，请移除后重新添加");
            }
            if (old == null) {
                old = new ProductItemImageEntity();
            }
            files.add(row.getFileId());
            requested.add(row);
        }
        verifyFiles(files);
        check(requested.stream().filter(r -> ProductImageTypeEnum.FRONT.equalsValue(r.getImageType())).count() <= 1
                && requested.stream().filter(r -> ProductImageTypeEnum.BACK.equalsValue(r.getImageType())).count() <= 1,
                "正面和背面各允许一张图片");
        Map<Long, ProductItemImageEntity> submitted = index(requested, ProductItemImageEntity::getFileId);
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            setImagesDeleted(removed, true);
            history.put(removed.getFileId(), removed);
        }
        for (var image : existing) {
            var desired = submitted.get(image.getFileId());
            if (desired != null && desired.getId() != null && !image.getImageType().equals(desired.getImageType())) {
                setImagesDeleted(image, true);
                desired.setId(null);
                history.put(image.getFileId(), image);
            }
        }
        Map<Long, ProductItemImageEntity> current = index(existing, ProductItemImageEntity::getId);
        for (var row : requested) {
            ProductItemImageEntity old = row.getId() == null ? history.get(row.getFileId()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(imageDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setImagesDeleted(old, false);
                changed = true;
            }
            changed |= updateImages(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的款号图片列。 */
    private boolean updateImages(ProductItemImageEntity old, ProductItemImageEntity row) {
        var update = Wrappers.lambdaUpdate(ProductItemImageEntity.class)
                .eq(ProductItemImageEntity::getId, old.getId()).eq(ProductItemImageEntity::getItemId, old.getItemId());
        boolean changed = false;
        if (!Objects.equals(old.getImageType(), row.getImageType())) {
            update.set(ProductItemImageEntity::getImageType, row.getImageType());
            changed = true;
        }
        if (!Objects.equals(old.getSortOrder(), row.getSortOrder())) {
            update.set(ProductItemImageEntity::getSortOrder, row.getSortOrder());
            changed = true;
        }
        if (changed) {
            ProductItemImageEntity patch = new ProductItemImageEntity();
            patch.setVersion(old.getVersion());
            matched(imageDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销款色，避免抢占历史唯一键。 */
    private void setColorsDeleted(ProductItemColorEntity row, boolean deleted) {
        matched(super.baseMapper.changeColorsDeleted(row.getId(), row.getItemId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /** 按款色唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncColors(ProductItemEntity item, List<ProductItemColorUpdateDTO> forms, List<ProductSkuEntity> skus) {
        Long owner = item.getId();
        List<ProductItemColorEntity> existing = super.baseMapper.readColors(owner, false, scope());
        Map<Long, ProductItemColorEntity> active = index(existing, ProductItemColorEntity::getId);
        Map<String, ProductItemColorEntity> history = index(super.baseMapper.readColors(owner, true, scope()), ProductItemColorEntity::getCode);
        List<ProductItemColorEntity> requested = new ArrayList<>();
        Set<Long> files = new HashSet<>();
        for (ProductItemColorUpdateDTO form : forms) {
            ProductItemColorEntity row = BeanUtil.copy(form, ProductItemColorEntity.class);
            row.setItemId(owner);
            row.setCode(trim(row.getCode()));
            row.setName(trim(row.getName()));
            row.setNameEn(trim(row.getNameEn()));
            row.setNameTw(trim(row.getNameTw()));
            row.setNameVi(trim(row.getNameVi()));
            row.setNameJa(trim(row.getNameJa()));
            row.setCustomerColorCode(trim(row.getCustomerColorCode()));
            row.setCustomerColorName(trim(row.getCustomerColorName()));
            row.setLiningColorCode(trim(row.getLiningColorCode()));
            row.setLiningColorName(trim(row.getLiningColorName()));
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            check(row.getCode() != null && row.getName() != null, "编码与名称不能为空");
            ProductItemColorEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款色行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
            }
            if (old == null) {
                old = new ProductItemColorEntity();
            }
            row.setDisabledFlag(detailStatus(old.getDisabledFlag(), row.getDisabledFlag(), "productItemColor"));
            validateColor(old, row, skus);
            files.add(row.getImageFileId());
            files.add(row.getGarmentFileId());
            requested.add(row);
        }
        verifyFiles(files);
        Map<String, ProductItemColorEntity> submitted = index(requested, ProductItemColorEntity::getCode);
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemColorId())), "规格已经引用款色，不能移除");
            setColorsDeleted(removed, true);
            history.put(removed.getCode(), removed);
        }
        Map<Long, ProductItemColorEntity> current = index(existing, ProductItemColorEntity::getId);
        for (var row : requested) {
            ProductItemColorEntity old = row.getId() == null ? history.get(row.getCode()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(colorDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setColorsDeleted(old, false);
                changed = true;
            }
            changed |= updateColors(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的款色列。 */
    private boolean updateColors(ProductItemColorEntity old, ProductItemColorEntity row) {
        var update = Wrappers.lambdaUpdate(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getId, old.getId()).eq(ProductItemColorEntity::getItemId, old.getItemId());
        update.eq(ProductItemColorEntity::getDisabledFlag, old.getDisabledFlag());
        boolean changed = false;
        if (!Objects.equals(old.getColorId(), row.getColorId())) {
            update.set(ProductItemColorEntity::getColorId, row.getColorId());
            changed = true;
        }
        if (!Objects.equals(old.getCode(), row.getCode())) {
            update.set(ProductItemColorEntity::getCode, row.getCode());
            changed = true;
        }
        if (!Objects.equals(old.getName(), row.getName())) {
            update.set(ProductItemColorEntity::getName, row.getName());
            changed = true;
        }
        if (!Objects.equals(old.getNameEn(), row.getNameEn())) {
            update.set(ProductItemColorEntity::getNameEn, row.getNameEn());
            changed = true;
        }
        if (!Objects.equals(old.getNameTw(), row.getNameTw())) {
            update.set(ProductItemColorEntity::getNameTw, row.getNameTw());
            changed = true;
        }
        if (!Objects.equals(old.getNameVi(), row.getNameVi())) {
            update.set(ProductItemColorEntity::getNameVi, row.getNameVi());
            changed = true;
        }
        if (!Objects.equals(old.getNameJa(), row.getNameJa())) {
            update.set(ProductItemColorEntity::getNameJa, row.getNameJa());
            changed = true;
        }
        if (!Objects.equals(old.getCustomerColorCode(), row.getCustomerColorCode())) {
            update.set(ProductItemColorEntity::getCustomerColorCode, row.getCustomerColorCode());
            changed = true;
        }
        if (!Objects.equals(old.getCustomerColorName(), row.getCustomerColorName())) {
            update.set(ProductItemColorEntity::getCustomerColorName, row.getCustomerColorName());
            changed = true;
        }
        if (!Objects.equals(old.getLiningColorCode(), row.getLiningColorCode())) {
            update.set(ProductItemColorEntity::getLiningColorCode, row.getLiningColorCode());
            changed = true;
        }
        if (!Objects.equals(old.getLiningColorName(), row.getLiningColorName())) {
            update.set(ProductItemColorEntity::getLiningColorName, row.getLiningColorName());
            changed = true;
        }
        if (!Objects.equals(old.getImageFileId(), row.getImageFileId())) {
            update.set(ProductItemColorEntity::getImageFileId, row.getImageFileId());
            changed = true;
        }
        if (!Objects.equals(old.getGarmentFileId(), row.getGarmentFileId())) {
            update.set(ProductItemColorEntity::getGarmentFileId, row.getGarmentFileId());
            changed = true;
        }
        if (!Objects.equals(old.getSortOrder(), row.getSortOrder())) {
            update.set(ProductItemColorEntity::getSortOrder, row.getSortOrder());
            changed = true;
        }
        if (!Objects.equals(old.getDisabledFlag(), row.getDisabledFlag())) {
            update.set(ProductItemColorEntity::getDisabledFlag, row.getDisabledFlag());
            changed = true;
        }
        if (changed) {
            ProductItemColorEntity patch = new ProductItemColorEntity();
            patch.setVersion(old.getVersion());
            matched(colorDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销款码，避免抢占历史唯一键。 */
    private void setSizesDeleted(ProductItemSizeEntity row, boolean deleted) {
        matched(super.baseMapper.changeSizesDeleted(row.getId(), row.getItemId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /** 按款码唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncSizes(ProductItemEntity item, List<ProductItemSizeUpdateDTO> forms, List<ProductSkuEntity> skus, boolean groupChanged) {
        Long owner = item.getId();
        List<ProductItemSizeEntity> existing = super.baseMapper.readSizes(owner, false, scope());
        Map<Long, ProductItemSizeEntity> active = index(existing, ProductItemSizeEntity::getId);
        Map<String, ProductItemSizeEntity> history = index(super.baseMapper.readSizes(owner, true, scope()), ProductItemSizeEntity::getCode);
        List<ProductItemSizeEntity> requested = new ArrayList<>();
        for (ProductItemSizeUpdateDTO form : forms) {
            ProductItemSizeEntity row = BeanUtil.copy(form, ProductItemSizeEntity.class);
            row.setItemId(owner);
            row.setCode(trim(row.getCode()));
            row.setName(trim(row.getName()));
            row.setSizeSpec(trim(row.getSizeSpec()));
            row.setCupModel(trim(row.getCupModel()));
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            check(row.getCode() != null && row.getName() != null, "编码与名称不能为空");
            ProductItemSizeEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款码行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
            }
            if (old == null) {
                old = new ProductItemSizeEntity();
            }
            row.setDisabledFlag(detailStatus(old.getDisabledFlag(), row.getDisabledFlag(), "productItemSize"));
            if (!fields.canEdit("productItemSize", "outPrice") || !form.isPriceSubmitted()) {
                row.setOutPrice(old.getOutPrice());
            }
            validateSize(item, old, row, skus, groupChanged);
            requested.add(row);
        }
        Map<String, ProductItemSizeEntity> submitted = index(requested, ProductItemSizeEntity::getCode);
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemSizeId())), "规格已经引用款码，不能移除");
            setSizesDeleted(removed, true);
            history.put(removed.getCode(), removed);
        }
        Map<Long, ProductItemSizeEntity> current = index(existing, ProductItemSizeEntity::getId);
        for (var row : requested) {
            ProductItemSizeEntity old = row.getId() == null ? history.get(row.getCode()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(sizeDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setSizesDeleted(old, false);
                changed = true;
            }
            changed |= updateSizes(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的款码列。 */
    private boolean updateSizes(ProductItemSizeEntity old, ProductItemSizeEntity row) {
        var update = Wrappers.lambdaUpdate(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getId, old.getId()).eq(ProductItemSizeEntity::getItemId, old.getItemId());
        update.eq(ProductItemSizeEntity::getDisabledFlag, old.getDisabledFlag());
        boolean changed = false;
        if (!Objects.equals(old.getSizeId(), row.getSizeId())) {
            update.set(ProductItemSizeEntity::getSizeId, row.getSizeId());
            changed = true;
        }
        if (!Objects.equals(old.getCode(), row.getCode())) {
            update.set(ProductItemSizeEntity::getCode, row.getCode());
            changed = true;
        }
        if (!Objects.equals(old.getName(), row.getName())) {
            update.set(ProductItemSizeEntity::getName, row.getName());
            changed = true;
        }
        if (!Objects.equals(old.getSizeSpec(), row.getSizeSpec())) {
            update.set(ProductItemSizeEntity::getSizeSpec, row.getSizeSpec());
            changed = true;
        }
        if (!Objects.equals(old.getCupModel(), row.getCupModel())) {
            update.set(ProductItemSizeEntity::getCupModel, row.getCupModel());
            changed = true;
        }
        if (!sameAmount(old.getPieceWeight(), row.getPieceWeight())) {
            update.set(ProductItemSizeEntity::getPieceWeight, row.getPieceWeight());
            changed = true;
        }
        if (!sameAmount(old.getCartonWeight(), row.getCartonWeight())) {
            update.set(ProductItemSizeEntity::getCartonWeight, row.getCartonWeight());
            changed = true;
        }
        if (!Objects.equals(old.getPiecesPerCarton(), row.getPiecesPerCarton())) {
            update.set(ProductItemSizeEntity::getPiecesPerCarton, row.getPiecesPerCarton());
            changed = true;
        }
        if (!sameAmount(old.getOutPrice(), row.getOutPrice())) {
            update.set(ProductItemSizeEntity::getOutPrice, row.getOutPrice());
            changed = true;
        }
        if (!Objects.equals(old.getSortOrder(), row.getSortOrder())) {
            update.set(ProductItemSizeEntity::getSortOrder, row.getSortOrder());
            changed = true;
        }
        if (!Objects.equals(old.getDisabledFlag(), row.getDisabledFlag())) {
            update.set(ProductItemSizeEntity::getDisabledFlag, row.getDisabledFlag());
            changed = true;
        }
        if (changed) {
            ProductItemSizeEntity patch = new ProductItemSizeEntity();
            patch.setVersion(old.getVersion());
            matched(sizeDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销套装组成，避免抢占历史唯一键。 */
    private void setPartsDeleted(ProductSetPartEntity row, boolean deleted) {
        matched(super.baseMapper.changePartsDeleted(row.getId(), row.getSetItemId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
        row.setPrimaryFlag(false);
    }

    /** 按套装组成唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncParts(ProductItemEntity item, List<ProductSetPartUpdateDTO> forms, Map<Long, ProductItemEntity> children, List<ProductSkuEntity> skus) {
        Long owner = item.getId();
        List<ProductSetPartEntity> existing = super.baseMapper.readParts(owner, false, scope());
        Map<Long, ProductSetPartEntity> active = index(existing, ProductSetPartEntity::getId);
        Map<Long, ProductSetPartEntity> history = index(super.baseMapper.readParts(owner, true, scope()), ProductSetPartEntity::getChildItemId);
        List<ProductSetPartEntity> requested = new ArrayList<>();
        check(forms.isEmpty() || item.getSetFlag(), "普通款不能设置套装组成");
        for (ProductSetPartUpdateDTO form : forms) {
            ProductSetPartEntity row = BeanUtil.copy(form, ProductSetPartEntity.class);
            row.setSetItemId(owner);
            row.setPrimaryFlag(Boolean.TRUE.equals(row.getPrimaryFlag()));
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            row.setChildItemId(resolveChild(item, form, children));
            ProductSetPartEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "套装组成行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getChildItemId().equals(old.getChildItemId()), "不能改配套装组成关系，请移除后重新添加");
            }
            if (old == null) {
                old = new ProductSetPartEntity();
            }
            requested.add(row);
        }
        check(requested.stream().filter(ProductSetPartEntity::getPrimaryFlag).count() <= 1, "套装最多一个主件");
        Map<Long, ProductSetPartEntity> submitted = index(requested, ProductSetPartEntity::getChildItemId);
        boolean changed = !active.isEmpty();
        if (skus.stream().anyMatch(s -> !s.getDisabledFlag())) {
            check(active.isEmpty() && requested.size() == existing.size() && existing.stream()
                    .allMatch(r -> samePart(r, submitted.get(r.getChildItemId()))), "修改套装组成前请停用套装全部启用规格");
        }
        for (var removed : active.values()) {
            check(!submitted.containsKey(removed.getChildItemId()), "保留子款请勿清除原组成行标识");
            detach(removed, children.get(removed.getChildItemId()));
            setPartsDeleted(removed, true);
            history.put(removed.getChildItemId(), removed);
        }
        requested.sort(Comparator.comparing(ProductSetPartEntity::getPrimaryFlag));
        Map<Long, ProductSetPartEntity> current = index(existing, ProductSetPartEntity::getId);
        for (var row : requested) {
            ProductSetPartEntity old = row.getId() == null ? history.get(row.getChildItemId()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(partDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setPartsDeleted(old, false);
                changed = true;
            }
            changed |= updateParts(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的套装组成列。 */
    private boolean updateParts(ProductSetPartEntity old, ProductSetPartEntity row) {
        var update = Wrappers.lambdaUpdate(ProductSetPartEntity.class)
                .eq(ProductSetPartEntity::getId, old.getId()).eq(ProductSetPartEntity::getSetItemId, old.getSetItemId());
        update.eq(ProductSetPartEntity::getPrimaryFlag, old.getPrimaryFlag());
        boolean changed = false;
        if (!Objects.equals(old.getQuantity(), row.getQuantity())) {
            update.set(ProductSetPartEntity::getQuantity, row.getQuantity());
            changed = true;
        }
        if (!Objects.equals(old.getPrimaryFlag(), row.getPrimaryFlag())) {
            update.set(ProductSetPartEntity::getPrimaryFlag, row.getPrimaryFlag());
            changed = true;
        }
        if (!Objects.equals(old.getSortOrder(), row.getSortOrder())) {
            update.set(ProductSetPartEntity::getSortOrder, row.getSortOrder());
            changed = true;
        }
        if (changed) {
            ProductSetPartEntity patch = new ProductSetPartEntity();
            patch.setVersion(old.getVersion());
            matched(partDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 以所属主键、旧版本和删除状态为条件恢复或撤销套装规格对照，避免抢占历史唯一键。 */
    private void setMappingsDeleted(ProductSetSkuEntity row, boolean deleted) {
        matched(super.baseMapper.changeMappingsDeleted(row.getId(), row.getSetSkuId(), deleted,
                row.getVersion(), scope(), RequestUtil.getRequestUserId(), DateUtil.now()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /** 按套装规格对照唯一键核对新增、移除、恢复与原行修改。 */
    private boolean syncMappings(ProductSkuEntity sku, List<ProductSetSkuUpdateDTO> forms) {
        Long owner = sku.getId();
        List<ProductSetSkuEntity> existing = super.baseMapper.readMappings(owner, false, scope());
        Map<Long, ProductSetSkuEntity> active = index(existing, ProductSetSkuEntity::getId);
        Map<Long, ProductSetSkuEntity> history = index(super.baseMapper.readMappings(owner, true, scope()), ProductSetSkuEntity::getPartId);
        List<ProductSetSkuEntity> requested = new ArrayList<>();
        for (ProductSetSkuUpdateDTO form : forms) {
            ProductSetSkuEntity row = BeanUtil.copy(form, ProductSetSkuEntity.class);
            row.setSetSkuId(owner);
            ProductSetSkuEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "套装规格对照行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getPartId().equals(old.getPartId()), "不能改配套装规格对照关系，请移除后重新添加");
            }
            if (old == null) {
                old = new ProductSetSkuEntity();
            }
            requested.add(row);
        }
        Map<Long, ProductSetSkuEntity> submitted = index(requested, ProductSetSkuEntity::getPartId);
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            setMappingsDeleted(removed, true);
            history.put(removed.getPartId(), removed);
        }
        Map<Long, ProductSetSkuEntity> current = index(existing, ProductSetSkuEntity::getId);
        for (var row : requested) {
            ProductSetSkuEntity old = row.getId() == null ? history.get(row.getPartId()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                matched(mappingDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                setMappingsDeleted(old, false);
                changed = true;
            }
            changed |= updateMappings(old, row);
        }
        return changed;
    }

    /** 使用原归属、版本及必要的原状态，仅写入变化的套装规格对照列。 */
    private boolean updateMappings(ProductSetSkuEntity old, ProductSetSkuEntity row) {
        var update = Wrappers.lambdaUpdate(ProductSetSkuEntity.class)
                .eq(ProductSetSkuEntity::getId, old.getId()).eq(ProductSetSkuEntity::getSetSkuId, old.getSetSkuId());
        boolean changed = false;
        if (!Objects.equals(old.getChildSkuId(), row.getChildSkuId())) {
            update.set(ProductSetSkuEntity::getChildSkuId, row.getChildSkuId());
            changed = true;
        }
        if (changed) {
            ProductSetSkuEntity patch = new ProductSetSkuEntity();
            patch.setVersion(old.getVersion());
            matched(mappingDao.update(patch, update) == 1);
        }
        return changed;
    }

    /** 金额按数值比较，避免前端字符串精度导致无变化提交仍推进版本。 */
    private static boolean sameAmount(BigDecimal old, BigDecimal next) {
        return old == null ? next == null : next != null && old.compareTo(next) == 0;
    }

    /** 启用中的套装允许保存其他字段，组成必须完全不变。 */
    private static boolean samePart(ProductSetPartEntity old, ProductSetPartEntity next) {
        return next != null && old.getId().equals(next.getId()) && old.getQuantity().equals(next.getQuantity())
                && old.getPrimaryFlag().equals(next.getPrimaryFlag()) && old.getSortOrder().equals(next.getSortOrder());
    }

    /** 以库内关系主键构造规格唯一键，未分品牌时对应唯一索引中的零值。 */
    private static List<Long> spec(Long color, Long size, Long brand) {
        return List.of(color, size, brand == null ? 0L : brand);
    }

    /** 列出可生成的品牌关系，未分品牌仅有一个不带品牌的组合。 */
    private List<Long> availableBrands(ProductItemEntity item) {
        if (!item.getSplitBrandFlag()) {
            return Collections.singletonList(null);
        }
        requireView(ITEM, "brands");
        List<Long> result = new ArrayList<>();
        List<ProductItemBrandEntity> brands = super.baseMapper.readBrands(item.getId(), false, scope());
        brands.sort(Comparator.comparing(ProductItemBrandEntity::getBrandId));
        for (var link : brands) {
            if (super.baseMapper.lockBrand(link.getBrandId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)) != null) {
                result.add(link.getId());
            }
        }
        check(!result.isEmpty(), "分品牌生成至少需要一个可用品牌");
        return result;
    }

    /** 创建单个尚未启用的组合；条码批量发号在全部组合确定之后执行。 */
    private static ProductSkuEntity draft(ProductItemEntity item, ProductItemColorEntity color,
                                           ProductItemSizeEntity size, Long brandId, String barcode) {
        ProductSkuEntity sku = new ProductSkuEntity();
        sku.setItemId(item.getId());
        sku.setItemColorId(color.getId());
        sku.setItemSizeId(size.getId());
        sku.setItemBrandId(brandId);
        sku.setBarcode(barcode);
        sku.setDisabledFlag(true);
        sku.setPriceApprovedFlag(false);
        sku.setTagPrice(item.getTagPrice());
        sku.setOutPrice(size.getOutPrice() == null ? item.getOutPrice() : size.getOutPrice());
        sku.setCostPrice(item.getCostPrice());
        return sku;
    }

    /** 仅为缺失的有效组合创建规格，外部条码不得覆盖旧规格。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Integer generateSkus(ProductItemActionDTO input) {
        log.info("款号档案 - 生成规格, itemId: {}", input.getId());
        fields.requireEdit(ITEM, "skus");
        requireView(ITEM, "colors", "sizes");
        ProductItemEntity item = current(input);
        List<ProductItemColorEntity> colors = super.baseMapper.readColors(item.getId(), false, scope()).stream()
                .filter(c -> !c.getDisabledFlag()).toList();
        List<ProductItemSizeEntity> sizes = super.baseMapper.readSizes(item.getId(), false, scope()).stream()
                .filter(s -> !s.getDisabledFlag()).toList();
        check(!colors.isEmpty() && !sizes.isEmpty(), "请先维护启用的款色和款码");
        List<Long> brands = availableBrands(item);
        Map<List<Long>, String> manual = new HashMap<>();
        if (input.getBarcodes() != null) {
            for (ProductSkuAddDTO entry : input.getBarcodes()) {
                check(manual.put(spec(entry.getItemColorId(), entry.getItemSizeId(), entry.getItemBrandId()),
                        trim(entry.getBarcode())) == null, "同一规格重复指定条码");
            }
        }
        List<ProductSkuEntity> existing = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        Map<List<Long>, ProductSkuEntity> taken = index(existing, s -> spec(s.getItemColorId(), s.getItemSizeId(), s.getItemBrandId()));
        List<ProductSkuEntity> drafts = new ArrayList<>();
        for (var color : colors) {
            for (var size : sizes) {
                for (Long brand : brands) {
                    List<Long> key = spec(color.getId(), size.getId(), brand);
                    if (!taken.containsKey(key)) {
                        drafts.add(draft(item, color, size, brand, manual.remove(key)));
                    }
                }
            }
        }
        check(manual.isEmpty(), "外部条码必须对应尚未生成的本款有效组合");
        if (drafts.isEmpty()) {
            return 0;
        }
        List<ProductSkuEntity> generated = drafts.stream().filter(s -> s.getBarcode() == null).toList();
        if (!generated.isEmpty()) {
            Iterator<String> codes = numbers.generateOrderNos(BizOrderTypeEnum.PRODUCT_SKU, generated.size()).iterator();
            generated.forEach(s -> s.setBarcode(codes.next()));
        }
        index(drafts, ProductSkuEntity::getBarcode);
        RequestUtil.verifyCurrentSession();
        try {
            matched(Db.saveBatch(drafts));
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "规格组合或条码已被占用");
        }
        touch(item);
        return drafts.size();
    }

    /** 在锁定规格集中定位本款规格，防止跨款改价、审核和启停。 */
    private static ProductSkuEntity ownedSku(Collection<ProductSkuEntity> skus, Long itemId, Long skuId) {
        return skus.stream().filter(s -> itemId.equals(s.getItemId()) && s.getId().equals(skuId)).findFirst()
                .orElseThrow(() -> failure(UserErrorCode.DATA_NOT_EXIST, "未找到所属款号的规格"));
    }

    /** 已锁定所属款号及其规格，按旧版本和旧状态提交局部变化。 */
    private void saveSku(ProductSkuEntity old, LambdaUpdateWrapper<ProductSkuEntity> update) {
        ProductSkuEntity patch = new ProductSkuEntity();
        patch.setVersion(old.getVersion());
        update.eq(ProductSkuEntity::getId, old.getId()).eq(ProductSkuEntity::getItemId, old.getItemId())
                .eq(ProductSkuEntity::getPriceApprovedFlag, old.getPriceApprovedFlag())
                .eq(ProductSkuEntity::getDisabledFlag, old.getDisabledFlag());
        matched(skuDao.update(patch, update) == 1);
    }

    /** 显式刷新未审核价格，款码零出货价要优先于款号出货价。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Integer updatePrices(ProductItemActionDTO input) {
        log.info("款号档案 - 刷新未审规格价格, itemId: {}", input.getId());
        requireView(ITEM, "skus", "tagPrice", "outPrice", "costPrice");
        requireView("productItemSize", "outPrice");
        fields.requireEdit(SKU, "tagPrice");
        fields.requireEdit(SKU, "outPrice");
        fields.requireEdit(SKU, "costPrice");
        ProductItemEntity item = current(input);
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        Map<Long, ProductItemSizeEntity> sizes = index(super.baseMapper.readSizes(item.getId(), false, scope()), ProductItemSizeEntity::getId);
        int affected = 0;
        for (ProductSkuEntity sku : skus) {
            if (sku.getPriceApprovedFlag()) {
                continue;
            }
            ProductItemSizeEntity size = sizes.get(sku.getItemSizeId());
            check(size != null, "规格所属款码不可用");
            BigDecimal out = size.getOutPrice() == null ? item.getOutPrice() : size.getOutPrice();
            if (!sameAmount(sku.getTagPrice(), item.getTagPrice()) || !sameAmount(sku.getOutPrice(), out)
                    || !sameAmount(sku.getCostPrice(), item.getCostPrice())) {
                saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class)
                        .set(ProductSkuEntity::getTagPrice, item.getTagPrice())
                        .set(ProductSkuEntity::getOutPrice, out)
                        .set(ProductSkuEntity::getCostPrice, item.getCostPrice()));
                affected++;
            }
        }
        if (affected > 0) {
            touch(item);
        }
        return affected;
    }

    /** 审核或撤销单规格价格，重复操作不改变版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void approvePrice(ProductItemActionDTO input) {
        log.info("款号档案 - 规格审价, itemId: {}", input.getId());
        requireView(ITEM, "skus");
        requireView(SKU, "tagPrice", "outPrice", "costPrice");
        fields.requireEdit(SKU, "priceApprovedFlag");
        check(input.getPriceApprovedFlag() != null, "须提供目标审核状态");
        ProductItemEntity item = current(input);
        ProductSkuEntity sku = ownedSku(super.baseMapper.lockSkus(List.of(item.getId()), scope()), item.getId(), input.getSkuId());
        if (!sku.getPriceApprovedFlag().equals(input.getPriceApprovedFlag())) {
            saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class)
                    .set(ProductSkuEntity::getPriceApprovedFlag, input.getPriceApprovedFlag()));
            touch(item);
        }
    }

    /** 启用时重新核对本款色码与关联品牌状态，来源标准色及尺码变更不影响款内实际值。 */
    private void validateIdentity(ProductItemEntity item, ProductSkuEntity sku) {
        check(!item.getDisabledFlag(), "所属款号已停用");
        check(super.baseMapper.readColors(item.getId(), false, scope()).stream()
                .anyMatch(c -> c.getId().equals(sku.getItemColorId()) && !c.getDisabledFlag()), "款色已停用或不属于该款");
        check(super.baseMapper.readSizes(item.getId(), false, scope()).stream()
                .anyMatch(s -> s.getId().equals(sku.getItemSizeId()) && !s.getDisabledFlag()), "款码已停用或不属于该款");
        check(item.getSplitBrandFlag() == (sku.getItemBrandId() != null)
                && availableBrands(item).contains(sku.getItemBrandId()), "规格的品牌不符合当前规则");
        check(StringUtils.isNotBlank(sku.getBarcode()), "未分配条码");
    }

    /** 校验每条映射归属，启用时进一步要求逐件完整覆盖、唯一主件和可用子规格。 */
    private static void verifyMappings(ProductItemEntity item, Map<Long, ProductItemEntity> items,
                                       List<ProductSetPartEntity> parts, List<ProductSkuEntity> skus,
                                       Map<Long, Long> links) {
        check(item.getSetFlag(), "仅套装可以维护规格对照");
        check(links.size() == parts.size() && parts.stream().filter(ProductSetPartEntity::getPrimaryFlag).count() == 1,
                "启用套装必须完整覆盖所有组成并指定唯一主件");
        for (ProductSetPartEntity part : parts) {
            verifyLink(item, part, items, skus, links.get(part.getId()));
        }
    }

    /** 子规格只能来自当前组成指向的普通款，且所属套装为空或恰为当前套装。 */
    private static void verifyLink(ProductItemEntity item, ProductSetPartEntity part, Map<Long, ProductItemEntity> items,
                                   List<ProductSkuEntity> skus, Long childSkuId) {
        check(part != null && item.getId().equals(part.getSetItemId()), "规格对照中的组成不属于当前套装");
        ProductItemEntity child = items.get(part.getChildItemId());
        check(child != null && !child.getSetFlag() && !child.getDisabledFlag()
                && (child.getOwnerSetId() == null || item.getId().equals(child.getOwnerSetId())), "子款不属于该套装或已停用");
        check(!ownedSku(skus, child.getId(), childSkuId).getDisabledFlag(), "子规格未启用");
    }

    /** 按统一顺序锁定套装、各子款及规格，核对映射后切换状态；停用时反查启用套装。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateSkuStatus(ProductItemActionDTO input) {
        log.info("款号档案 - 切换规格状态, itemId: {}", input.getId());
        requireView(ITEM, "skus");
        fields.requireEdit(SKU, "disabledFlag");
        check(input.getDisabledFlag() != null, "须提供目标规格状态");
        Map<Long, ProductItemEntity> items = lock(input.getId(), input.getVersion(), input.getOwnerSetId(),
                input.getDisabledFlag() ? null : List.of());
        ProductItemEntity item = items.get(input.getId());
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(items.keySet(), scope());
        ProductSkuEntity sku = ownedSku(skus, item.getId(), input.getSkuId());
        if (sku.getDisabledFlag().equals(input.getDisabledFlag())) {
            return;
        }
        if (input.getDisabledFlag()) {
            check(!super.baseMapper.inEnabledSet(sku.getId()), "仍有启用套装引用当前规格");
        } else {
            validateIdentity(item, sku);
            if (item.getSetFlag()) {
                List<ProductSetPartEntity> parts = super.baseMapper.readParts(item.getId(), false, scope());
                Map<Long, Long> links = super.baseMapper.readMappings(sku.getId(), false, scope()).stream()
                        .collect(Collectors.toMap(ProductSetSkuEntity::getPartId, ProductSetSkuEntity::getChildSkuId));
                verifyMappings(item, items, parts, skus, links);
            }
        }
        RequestUtil.verifyCurrentSession();
        saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class).set(ProductSkuEntity::getDisabledFlag, input.getDisabledFlag()));
        touch(item);
    }

    /** 停用状态允许分步设定规格对照，启用时再校验全量关系。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateMappings(ProductItemActionDTO input) {
        log.info("款号档案 - 设置套装规格对照, itemId: {}", input.getId());
        fields.requireEdit(ITEM, "mappings");
        requireView(ITEM, "parts", "skus");
        check(input.getMappings() != null, "请提供套装规格对照");
        Map<Long, ProductItemEntity> items = lock(input.getId(), input.getVersion(), null, List.of());
        ProductItemEntity item = items.get(input.getId());
        check(item.getSetFlag(), "仅套装可维护拆件对照");
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(items.keySet(), scope());
        ProductSkuEntity sku = ownedSku(skus, item.getId(), input.getSkuId());
        check(sku.getDisabledFlag(), "请先停用当前套装规格");
        Map<Long, ProductSetPartEntity> parts = index(super.baseMapper.readParts(item.getId(), false, scope()), ProductSetPartEntity::getId);
        Map<Long, ProductSetSkuEntity> previous = index(super.baseMapper.readMappings(sku.getId(), false, scope()), ProductSetSkuEntity::getPartId);
        for (ProductSetSkuUpdateDTO link : input.getMappings()) {
            verifyLink(item, parts.get(link.getPartId()), items, skus, link.getChildSkuId());
            if (previous.containsKey(link.getPartId())) {
                link.setId(previous.get(link.getPartId()).getId());
            } else {
                link.setId(null);
            }
        }
        RequestUtil.verifyCurrentSession();
        if (syncMappings(sku, input.getMappings())) {
            touch(item);
        }
    }
}
