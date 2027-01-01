package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.diluxue.diplus.boot.module.business.product.item.service.SkuArchiveReferences;
import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.application.service.ProductApplicationService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorService;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductBarcodePolicies;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import org.springframework.beans.BeanWrapperImpl;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemCustomerDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemCustomerUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemCustomerVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemFactoryVO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemFactoryDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO.PeerField;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductFormalizeDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductVolumeDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSampleMaterialDTO;
import static com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries.DICTIONARIES;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.fasterxml.jackson.databind.JsonNode;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductOptionAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductOptionVO;
import com.diluxue.diplus.base.module.support.dict.domain.dto.DictDataAddDTO;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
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
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemBrandDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductPriceHistoryDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductPriceHistoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemImageDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemImageUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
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
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemAttachmentVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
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
import java.util.Arrays;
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
public class ProductItemServiceImpl extends ServiceImpl<ProductItemDao, ProductItemEntity> implements ProductItemService, ProductSkuService {
    @Resource
    private SkuArchiveReferences skuArchiveReferences;

    @Resource
    private PageDesignService pageDesign;

    @Resource
    private UserService auditUsers;

    @Resource
    private ProcessCategoryDao processCategoryDao;

    @Resource
    private ProductItemPolicyService itemPolicy;
    @Resource
    private ProductApplicationDao applicationDao;
    /** 申请转款会调用本服务，反向流转只在已持有款号锁时获取申请事务代理。 */
    @org.springframework.beans.factory.annotation.Autowired
    private ObjectProvider<ProductApplicationService> applications;
    @Resource
    private ProductColorService standardColors;
    @Resource
    private AutomationService barcodeAutomation;
    @Resource
    private ProductBrandDao barcodeBrands;

    @Resource
    private ProductItemTechService itemTech;


    /** 主档、子表关系和专用动作共用的权限资源。 */
    private static final String ITEM = "productItem";
    /** 款号客户明细逐列权限资源标识。 */
    private static final String ITEM_CUSTOMER = "productItemCustomer";
    /** 规格自身价格及状态权限独立于款号默认值。 */
    private static final String SKU = "productSku";

    @jakarta.annotation.Resource
    private ProductItemTechDao techDao;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.base.handler.SnowflakeIdGenerator techIds;
    @jakarta.annotation.Resource
    private org.springframework.beans.factory.ObjectProvider<ProductItemService> auditedItems;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService materials;
    private final ProductItemColorDao colorDao;
    private final ProductItemSizeDao sizeDao;
    @Resource
    private ProductItemFactoryDao factoryDao;
    @Resource
    private ProductItemCustomerDao customerDao;
    private final ProductItemBrandDao brandDao;
    private final ProductItemImageDao imageDao;
    private final ProductSetPartDao partDao;
    private final ProductSkuDao skuDao;
    @Resource
    private ProductPriceHistoryDao priceHistory;

    /** 与客户价格详情相同，最近百次，只展示已提交版本。 */
    private static final int PRICE_HISTORY_LIMIT = 100;
    private final ProductSetSkuDao mappingDao;
    private final UserDao userDao;
    private final DictService dictService;
    private final FileService fileService;
    private final BizNoUtil numbers;
    @Resource
    private PartnerArchiveService partnerArchives;
    @Resource
    private CustomerArchiveService customerArchives;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final ProductItemRouteDao productItemRouteDao;

    /**
     * 解析当前登录人的款号范围，明细以此款号为权限主体。
     *
     * 执行流程：读取会话 -> 合并款号角色和个人范围。
     *
     * @return 已解析的记录范围
     */
    private ResolvedDataScope scope() {
        return resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
    }

    /**
     * 构造不携带业务资料值的统一拒绝原因。
     *
     * 执行流程：组装错误码与业务提示 -> 记录不含原始输入的错误上下文。
     *
     * @param code 业务错误码
     * @param reason 可公开的业务原因
     * @return 可直接抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason) {
        // 错误只带可公开提示，避免请求资料进入异常链。
        BusinessException error = new BusinessException(code, reason);
        log.error("款号档案 - 业务规则拒绝, reason: {}", reason, error);
        return error;
    }

    /**
     * 跨字段、持久化状态或归属检查失败时拒绝整笔请求。
     *
     * 执行流程：检查业务前提 -> 不通过时中止事务。
     *
     * @param valid 当前业务前提是否成立
     * @param message 拒绝时的操作提示
     */
    private static void check(boolean valid, String message) {
        if (!valid) {
            throw failure(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /**
     * 版本不符或写入未命中时回滚，禁止覆盖并发保存的资料。
     *
     * 执行流程：检查命中结果 -> 未命中时返回并发冲突。
     *
     * @param success 期望版本或行数是否命中
     */
    private static void matched(boolean success) {
        if (!success) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "款号或规格已变更，请重新读取后操作");
        }
    }

    /**
     * 专用操作涉及多个输入来源时额外核对读取权限。
     *
     * 执行流程：遍历需读取的来源字段 -> 缺任一查看授权即拒绝。
     *
     * @param resource 授权资源编码
     * @param names 操作依赖的字段集合
     */
    private void requireView(String resource, String... names) {
        for (String name : names) {
            if (!fields.canView(resource, name)) {
                throw failure(UserErrorCode.NO_PERMISSION, "缺少操作所需的字段查看权限");
            }
        }
    }

    /**
     * 组合保存内建款或切换款色、款码状态时也要核对独立功能点。
     *
     * 执行流程：超级管理员免检 -> 普通员工核对合并后的功能码。
     *
     * @param action 独立功能点
     */
    private void requireAction(String action) {
        if (Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())) {
            return;
        }
        // 组合操作复用本次登录已绑定的合并授权。
        var permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getPermissionList() == null
                || !permission.getPermissionList().contains("product:item:" + action)) {
            throw failure(UserErrorCode.NO_PERMISSION, "没有该操作权限");
        }
    }

    /**
     * 范围内查询目标款号集合，供主档、子款及父级回显共用。
     *
     * 执行流程：空集合直接返回 -> 主键限定后附加范围并按 ID 索引。
     *
     * @param ids 需批量核对的业务主键
     * @return 当前可见的款号
     */
    private Map<Long, ProductItemEntity> visible(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        // 记录范围增强前仅限定候选主键。
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).in(ProductItemEntity::getId, ids);
        return index(super.list(scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)),
                ProductItemEntity::getId);
    }

    /**
     * 将主键或唯一业务键转为索引，保持数据库排序。
     *
     * 执行流程：按来源顺序提取业务键 -> 同键重复时拒绝，否则保留原顺序。
     *
     * @param rows 按业务顺序读取的行
     * @param key 唯一定位规则
     * @return 按指定业务键定位的行
     */
    private static <K, T> Map<K, T> index(Collection<T> rows, Function<T, K> key) {
        // 保留原始顺序，重复关系不能互相覆盖。
        Map<K, T> result = new LinkedHashMap<>();
        for (T row : rows) {
            check(result.put(key.apply(row), row) == null, "存在重复的业务关系或编码");
        }
        return result;
    }

    /**
     * 普通款仅可独立打开，内建款须绑定可见套装并核实仍为套装成员。
     *
     * 执行流程：核对主键和归属 -> 内建子款再查父级是否可见且组成仍有效。
     *
     * @param items 本次范围内的款号索引
     * @param id 目标款号主键
     * @param owner 内建款的所属套装
     * @return 通过归属校验的目标
     */
    private ProductItemEntity target(Map<Long, ProductItemEntity> items, Long id, Long owner) {
        // 来自已校验的款号或本次合法创建输入。
        // 内建款入口同时要求组成可见，避免凭已知父子主键单独访问。
        if (owner != null) {
            requireView(ITEM, "parts");
        }
        ProductItemEntity item = items.get(id);
        if (item == null || !Objects.equals(owner, item.getOwnerSetId())
                || (owner != null && (item.getSetFlag() || !items.containsKey(owner) || !items.get(owner).getSetFlag()
                || super.baseMapper.readParts(owner, false, scope()).stream().noneMatch(p -> id.equals(p.getChildItemId()))))) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "款号不存在或不在可访问范围内");
        }
        return item;
    }

    /**
     * 识别本次需同时锁定的关联款号，已有组成在加锁后由版本再次确认。
     *
     * 执行流程：收集关联款号 -> 按序加锁 -> 核对可见性和原版本。
     *
     * @param id 目标款号主键
     * @param version 页面持有的主档版本
     * @param owner 内建款的所属套装
     * @param requested 须联动锁定的组成明细
     * @return 按主键索引的锁定结果
     */
    private Map<Long, ProductItemEntity> lock(Long id, Integer version, Long owner, List<ProductSetPartUpdateDTO> requested) {
        // 按共同业务主键去重，保证锁顺序一致。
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
        // 先检查全部锁定结果，避免只处理可见子集。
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

    /**
     * 专用动作先锁定聚合根，版本检查通过后复核登录代次。
     *
     * 执行流程：锁定请求中的款号 -> 切换版本时中断操作。
     *
     * @param input 已经绑定并校验的请求
     * @return 可执行动作的目标款号
     */
    private ProductItemEntity current(ProductItemActionDTO input) {
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), null).get(input.getId());
        RequestUtil.verifyCurrentSession();
        return item;
    }

    /**
     * 资料、所属明细或规格有实际变化时，带旧版本和原状态推进主档。
     *
     * 执行流程：限定主键、原状态和行权限 -> 乐观锁更新并检查命中。
     *
     * @param old 加锁后的原值
     * @param patch 仅携带待改属性的实体
     * @param update 本次更新的受控条件
     */
    private void persist(ProductItemEntity old, ProductItemEntity patch, LambdaUpdateWrapper<ProductItemEntity> update) {
        patch.setVersion(old.getVersion());
        update.eq(ProductItemEntity::getId, old.getId()).eq(ProductItemEntity::getDisabledFlag, old.getDisabledFlag());
        RequestUtil.verifyCurrentSession();
        matched(super.update(patch, scopes.update(update, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)));
    }

    /**
     * 独立动作只推进聚合根版本。
     *
     * 执行流程：创建只含管理列的补丁 -> 复用主档更新。
     *
     * @param item 当前所属款号
     */
    private void touch(ProductItemEntity item) {
        persist(item, new ProductItemEntity(), Wrappers.lambdaUpdate(ProductItemEntity.class));
    }

    /**
     * 下单时间是否为空会暴露许可状态，列表和导出必须同时保护两列。
     * 执行流程：汇集普通筛选、表头筛选和排序 -> 核对许可及时间各自的查看权。
     *
     * @param query 本次款号查询条件
     */
    private void checkOrderFilters(ProductItemQueryDTO query) {
        // 品牌选择、列表和导出共享入口。收回品牌查询权或记录范围后旧筛选也不得探测命中数。
        if (query.getBrandId() != null) {
            Long brandId = query.getBrandId();
            if (!canShowBrandNames() || super.baseMapper.queryBrandNames(List.of(brandId),
                    resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).stream().noneMatch(row -> brandId.equals(row.getBrandId()))) {
                throw failure(UserErrorCode.NO_PERMISSION, "品牌不存在或无权查看，请重新选择");
            }
        }
        // 阶段属于只读字段，列表、选择窗口和导出须同时禁止按不可见阶段探查。
        if (query.getDesignFlag() != null) requireView(ITEM, "designFlag");
        // 不能只依赖表头自身的字段权限，时间列还依赖许可状态的查看权。
        Set<String> keys = new HashSet<>();
        if (query.getHeaderFilters() != null) {
            query.getHeaderFilters().stream().filter(Objects::nonNull).forEach(filter -> keys.add(filter.getField()));
        }
        if (query.getHeaderSort() != null) keys.add(query.getHeaderSort().getField());
        if (keys.contains("formalTime")) requireView(ITEM, "designFlag", "formalTime");
        if (keys.contains("orderAllowedTime")) {
            requireView(ITEM, "orderAllowedFlag", "orderAllowedTime");
        } else if (query.getOrderAllowedFlag() != null || keys.contains("orderAllowedFlag")) {
            requireView(ITEM, "orderAllowedFlag");
        }
        // 窗口仅能缩小原有查询，显式传入未许可或停用不能覆盖公司规则。
        if (query.getOrderScene() != null) restrictOrderSelection(query);
    }

    /**
     * 在分页前筛选目标业务可以选择的款号。普通查款不带目标场景。
     *
     * 执行流程：步骤一 -> 校验目标类型 -> 步骤二 -> 读取公司下单规则及字段权限 -> 步骤三 -> 收窄可选集合。
     *
     * @param query 当前请求自己的查询对象
     */
    private void restrictOrderSelection(ProductItemQueryDTO query) {
        // 只接受明确的业务场景，不从销售或样单来源推断生产单的下单规则。
        BizOrderTypeEnum target = switch (query.getOrderScene()) {
            case "PRODUCTION" -> BizOrderTypeEnum.PRODUCTION_ORDER;
            case "SAMPLE" -> BizOrderTypeEnum.SAMPLE_ORDER;
            case "SALES" -> BizOrderTypeEnum.SALES_ORDER;
            default -> throw failure(UserErrorCode.PARAM_ERROR, "请选择有效的下单场景");
        };
        check(!Boolean.TRUE.equals(query.getDisabledFlag()), "下单时只能选择启用款号");
        query.setDisabledFlag(false);
        if (!itemPolicy.requiresOrderAllowance(target)) return;
        // 授权不可见时不能把选择窗口当作隐式的许可筛选。
        requireView(ITEM, "orderAllowedFlag");
        check(!Boolean.FALSE.equals(query.getOrderAllowedFlag()), "当前下单场景只允许选择已允许下单的款号");
        query.setOrderAllowedFlag(true);
    }

    /**
     * 同时核对款号关联字段、品牌名称和来源查询权。
     *
     * @return 当前请求能否读取品牌名称及按品牌筛选
     */
    private boolean canShowBrandNames() {
        return fields.canView(ITEM, "brands") && fields.canView("productBrand", "name")
                && StpAdminUtil.hasPermission("product:brand:query");
    }

    /**
     * 为款号档案和选款窗口装配同一批可见品牌。
     * 执行流程：限定款号范围 -> 合并同页重复的品牌键 -> 只投影品牌范围内的名称及其主键。
     *
     * @param items 当前页款号
     * @param range 当前款号的有效读取范围
     */
    private void fillPageBrands(List<ProductItemVO> items, ResolvedDataScope range) {
        if (items.isEmpty() || !canShowBrandNames()) return;
        // 一次读本页关系，一次按品牌独立范围取名称。禁止逐款查询详情。
        List<Long> ids = items.stream().map(ProductItemVO::getId).toList();
        List<ProductItemBrandVO> links = super.baseMapper.pageBrandLinks(ids, range);
        List<Long> brandIds = links.stream().map(ProductItemBrandVO::getBrandId).distinct().toList();
        List<ProductItemBrandVO> brands = brandIds.isEmpty() ? List.of() : super.baseMapper.queryBrandNames(
                brandIds, resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND));
        var names = index(brands, ProductItemBrandVO::getBrandId);
        // 没有命中的来源直接从列表投影中移除，避免空名称行泄露不可见的品牌键。
        Map<Long, List<ProductItemBrandVO>> groups = new HashMap<>();
        for (var link : links) {
            var source = names.get(link.getBrandId());
            if (source == null || StringUtils.isBlank(source.getBrandName())) continue;
            link.setBrandName(source.getBrandName());
            groups.computeIfAbsent(link.getItemId(), ignored -> new ArrayList<>()).add(link);
        }
        items.forEach(item -> item.setBrands(groups.getOrDefault(item.getId(), List.of())));
    }

    /**
     * 对列表、详情和内部导出使用相同的许可可见范围。
     * 执行流程：按请求核对标记和时间权限 -> 清除无权读取的字段。
     *
     * @param rows 范围内的款号展示行
     */
    private void maskOrderAllowance(List<ProductItemVO> rows) {
        if (rows.isEmpty()) return;
        // 直接导出和详情也不能通过时间推断隐藏的转款历史。
        if (!fields.canView(ITEM, "designFlag") || !fields.canView(ITEM, "formalTime")) {
            rows.forEach(row -> row.setFormalTime(null));
        }
        // 仅有时间查看权时也不能通过有无时间推断是否允许下单。
        boolean visible = fields.canView(ITEM, "orderAllowedFlag");
        if (visible && fields.canView(ITEM, "orderAllowedTime")) return;
        for (var row : rows) {
            if (!visible) row.setOrderAllowedFlag(null);
            row.setOrderAllowedTime(null);
        }
    }

    /**
     * 查询公共款号及套装，按创建时间和主键倒序，允许已授权的表头排序优先。
     *
     * 执行流程：固定默认顺序 -> 用同一条件查询分页和总数。
     *
     * @param query 款号筛选条件
     * @return 可见款号页
     */
    @Override
    public PageResult<ProductItemVO> queryPage(ProductItemQueryDTO query) {
        checkOrderFilters(query);
        if (query.getHasVolume() != null) requireView(ITEM, "volume");
        log.info("款号档案 - 分页查询, page: {}", query.getPageNum());
        // 条码精确命中同样会暴露规格归属，和详情采用同一授权。
        if (StringUtils.isNotEmpty(query.getBarcode())) {
            requireView(ITEM, "skus");
            requireView(BARCODE, "barcode");
            check(StpAdminUtil.hasPermission("product:barcode:query"), "缺少条码查询权限");
        }
        if (query.getFactoryId() != null && !canReadFactories()) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 按客户筛选须同时满足客户查询权与款号客户查看权，无权直接拒绝
        if (query.getCustomerId() != null && !canReadCustomers()) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少客户档案查询或款号客户查看权限");
        }
        query.setSortItemList(null);
        // 分页和总数共用一份范围条件。
        Page<?> page = PageUtil.convert2PageQuery(query);
        ResolvedDataScope range = resolver.read(DataScopeTypeEnum.PRODUCT_ITEM);
        List<ProductItemVO> items = super.baseMapper.queryPage(page, query, range, pageDesign.filters(ITEM,query.getExtensionFilter()));
        maskOrderAllowance(items);
        fillPageBrands(items, range);
        // 只为已授权的分页结果批量取一张封面，完整图片仍从详情加载。
        if (!items.isEmpty() && fields.canView(ITEM, "images")) {
            Map<Long, ProductItemVO> pageItems = index(items, ProductItemVO::getId);
            List<ProductItemImageVO> covers = super.baseMapper.pageImages(pageItems.keySet(), range);
            if (!covers.isEmpty()) {
                List<Long> ids = covers.stream().map(ProductItemImageVO::getFileId).distinct().toList();
                Map<Long, FileVO> files = index(fileService.getFileListByIds(ids), FileVO::getId);
                for (ProductItemImageVO cover : covers) {
                    cover.setFile(files.get(cover.getFileId()));
                    pageItems.get(cover.getItemId()).setImages(List.of(cover));
                }
            }
        }
        if (!items.isEmpty() && canReadFactories()) {
            var groups = super.baseMapper.factoryViews(items.stream().map(ProductItemVO::getId).toList(), range)
                    .stream().collect(Collectors.groupingBy(ProductItemFactoryVO::getItemId));
            items.forEach(item -> item.setFactories(groups.getOrDefault(item.getId(), List.of())));
        }
        // 有客户查询权与款号客户查看权时批量组装客户回显，无权时不返回任何客户键
        if (!items.isEmpty() && canReadCustomers()) {
            // 收集当前页款号主键用于单次批量查询客户关系
            List<Long> itemIds = items.stream().map(ProductItemVO::getId).toList();
            // 批量读取有效客户关系并按客户字段查看权回填客户码名
            List<ProductItemCustomerVO> customerViews = assembleCustomerViews(super.baseMapper.readCustomersByItems(itemIds, range));
            // 按款号主键分组挂接到当前页款号视图
            Map<Long, List<ProductItemCustomerVO>> customerGroups = customerViews.stream()
                    .collect(Collectors.groupingBy(ProductItemCustomerVO::getItemId));
            items.forEach(item -> item.setCustomers(customerGroups.getOrDefault(item.getId(), List.of())));
        }
        pageDesign.fill(ITEM,items);
        auditUsers.fillAuditNames(items, ITEM, false);
        for (var row : items) clearStaffIds(row);
        return PageUtil.convert2PageResult(page, items);
    }

    /**
     * 加载可见款号，按关联字段权补齐明细，文件及跨档案信息按来源复核。
     *
     * 执行流程：限制归属 -> 加载允许查看的明细 -> 补充可见的来源和图片。
     *
     * @param id 目标款号主键
     * @param ownerSetId 内建子款的套装主键
     * @return 按权限组装的详情
     */
    @Override
    @Transactional(readOnly = true)
    public ProductItemVO queryDetail(Long id, Long ownerSetId) {
        log.info("款号档案 - 查询详情, itemId: {}", id);
        // 来自已校验的款号或本次合法创建输入。
        var displayScope=resolver.read(DataScopeTypeEnum.PRODUCT_ITEM);
        var selection=Wrappers.lambdaQuery(ProductItemEntity.class).eq(ProductItemEntity::getId,id);
        var items=ownerSetId==null ? index(super.list(scopes.read(selection,DataScopeTypeEnum.PRODUCT_ITEM,
                ProductItemEntity::getDepartmentId)),ProductItemEntity::getId) : visible(List.of(id,ownerSetId));
        ProductItemEntity item = target(items,id,ownerSetId);
        // 仅按登记的输出模型组装，避免直接返回实体。
        ProductItemVO out = BeanUtil.copy(item, ProductItemVO.class);
        maskOrderAllowance(List.of(out));
        // 只投影手续状态，不泄露送审客户主键。
        out.setQuoteSubmittedFlag(item.getQuoteCustomerId()!=null);
        var tech = techDao.selectById(id);
        if (tech != null) {
            if (fields.canView(ITEM, "measurements")) out.setMeasurements(tech.getMeasurements());
            if (fields.canView(ITEM, "crafts")) out.setCrafts(tech.getCrafts());
            if (fields.canView(ITEM, "operations")) out.setOperations(tech.getOperations());
            if (fields.canView(ITEM, "attachments") && tech.getAttachments() != null) {
                out.setAttachments(tech.getAttachments());
                if (fields.canView("productItemAttachment", "approvedFlag")) {
                    // 按真实文件键和正文顺序回读，缺失的绑定不以列表下标补齐。
                    var links = index(super.baseMapper.readAttachments(id, displayScope), link -> link.getFileId().toString());
                    out.setAttachmentReviews(tech.getAttachments().stream().map(links::get).filter(Objects::nonNull).toList());
                }
                if (!tech.getAttachments().isEmpty()) {
                    out.setAttachmentFiles(fileService.getFileListByIds(tech.getAttachments().stream().map(Long::valueOf).toList()));
                }
            }
        }
        if (fields.canView(ITEM, "materials")) {
            out.setMaterials(materials.read(item.getId()));
        }
        if (fields.canView(ITEM, "colors")) {
            out.setColors(BeanUtil.copyList(super.baseMapper.readColors(id, false, displayScope), ProductItemColorVO.class));
        }
        if (fields.canView(ITEM, "sizes")) {
            out.setSizes(BeanUtil.copyList(super.baseMapper.readSizes(id, false, displayScope), ProductItemSizeVO.class));
        }
        if (fields.canView(ITEM, "images")) {
            out.setImages(BeanUtil.copyList(super.baseMapper.readImages(id, false, displayScope), ProductItemImageVO.class));
            if (!fields.canView("productItemImage", "approvedFlag")) {
                out.getImages().forEach(image -> image.setApprovedFlag(null));
            }
        }
        if (canReadFactories()) {
            out.setFactories(super.baseMapper.factoryViews(List.of(id), displayScope));
        }
        // 详情读取款号客户统一走客户查询门禁，无权时保持 null 不返回关联键
        if (canReadCustomers()) {
            out.setCustomers(assembleCustomerViews(super.baseMapper.readCustomers(id, false, displayScope)));
        }
        if (fields.canView(ITEM, "brands")) {
            // 关联主键属于本款，名称仍按品牌自身范围过滤。
            List<ProductItemBrandVO> brands = BeanUtil.copyList(super.baseMapper.readBrands(id, false, displayScope), ProductItemBrandVO.class);
            if (!brands.isEmpty() && canShowBrandNames()) {
                // 按共同业务主键去重，保证锁顺序一致。
                List<Long> ids = brands.stream().map(ProductItemBrandVO::getBrandId).toList();
                // 将范围内的品牌名与关系主键分开定位。
                Map<Long, ProductItemBrandVO> byId = index(super.baseMapper.queryBrandNames(ids,
                        resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)), ProductItemBrandVO::getBrandId);
                for (ProductItemBrandVO link : brands) {
                    // 未命中来源时保留关系，不返回额外名称。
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
            // 原款号内嵌规格沿用原字段权限，并与独立条码、价格页取交集。
            // 条码、审码和子款列由独立条码页面授权，原规格入口不能绕过来源查询权。
            boolean barcodeVisible = StpAdminUtil.hasPermission("product:barcode:query");
            if (!barcodeVisible || !fields.canView(BARCODE, "barcode")) out.getSkus().forEach(s -> s.setBarcode(null));
            for (String key : VARIANT_TEXT) {
                if (!barcodeVisible || !fields.canView(BARCODE, key)) {
                    out.getSkus().forEach(s -> new BeanWrapperImpl(s).setPropertyValue(key, null));
                }
            }
            if (!barcodeVisible || !fields.canView(BARCODE, "barcodeApprovedFlag")) {
                out.getSkus().forEach(s -> s.setBarcodeApprovedFlag(null));
            }
            maskEmbeddedPrices(out.getSkus(),StpAdminUtil.hasPermission("product:price:query"));
        }
        if (fields.canView(ITEM, "parts") && item.getSetFlag()) {
            // 按组成行主键定位实际对应的规格。
            List<ProductSetPartVO> links = BeanUtil.copyList(super.baseMapper.readParts(id, false, displayScope), ProductSetPartVO.class);
            // 仅取本次涉及且授权可见的子款。
            Map<Long, ProductItemEntity> children = visible(links.stream().map(ProductSetPartVO::getChildItemId).toList());
            // 只有归属合法且能读取的子款才可回显规格对照。
            Set<Long> visibleParts = new HashSet<>();
            for (ProductSetPartVO link : links) {
                // 内建款只能在当前所属套装中使用。
                ProductItemEntity child = children.get(link.getChildItemId());
                if (child != null && !child.getSetFlag() && (child.getOwnerSetId() == null || id.equals(child.getOwnerSetId()))) {
                    visibleParts.add(link.getId());
                    if (fields.canView(ITEM, "code")) {
                        link.setChildCode(child.getCode());
                    }
                    if (fields.canView(ITEM, "name")) {
                        link.setChildName(child.getName());
                    }
                    link.setOwnerSetId(child.getOwnerSetId());
                }
            }
            // 隐藏无来源权限的组成行，避免工作簿和动态列带出关联子款。整组写入仍会锁定全部原组成。
            out.setParts(links.stream().filter(link -> visibleParts.contains(link.getId())).toList());
            if (fields.canView(ITEM, "mappings") && fields.canView(ITEM, "skus")) {
                // 跨范围子款不能借拆件对照泄漏子规格。
                out.setMappings(BeanUtil.copyList(super.baseMapper.listMappings(id, displayScope).stream()
                        .filter(m -> visibleParts.contains(m.getPartId())).toList(), ProductSetSkuVO.class));
            }
        }
        attachImages(out);
        pageDesign.fillRows(ITEM,id,"colors",out.getColors(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"skus",out.getSkus(), ProductSkuVO::getId);
        pageDesign.fillRows(ITEM,id,"mappings",out.getMappings(), ProductSetSkuVO::getId);
        pageDesign.fillRows(ITEM,id,"sizes",out.getSizes(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"factories",out.getFactories(), r -> r.getFactoryId());
        pageDesign.fillRows(ITEM,id,"materials",out.getMaterials(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"brands",out.getBrands(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"customers",out.getCustomers(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"parts",out.getParts(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"measurements",out.getMeasurements(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"crafts",out.getCrafts(), r -> r.getId());
        pageDesign.fillRows(ITEM,id,"operations",out.getOperations(), r -> r.getId());
        pageDesign.fill(ITEM,List.of(out));
        auditUsers.fillAuditNames(List.of(out), ITEM, true);
        fillStaff(out);
        return out;
    }

    /** 价格、审价与有效期按独立页面操作权和原始字段权取交集，导出与通知前一并清除。 */
    private void maskEmbeddedPrices(List<ProductSkuVO> rows, boolean queryPrice) {
        for (String key : List.of("tagPrice","outPrice","costPrice","priceApprovedFlag","effectiveFrom","effectiveTo")) {
            if (!queryPrice || !fields.canView(PRICE,key)) {
                rows.forEach(s -> new BeanWrapperImpl(s).setPropertyValue(key,null));
            }
        }
    }

    /** 执行流程：按真实文件键查款图和款色图归属 -> 复核查看权和记录范围 -> 无可见来源时拒绝。 */
    @Override
    @Transactional(readOnly = true)
    public void checkImageAccess(String fileKey) {
        boolean query = StpAdminUtil.hasPermission("product:item:query");
        int access = super.baseMapper.imageAccess(fileKey,resolver.read(DataScopeTypeEnum.PRODUCT_ITEM),
                query && fields.canView(ITEM,"images"),query && fields.canView(ITEM,"colors"),
                query && fields.canView(ITEM,"parts"), query && fields.canView(ITEM,"attachments"));
        if (access != 0 && access != 2) throw failure(UserErrorCode.NO_PERMISSION,"无权读取款号图片或技术附件");
        // 技术资料原件和图片按各组授权复核，历史移除关系不能退回普通文件权限。
        itemTech.checkFileAccess(fileKey);
        if (access == 2) RequestUtil.verifyCurrentSession();
    }

    /**
     * 同一张文件可被多个款色复用，去重后一次批量获取。
     *
     * 执行流程：收集款图和款色图片 -> 批量取文件 -> 分别回填对应槽位。
     *
     * @param out 仅包含可见关联的展示对象
     */
    private void attachImages(ProductItemVO out) {
        // 款色与款图共用文件时只查询一次。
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
        // 收集图片文件，避免相同文件重复请求。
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

    /**
     * 统一空白选填文本，保留合法的零值。
     *
     * 执行流程：清除两端空白 -> 无内容时转空。
     *
     * @param value 待规范的文本
     * @return 去除空白后的可空文本
     */
    private static String trim(String value) {
        return StringUtils.stripToNull(value);
    }

    /**
     * 校验新增或变更的人员、分类、风格、尺码组和字典，不追改原先已选资料。
     *
     * 执行流程：先锁分类风格及尺码组 -> 核对变更的人员范围和字典归属。
     *
     * @param old 加锁后的原值
     * @param next 本次希望保存的值
     */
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
        // 员工按主键有序加锁，避免多岗位交叉锁定。
        Set<Long> employees = new TreeSet<>();
        addEmployee(employees, old.getTechnologistId(), next.getTechnologistId());
        addEmployee(employees, old.getMarkerMakerId(), next.getMarkerMakerId());
        addEmployee(employees, old.getPatternMakerId(), next.getPatternMakerId());
        addEmployee(employees, old.getDraftsmanId(), next.getDraftsmanId());
        for (Long id : employees) {
            // 员工需处于当前登录人的独立人员范围内。
            var user = userDao.lockTarget(id, resolver.resolve(DataScopeTypeEnum.USER));
            check(user != null && !user.getDisabledFlag(), "员工不可选");
        }
        // 按字典编码核对所属，防止把其他字典项当成当前值。
        Map<String, Long> expected = new HashMap<>();
        if (next.getProductYear() != null && !Objects.equals(old.getProductYear(), next.getProductYear())) {
            check(super.baseMapper.validProductYear(next.getProductYear()), "年份必须选用有效的年份字典项");
        }
        addDictionary(expected, DICTIONARIES.get("unitId"), old.getUnitId(), next.getUnitId());
        addDictionary(expected, DICTIONARIES.get("seasonId"), old.getSeasonId(), next.getSeasonId());
        addDictionary(expected, DICTIONARIES.get("seriesId"), old.getSeriesId(), next.getSeriesId());
        addDictionary(expected, DICTIONARIES.get("waveId"), old.getWaveId(), next.getWaveId());
        addDictionary(expected, DICTIONARIES.get("genderId"), old.getGenderId(), next.getGenderId());
        addDictionary(expected, DICTIONARIES.get("sampleStageId"), old.getSampleStageId(), next.getSampleStageId());
        addDictionary(expected, DICTIONARIES.get("fabricSeriesId"), old.getFabricSeriesId(), next.getFabricSeriesId());
        boolean pendingTheme = next.getTheme() != null && !Objects.equals(old.getTheme(), next.getTheme());
        if (!expected.isEmpty() || pendingTheme) {
            Set<String> codes = new HashSet<>(expected.keySet());
            if (pendingTheme) {
                codes.add(DICTIONARIES.get("theme"));
            }
            for (var opt : super.baseMapper.optionRows(codes)) {
                if (Boolean.FALSE.equals(opt.getDisabledFlag()) && Boolean.FALSE.equals(opt.getDictDisabledFlag())) {
                    expected.remove(opt.getDictCode(), opt.getId());
                    if (pendingTheme && DICTIONARIES.get("theme").equals(opt.getDictCode())
                            && next.getTheme().equals(opt.getDataValue())) {
                        pendingTheme = false;
                    }
                }
            }
            check(expected.isEmpty() && !pendingTheme, "款号字典项与所属字典不符或已停用");
        }
    }

    /**
     * 排除未改动及主动清空的可选关系。
     *
     * 执行流程：过滤清空 -> 比较来源主键。
     *
     * @param previous 本次变更前的值
     * @param replacement 新选择的关联主键
     * @return 是否需校验新增来源
     */
    private static boolean changed(Long previous, Long replacement) {
        return replacement != null && !replacement.equals(previous);
    }

    /**
     * 汇总新关联员工，后续按主键去重加锁。
     *
     * 执行流程：排除未变更关联 -> 收集主键。
     *
     * @param ids 需批量核对的业务主键
     * @param old 加锁后的原值
     * @param next 本次希望保存的值
     */
    private static void addEmployee(Set<Long> ids, Long old, Long next) {
        if (changed(old, next)) {
            ids.add(next);
        }
    }

    /**
     * 字典按期望所属编码和真实主键同时验证。
     *
     * 执行流程：识别变更 -> 登记字典编码和主键。
     *
     * @param map 待验证的字典编码与项主键
     * @param code 对应字段使用的字典编码
     * @param old 加锁后的原值
     * @param next 本次希望保存的值
     */
    private static void addDictionary(Map<String, Long> map, String code, Long old, Long next) {
        if (changed(old, next)) {
            map.put(code, next);
        }
    }

    /**
     * 从登录身份取得业务归属，指定部门权限不能创建自己无权访问的记录。
     *
     * 执行流程：读取会话部门 -> 核实创建人的可见性。
     *
     * @return 当前建档部门
     */
    private Long creationDepartment() {
        // 建档归属由服务器从真实员工身份取得。
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        // 仅指定部门的授权须覆盖建档部门。
        ResolvedDataScope allowed = scope();
        if (department == null || department <= 0 || allowed.kind() == ResolvedDataScope.Kind.NONE
                || (allowed.kind() == ResolvedDataScope.Kind.DEPARTMENTS && !allowed.departmentIds().contains(department))) {
            throw failure(UserErrorCode.NO_PERMISSION, "当前部门不在可建档范围");
        }
        return department;
    }

    /** 建档依据最终授权选择默认值。未启用任何阶段或显式选择不可见的阶段一律拒绝。 */
    private boolean creationStage(Boolean requested) {
        var stage = scope().productStage();
        boolean design = requested != null ? requested : stage == ResolvedDataScope.ProductStage.DESIGN;
        if (!stage.allows(design)) throw failure(UserErrorCode.NO_PERMISSION, "没有该类款号的建档权限");
        return design;
    }

    /**
     * 重新加入历史同款时使用原主键和创建归属，不能用新增权限覆盖历史资料。
     *
     * 执行流程：校验编辑权 -> 条件恢复 -> 重读最新版本。
     *
     * @param old 加锁后的原值
     * @return 恢复后的最新款号
     */
    private ProductItemEntity restore(ProductItemEntity old) {
        requireAction("update");
        ProductItemService.requireFormalEdit(old.getDesignFlag());
        RequestUtil.verifyCurrentSession();
        matched(super.baseMapper.restore(old.getId(), old.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now(), scope()) == 1);
        return super.baseMapper.lockItems(List.of(old.getId()), scope()).get(0);
    }

    /**
     * 初始化建档归属与状态；独立新款、套装与内建款共用。
     *
     * 执行流程：绑定部门 -> 设置创建默认状态 -> 保存主档。
     *
     * @param item 当前所属款号
     */
    private void insertItem(ProductItemEntity item) {
        item.setDepartmentId(creationDepartment());
        item.setSetFlag(Boolean.TRUE.equals(item.getSetFlag()));
        item.setSplitBrandFlag(Boolean.TRUE.equals(item.getSplitBrandFlag()));
        item.setDisabledFlag(false);
        // 新款、复制款及内建款均须独立取得许可，禁止从来源档案继承。
        item.setOrderAllowedFlag(false);
        item.setOrderAllowedTime(null);
        item.setMeasurementsApprovedFlag(false);
        item.setCraftsApprovedFlag(false);
        item.setVersion(0);
        matched(super.save(item));
    }

    /**
     * 新增款号与所选明细，全部明细检查失败时一并回滚。
     *
     * 执行流程：规范化输入 -> 恢复同码历史款或新建 -> 同事务写入关系。
     *
     * @param input 已经绑定并校验的请求
     * @return 按字符串返回的款号主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增款号")
    public String create(ProductItemAddDTO input) {
        // 仅检查请求中实际提交的明细，避免将历史恢复时服务端补齐的列误判为客户端写入。
        checkOpenDetailFields(input.getColors(), input.getSizes(), input.getCustomers());
        try {
            return createAggregate(input, false);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "款号编码或明细关系已存在，请核对后重试");
        }
    }

    /** 同步新增只认来源主键，历史同码不代表同一款。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "接收新增款号")
    public String createFromArchive(ProductItemAddDTO input) {
        checkOpenDetailFields(input.getColors(), input.getSizes(), input.getCustomers());
        return createAggregate(input, true);
    }

    /**
     * 在创建事务中保存款号。
     *
     * 执行流程：查询同码历史记录 -> 恢复或插入主档 -> 保存明细并复核会话。
     *
     * @param input 已经绑定并校验的创建请求
     * @return 款号主键
     */
    private String createAggregate(ProductItemAddDTO input, boolean archive) {
        // 选择建档入口不能成为未授权阶段读取或已存款号转款的旁路。
        Boolean initialStage = input.getInitialDesignFlag();
        if (initialStage != null) {
            requireAction("query");
            requireView(ITEM, "designFlag");
        }
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = BeanUtil.copy(input, ProductItemEntity.class);
        item.setDesignFlag(creationStage(initialStage));
        // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
        item.setAutoCode(StringUtils.isBlank(item.getCode()));
        if (item.getAutoCode()) item.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_ITEM));
        normalize(item, archive);
        creationDepartment();
        // 按唯一键查找可见的历史关系用于恢复。
        ProductItemEntity previous = archive || item.getAutoCode() ? null : super.baseMapper.lockDeleted(item, scope());
        if (previous != null) {
            // 同码恢复保持原阶段。不能按另一个入口恢复后误认为资料已经转款。
            check(initialStage == null || Objects.equals(initialStage, previous.getDesignFlag()),
                    "同码历史款号的阶段与当前入口不一致，请核实后从对应入口恢复");
            // 历史资料只覆盖本次合法提交的字段。
            ProductItemEntity restored = restore(previous);
            // 仅提交获准变更的字段和版本。
            ProductItemUpdateDTO patch = BeanUtil.copy(input, ProductItemUpdateDTO.class);
            patch.setId(restored.getId());
            patch.setVersion(restored.getVersion());
            RequestUtil.recordSubmittedProperties(patch, RequestUtil.getSubmittedProperties(input));
            updateAggregate(patch, true, false, false);
            return restored.getId().toString();
        }
        // 仅取本次涉及且授权可见的子款。
        Map<Long, ProductItemEntity> children = lock(null, null, null, input.getParts());
        verifyReferences(new ProductItemEntity(), item);
        itemPolicy.validate(null, item);
        RequestUtil.verifyCurrentSession();
        // 先锁定所有新增品牌，避免与停用检查交叉持锁。
        lockAddedBrands(input.getBrands());
        pageDesign.validateRequired(ITEM, item, null);
        insertItem(item);
        pageDesign.save(ITEM,item.getId(),input.getExtensions(),true);
        log.info("款号档案 - 创建, itemId: {}", item.getId());
        syncDetails(item, BeanUtil.copy(input, ProductItemUpdateDTO.class), children, List.of(), false);
        RequestUtil.verifyCurrentSession();
        return item.getId().toString();
    }

    /**
     * 修改时复用业务字段过滤结果，校验组合不可改配和换组条件，并推进一次聚合版本。
     *
     * 执行流程：锁定范围内的原值 -> 合并输入 -> 校验不可变身份 -> 保存资料和明细差异。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id", operation = "修改款号")
    public void update(ProductItemUpdateDTO input) {
        // 普通修改与已审强改共用款号唯一约束及冲突提示。
        updateExisting(input, false);
    }

    /** 来源改码不能去空格，避免把不同来源编码折叠到同一业务键。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "接收修改款号")
    public void updateFromArchive(ProductItemUpdateDTO input) {
        checkOpenDetailFields(input.getColors(), input.getSizes(), input.getCustomers());
        updateAggregate(input, false, false, true);
    }

    /**
     * 执行流程：按申请类型锁定并更新款号 -> 同归属款号或明细唯一键冲突时回滚并提示。
     * @param input 已绑定权限的差异字段
     * @param force 是否已经核验批准后强改的操作权
     */
    private void updateExisting(ProductItemUpdateDTO input, boolean force) {
        checkOpenDetailFields(input.getColors(), input.getSizes(), input.getCustomers());
        try {
            updateAggregate(input, false, force, false);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "款号编码或明细关系已存在，请核对后重试");
        }
    }

    /**
     * 开放应用整组提交款色、款码和客户时，复核各行独立控制的可选列。
     * 仅使用反序列化期间记下的提交键，省略的列保留原值，启停和客户改配仍由专用流程校验。
     * @param colors 款色输入
     * @param sizes 款码输入
     * @param customers 客户关系输入
     */
    private void checkOpenDetailFields(List<ProductItemColorUpdateDTO> colors, List<ProductItemSizeUpdateDTO> sizes,
                                       List<ProductItemCustomerUpdateDTO> customers) {
        if (RequestUtil.getOpenAccount() == null) return;
        if (colors != null) {
            for (var row : colors) {
                for (String key : row.getSubmittedExtras()) fields.requireEdit("productItemColor", key);
            }
        }
        if (sizes != null) {
            for (var row : sizes) {
                for (String key : row.getSubmittedExtras()) fields.requireEdit("productItemSize", key);
                if (row.isPriceSubmitted()) fields.requireEdit("productItemSize", "outPrice");
            }
        }
        if (customers != null) {
            for (var row : customers) {
                for (String key : row.getSubmittedFields()) {
                    // 现存关系的客户主键仅供核对归属，新关联才需要改配权限。
                    if ("customerId".equals(key) && row.getId() != null) continue;
                    fields.requireEdit(ITEM_CUSTOMER, key);
                }
            }
        }
    }

    /**
     * 创建时恢复和正常编辑共用本次授权字段的合并及变更检查。
     *
     * 执行流程：锁定原值 -> 合并允许字段 -> 检查引用 -> 保存明细及主档。
     *
     * @param input 已经绑定并校验的编辑请求
     */
    private void updateAggregate(ProductItemUpdateDTO input, boolean restoring, boolean force, boolean archive) {
        log.info("款号档案 - 编辑, itemId: {}", input.getId());
        // 锁定主档及关联目标后才可核实旧值。
        Map<Long, ProductItemEntity> locked = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), input.getParts());
        // 持久化原值用于版本判断与差异比较。
        ProductItemEntity old = locked.get(input.getId());
        // 正文、强改和动态值使用同一数据库阶段，内建款同时校验所属套装。
        ProductItemService.requireFormalEdit(old.getDesignFlag());
        if (old.getOwnerSetId() != null) {
            ProductItemService.requireFormalEdit(locked.get(old.getOwnerSetId()).getDesignFlag());
        }
        // 普通保存与只改动态值共用下单锁，内建款也不能绕开所属套装的限制。
        if (!force) {
            checkOrderEditable(old);
            if (old.getOwnerSetId() != null) checkOrderEditable(locked.get(old.getOwnerSetId()));
        }
        // 送审中的客户关系和款号主资料不能改动。强改保留原规格、字段与关联约束。
        check(old.getQuoteCustomerId()==null,"请先撤回送审报价");
        check(force || !Boolean.TRUE.equals(old.getApprovedFlag()),"款号已审核，请先撤审或使用强制修改");
        if (force) {
            // 强制修改仅用于已审核的独立款号，内建款遵循所属套装。
            requireView(ITEM,"approvedFlag");
            check(old.getOwnerSetId()==null && !old.getDisabledFlag() && Boolean.TRUE.equals(old.getApprovedFlag()),
                    "强制修改仅允许已审核且启用的独立款号");
        }
        // 只对实际请求没有任何固定字段的普通编辑走短路径，历史恢复和混合提交仍校验档案关系。
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (!restoring && input.getExtensions() != null && submitted != null
                && Set.of("id", "version", "ownerSetId", "extensions").containsAll(submitted)) {
            // 动态值逐项验权，真实变更才推进已锁定的款号版本，避免重写旧客户、尺码与款色。
            if (pageDesign.save(ITEM, old.getId(), input.getExtensions(), false)) touch(old);
            return;
        }
        // 缺失或无权属性继续沿用库内原值。
        ProductItemUpdateDTO merged = fields.merge(BeanUtil.copy(old, ProductItemUpdateDTO.class), input);
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = BeanUtil.copy(merged, ProductItemEntity.class);
        item.setDisabledFlag(old.getDisabledFlag());
        normalize(item, archive || Objects.equals(old.getCode(), item.getCode()));
        // 仅在款号真正变化时复核修改权，旧编码是否由系统发号不影响授权。
        if (!Objects.equals(old.getCode(), item.getCode())) {
            fields.requireEdit(ITEM, "code");
        }
        // 编辑时也遵循先品牌后规格的锁次序。
        lockAddedBrands(merged.getBrands());
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        // 换组后需逐行验证新选择的尺码来源。
        boolean groupChanged = !Objects.equals(item.getSizeGroupId(), old.getSizeGroupId());
        check(item.getSetFlag() != null && item.getSplitBrandFlag() != null, "款号类型及品牌规则不可清空");
        check(item.getOwnerSetId() == null || !item.getSetFlag(), "内建款不能再设为套装");
        if (!skus.isEmpty()) {
            // 规格按款号主键关联。更正显示编码时保留已发条码、原规格组合及历史单据。
            check(!groupChanged && old.getSetFlag().equals(item.getSetFlag())
                    && old.getSplitBrandFlag().equals(item.getSplitBrandFlag()), "已有规格，不能更换类型、品牌规则或尺码组");
        }
        if (!old.getSetFlag() && item.getSetFlag()) {
            check(!partDao.exists(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                    .eq(ProductSetPartEntity::getChildItemId, item.getId())), "其他套装已引用的普通款不能改为套装");
        }
        if (old.getSetFlag() && !item.getSetFlag()) {
            check(super.baseMapper.readParts(old.getId(), false, scope()).isEmpty(), "请先移除全部组成");
        }
        verifyReferences(old, item);
        itemPolicy.validate(restoring ? null : old, item);
        if (restoring && merged.getCustomers() == null) {
            itemPolicy.validateCustomers(item.getId(), super.baseMapper.readCustomers(item.getId(), false, scope()));
        }
        pageDesign.validateRequired(ITEM, item, old);
        RequestUtil.verifyCurrentSession();
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = syncDetails(item, merged, locked, skus, groupChanged);
        changed |= pageDesign.save(ITEM,old.getId(),input.getExtensions(),false);
        saveChanges(old, item, changed);
    }


    /**
     * 同一表单中的关系整组同步，未提交的组始终保留，显式空数组清空。
     *
     * 执行流程：依次核对已提交关系 -> 换组时额外检查来源 -> 汇总变动。
     *
     * @param item 当前所属款号
     * @param form 合并后的本次输入
     * @param children 已锁定的子款索引
     * @param skus 本次已锁定的相关规格
     * @param groupChanged 是否需要复核全部尺码来源
     * @return 是否存在实际变更
     */
    private boolean syncDetails(ProductItemEntity item, ProductItemUpdateDTO form, Map<Long, ProductItemEntity> children,
                                List<ProductSkuEntity> skus, boolean groupChanged) {
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        // 新增分码必须等本次款色、款码一并保存后再生成。
        var defaults = new ArrayList<ProductItemMaterialEntity>();
        if (form.getMaterials() != null) {
            // 内建款只能在所属套装内维护每件用料，禁止继承整套的自动分码或报价数量。
            if (item.getOwnerSetId() != null) {
                verifyChildMaterials(children.get(item.getId()), children.get(item.getOwnerSetId()));
                changed |= materials.saveChild(item.getId(), form.getMaterials());
            } else {
                changed |= materials.save(item.getId(), form.getMaterials(), defaults);
            }
        }
        if (form.getFactories() != null) {
            check(partnerArchives.canReference(PartnerArchiveEnum.FACTORY), "缺少加工厂查询或编码、名称查看权限");
            changed |= syncFactories(item.getId(), form.getFactories());
        }
        // 省略 customers 保留原值，显式传入集合（含空集合）进入客户关系同步与逐列权限核验
        if (form.getCustomers() != null) {
            changed |= syncCustomers(item, form.getCustomers());
        }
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
        if (form.getColors() != null || form.getSizes() != null || form.getMaterials() != null) {
            materials.verifyVariants(item.getId());
            if (!defaults.isEmpty()) itemTech.defaultConsumption(item.getId(), defaults);
        }
        var previous = children.get(item.getId());
        changed |= syncTech(item.getId(), form, previous);
        if (form.getImages() != null) {
            boolean updated = syncImages(item, form.getImages());
            check(!updated || previous == null || !Boolean.TRUE.equals(previous.getImagesApprovedFlag()), "款图已审核，请先撤审");
            changed |= updated;
        }
        if (form.getParts() != null) {
            boolean updated = syncParts(item, form.getParts(), children, skus);
            check(!updated || previous == null || !Boolean.TRUE.equals(previous.getPartsApprovedFlag()), "套装组成已审核，请先撤审");
            changed |= updated;
        }
        if (form.getSkus() != null && !form.getSkus().isEmpty()) {
            changed |= syncSkuFields(item.getId(),skus,form.getSkus());
        }
        return changed;
    }

    /**
     * 执行流程：校验整组权限 -> 按本款已锁定的规格复核行版本 -> 仅合并指定行的动态列。
     * @param owner 已锁定的款号
     * @param skus 已加锁的规格
     * @param rows 本次修改的行，不允许借此变更条码、价格、审核状态或删除规格
     * @return 是否需要推进款号版本
     */
    private boolean syncSkuFields(Long owner, List<ProductSkuEntity> skus, List<ProductItemUpdateDTO.SkuRow> rows) {
        requireView(ITEM,"skus");
        fields.requireEdit(ITEM,"skus");
        // 主表版本控制动态值并发，规格版本额外防止把数据写入已经换色、换码的行。
        Map<Long, ProductSkuEntity> current = index(skus, ProductSkuEntity::getId);
        for (var row : rows) {
            ProductSkuEntity sku = current.remove(row.getId());
            check(sku != null && owner.equals(sku.getItemId()), "规格不属于当前款号或重复提交");
            matched(Objects.equals(sku.getVersion(),row.getVersion()));
        }
        var keys = rows.stream().map(ProductItemUpdateDTO.SkuRow::getId).toList();
        return pageDesign.saveRowChanges(ITEM,owner,"skus",rows,keys,keys,Set.of());
    }

    /**
     * 每条来源仅在新增或重新选择时按新范围检查，原始款色已保存的实际资料不追改。
     *
     * 执行流程：核对新增来源资格 -> 核对内胆成对 -> 验证规格占用。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @param skus 本次已锁定的相关规格
     */
    private void validateColor(ProductItemColorEntity old, ProductItemColorEntity row, List<ProductSkuEntity> skus) {
        if (changed(old.getColorId(), row.getColorId())) {
            check(super.baseMapper.lockColor(row.getColorId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR)) != null,
                    "标准色未审核、停用、仅限物料或不可选");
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

    /**
     * 来源尺码须仍在当前选组，换组不影响手工录入行。
     *
     * 执行流程：核对尺码组和来源 -> 校验规格占用及启停。
     *
     * @param item 当前所属款号
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @param skus 本次已锁定的相关规格
     * @param groupChanged 是否需要复核全部尺码来源
     */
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

    /**
     * 款色或款码启停独立校验功能与字段权，无权且未提交时保留原状态。
     *
     * 执行流程：未提交时沿用旧状态 -> 有变化时核对功能与字段。
     *
     * @param previous 本次变更前的值
     * @param next 本次希望保存的值
     * @param resource 授权资源编码
     * @return 最终保存的停用标记
     */
    private boolean detailStatus(Boolean previous, Boolean next, String resource) {
        // 新建款色和款码默认启用。
        boolean old = Boolean.TRUE.equals(previous);
        if (next == null || next == old) {
            return old;
        }
        requireAction("status");
        fields.requireEdit(resource, "disabledFlag");
        return next;
    }

    /**
     * 图片必须引用真实可用的文件记录，不接受客户端拼接的文件路径。
     *
     * 执行流程：移除空引用 -> 查询文件并拒绝缺失项。
     *
     * @param ids 需批量核对的业务主键
     */
    private void verifyFiles(Set<Long> ids) {
        ids.remove(null);
        if (!ids.isEmpty()) {
            // 审核只核对本组已锁定关系的文件是否存在，不签发预览链接，也不借用其他资料组的预览权。
            List<FileEntity> files = fileService.listByIds(ids);
            check(files.size() == ids.size() && ids.equals(files.stream().map(FileEntity::getId).collect(Collectors.toSet())),
                    "图片或技术附件不存在或已删除");
        }
    }

    /** 新增引用须在写入关系之前核实原归属，避免将不可见款的文件转挂到可见款后读取。 */
    private void verifyNewFiles(java.util.Collection<Long> ids, boolean pictures) {
        if (ids.isEmpty()) return;
        StpAdminUtil.checkPermission("support:file:upload");
        var files = fileService.getFileListByIds(List.copyOf(ids));
        boolean manage = StpAdminUtil.hasPermission("support:file:query");
        Long user = RequestUtil.getRequestUserId();
        check(files.size() == ids.size() && files.stream().allMatch(file ->
                FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.isNotBlank(file.getFileKey())
                && (manage || user != null && user.equals(file.getCreateBy()))
                && (!pictures || StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp"))),
                "文件不存在、用途不匹配或无权引用");
        for (var file : files) checkImageAccess(file.getFileKey());
    }

    /**
     * 新增内建子款与组成在同一事务，不能通过引用关系改写其他款号。
     *
     * 执行流程：已指定子款时核对归属 -> 未指定时按编码恢复或创建内建款。
     *
     * @param item 当前所属款号
     * @param input 已经绑定并校验的请求
     * @param children 已锁定的子款索引
     * @return 子款主键
     */
    private Long resolveChild(ProductItemEntity item, ProductSetPartUpdateDTO input, Map<Long, ProductItemEntity> children) {
        if (input.getChildItemId() != null) {
            // 内建款只能在当前所属套装中使用。
            ProductItemEntity child = children.get(input.getChildItemId());
            check(child != null && !child.getSetFlag() && !child.getId().equals(item.getId())
                    && (child.getOwnerSetId() == null || child.getOwnerSetId().equals(item.getId())), "不能自引、嵌套套装或借用其他内建款");
            return child.getId();
        }
        requireAction("add");
        if (trim(input.getChildCode()) != null) fields.requireEdit(ITEM, "code");
        fields.requireEdit(ITEM, "name");
        check(input.getId() == null && trim(input.getChildName()) != null,
                "请填写内建款款名");
        // 内建款只能在当前所属套装中使用。
        ProductItemEntity child = new ProductItemEntity();
        child.setOwnerSetId(item.getId());
        child.setDesignFlag(creationStage(null));
        child.setCode(trim(input.getChildCode()));
        // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
        child.setAutoCode(StringUtils.isBlank(child.getCode()));
        if (child.getAutoCode()) child.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_ITEM));
        else child.setCode(child.getCode().strip());
        child.setName(trim(input.getChildName()));
        // 按唯一键查找可见的历史关系用于恢复。
        ProductItemEntity previous = child.getAutoCode() ? null : super.baseMapper.lockDeleted(child, scope());
        if (previous == null) {
            insertItem(child);
            return child.getId();
        }
        // 历史资料只覆盖本次合法提交的字段。
        ProductItemEntity restored = restore(previous);
        if (!child.getName().equals(restored.getName())) {
            // 仅提交获准变更的字段和版本。
            ProductItemEntity patch = new ProductItemEntity();
            patch.setName(child.getName());
            persist(restored, patch, Wrappers.lambdaUpdate(ProductItemEntity.class));
        }
        return restored.getId();
    }

    /**
     * 删除组成时清理映射并使仅属于该套装的内建款退出使用。
     *
     * 执行流程：撤销组成对照 -> 内建款无启用规格时随组成退出。
     *
     * @param part 待核对的套装组成
     * @param child 当前组成对应的子款
     */
    private void detach(ProductSetPartEntity part, ProductItemEntity child) {
        // 反向移除保护：当前套装存在未删除款工艺路线引用该子款时禁止移除套装组成
        check(productItemRouteDao == null || !productItemRouteDao.existsBySubItemId(part.getSetItemId(), part.getChildItemId()),
                "套装子款已被款工艺路线引用，无法移除");
        // 退出套装会连带删除内建款，须先检查与独立删除相同的单据引用；普通组成仅解除关系。
        if (child.getOwnerSetId() != null) {
            requireAction("delete");
            checkReviewedDetails(child);
            // 不能借删除组成绕过已审用料、物料引用或动态值的移除校验。
            check(super.baseMapper.materialRevisions(child.getId(), scope()).isEmpty(), "请先在内建子款中移除面辅料");
            check(!super.baseMapper.usedByOrder(child.getId()), "已有档案、技术资料或单据引用内建款，无法移除");
        }
        Set<Long> removedMappings = new HashSet<>();
        for (ProductSetSkuEntity link : super.baseMapper.listMappings(part.getSetItemId(), scope())) {
            if (link.getPartId().equals(part.getId())) {
                // 移除组成会同时删除映射，必须复核映射功能和对应字段。
                requireAction("mapping");
                fields.requireEdit(ITEM, "mappings");
                setMappingsDeleted(link, true);
                removedMappings.add(link.getId());
            }
        }
        if (!removedMappings.isEmpty()) {
            // 仅清理退出的组成对应的对照值。无权删除任一有值列时整笔回滚。
            pageDesign.saveRowChanges(ITEM,part.getSetItemId(),"mappings",List.of(),List.of(),List.of(),removedMappings);
        }
        if (child.getOwnerSetId() != null) {
            check(super.baseMapper.lockSkus(List.of(child.getId()), scope()).stream().allMatch(ProductSkuEntity::getDisabledFlag),
                    "请先停用内建款的启用规格");
            // 反向移除保护：内建子款退出前额外核验其自身作为主款或子款无未删除款工艺路线
            check(productItemRouteDao == null || !productItemRouteDao.existsByItemIdOrSubItemId(child.getId()),
                    "内建子款存在未删除的款工艺路线，无法移除");
            retire(child);
        }
    }

    /** 主档删除和内建子款移除共用原值，防止先删后建清空已审资料。 */
    private void checkReviewedDetails(ProductItemEntity item) {
        check(!Boolean.TRUE.equals(item.getMeasurementsApprovedFlag()) && !Boolean.TRUE.equals(item.getCraftsApprovedFlag())
                && !Boolean.TRUE.equals(item.getAttachmentsApprovedFlag()) && !Boolean.TRUE.equals(item.getImagesApprovedFlag())
                && !Boolean.TRUE.equals(item.getPartsApprovedFlag())
                && !super.baseMapper.hasApprovedFiles(item.getId(), scope()), "存在已审核的款号资料，请先撤审");
    }

    /**
     * 归属与乐观锁联合限制逻辑删除。
     *
     * 执行流程：带入当前人和时间 -> 带范围和版本撤销。
     *
     * @param item 当前所属款号
     */
    private void retire(ProductItemEntity item) {
        syncFactories(item.getId(), List.of());
        // 删除款号或移除内建子款时同步软删全部有效款号客户关系，释放主选唯一键
        for (ProductItemCustomerEntity row : super.baseMapper.readCustomers(item.getId(), false, scope())) {
            setCustomersDeleted(row, true);
        }
        RequestUtil.verifyCurrentSession();
        matched(super.baseMapper.retireItem(item.getId(), item.getVersion(),
                RequestUtil.getRequestUserId(), DateUtil.now(), scope()) == 1);
    }

    /**
     * 不允许删除已生成规格或仍被套装引用的档案。
     *
     * 执行流程：锁定并核实无引用 -> 逐类撤销关系 -> 撤销款号。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void delete(ProductItemActionDTO input) {
        log.info("款号档案 - 删除, itemId: {}", input.getId());
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = current(input);
        checkReviewedDetails(item);
        // 保留原申请的转款依据，不能单边删除已生成的目标。
        check(!Boolean.TRUE.equals(item.getApprovedFlag()) && item.getQuoteCustomerId()==null,"请先撤回送审并撤审");
        check(!applicationDao.exists(Wrappers.lambdaQuery(ProductApplicationEntity.class)
                .eq(ProductApplicationEntity::getItemId,item.getId())),"款号已由申请生成，不允许删除");
        check(!super.baseMapper.usedByOrder(item.getId()), "已有档案、技术资料或单据引用，不能删除");
        check(item.getOwnerSetId() == null, "内建款请从套装组成移除");
        check(super.baseMapper.lockSkus(List.of(item.getId()), scope()).isEmpty(), "已生成规格的款号不能删除");
        check(!partDao.exists(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                .eq(ProductSetPartEntity::getSetItemId, item.getId()).or().eq(ProductSetPartEntity::getChildItemId, item.getId())),
                "请先移除套装组成或取消套装引用");
        // 反向删除保护：存在未删除工序分类关联当前款号时禁止删除
        check(processCategoryDao == null || !processCategoryDao.existsByItemId(item.getId()),
                "款号已被工序分类引用，无法删除");
        // 反向删除保护：存在未删除款工艺路线（主款或子款）引用当前款号时禁止删除
        check(productItemRouteDao == null || !productItemRouteDao.existsByItemIdOrSubItemId(item.getId()),
                "款号已被款工艺路线引用，无法删除");
        for (var row : super.baseMapper.readColors(item.getId(), false, scope())) {
            setColorsDeleted(row, true);
        }
        // 删除整款前先复核所有款码，避免整档入口绕开逐行引用保护。
        var sizeRows = super.baseMapper.readSizes(item.getId(), false, scope());
        // 持有款号锁，无需按每个款码单独探测版单。
        checkRatioReferences(sizeRows.stream().map(ProductItemSizeEntity::getId).toList());
        for (var row : sizeRows) {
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

    /**
     * 切换主档状态前核实该款所有有效规格均已停用。
     *
     * 执行流程：核对状态权限 -> 停用前检查规格 -> 变更时更新主档。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改款号启停状态")
    public void updateStatus(ProductItemActionDTO input) {
        log.info("款号档案 - 切换状态, itemId: {}", input.getId());
        fields.requireEdit(ITEM, "disabledFlag");
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = current(input);
        check(item.getQuoteCustomerId()==null, "请先撤回送审报价");
        check(input.getDisabledFlag() != null, "缺少目标状态");
        if (item.getDisabledFlag().equals(input.getDisabledFlag())) {
            return;
        }
        if (input.getDisabledFlag()) {
            check(super.baseMapper.lockSkus(List.of(item.getId()), scope()).stream().allMatch(ProductSkuEntity::getDisabledFlag),
                    "请先停用该款的全部规格");
        }
        // 仅提交获准变更的字段和版本。
        ProductItemEntity patch = new ProductItemEntity();
        patch.setDisabledFlag(input.getDisabledFlag());
        persist(item, patch, Wrappers.lambdaUpdate(ProductItemEntity.class));
    }


    /**
     * 去除款号和其他文本的首尾空白，选填空串统一落库为 NULL。
     *
     * 执行流程：逐项裁剪文本 -> 拒绝空白款号，款名交由公司规则生成或校验。
     *
     * @param row 拟保存的明细或主档
     */
    private static void normalize(ProductItemEntity row, boolean preserveCode) {
        if (!preserveCode) row.setCode(trim(row.getCode()));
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
        check(row.getCode() != null, "款号不能为空");
    }

    /**
     * 只将实际变化的值加入更新，包含主动清空与零值；小数按业务数值比较。
     *
     * 执行流程：比较字段原值与新值 -> 仅对差异登记赋值。
     *
     * @param update 本次更新的受控条件
     * @param getter 可持久化字段引用
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private static <T> boolean assign(LambdaUpdateWrapper<T> update, SFunction<T, ?> getter, T old, T row) {
        // 取出持久化原值，支持可空业务列。
        Object before = getter.apply(old);
        // 新值允许零和显式清空。
        Object after = getter.apply(row);
        if (Objects.equals(before, after) || (before instanceof BigDecimal a && after instanceof BigDecimal b && a.compareTo(b) == 0)) {
            return false;
        }
        update.set(getter, after);
        return true;
    }

    /**
     * 仅更新实际变化的主表列，子项单独变更也须推进主档版本。
     *
     * 执行流程：主表字段逐项比对 -> 主档或关系变化时更新版本。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @param changed 已发现的明细变动
     */
    private void saveChanges(ProductItemEntity old, ProductItemEntity row, boolean changed) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductItemEntity.class);
        // 改号与来源标识在同一次版本更新中落库，未改号时保留原发号方式。
        if (assign(update, ProductItemEntity::getCode, old, row)) {
            update.set(ProductItemEntity::getAutoCode, false);
            changed = true;
        }
        changed |= assign(update, ProductItemEntity::getName, old, row);
        changed |= assign(update, ProductItemEntity::getNameEn, old, row);
        changed |= assign(update, ProductItemEntity::getNameTw, old, row);
        changed |= assign(update, ProductItemEntity::getNameVi, old, row);
        changed |= assign(update, ProductItemEntity::getNameJa, old, row);
        changed |= assign(update, ProductItemEntity::getSetFlag, old, row);
        changed |= assign(update, ProductItemEntity::getSplitBrandFlag, old, row);
        changed |= assign(update, ProductItemEntity::getCategoryId, old, row);
        changed |= assign(update, ProductItemEntity::getStyleId, old, row);
        changed |= assign(update, ProductItemEntity::getDesignNo, old, row);
        changed |= assign(update, ProductItemEntity::getDesigner, old, row);
        changed |= assign(update, ProductItemEntity::getDesignDescription, old, row);
        changed |= assign(update, ProductItemEntity::getUnitId, old, row);
        changed |= assign(update, ProductItemEntity::getProductYear, old, row);
        changed |= assign(update, ProductItemEntity::getSeasonId, old, row);
        changed |= assign(update, ProductItemEntity::getSeriesId, old, row);
        changed |= assign(update, ProductItemEntity::getWaveId, old, row);
        changed |= assign(update, ProductItemEntity::getGenderId, old, row);
        changed |= assign(update, ProductItemEntity::getTheme, old, row);
        changed |= assign(update, ProductItemEntity::getSampleStageId, old, row);
        changed |= assign(update, ProductItemEntity::getSizeGroupId, old, row);
        changed |= assign(update, ProductItemEntity::getProductionType, old, row);
        changed |= assign(update, ProductItemEntity::getTechnologistId, old, row);
        changed |= assign(update, ProductItemEntity::getMarkerMakerId, old, row);
        changed |= assign(update, ProductItemEntity::getPatternMakerId, old, row);
        changed |= assign(update, ProductItemEntity::getDraftsmanId, old, row);
        changed |= assign(update, ProductItemEntity::getProductionMinutes, old, row);
        changed |= assign(update, ProductItemEntity::getFabricSeriesId, old, row);
        changed |= assign(update, ProductItemEntity::getComposition1, old, row);
        changed |= assign(update, ProductItemEntity::getComposition2, old, row);
        changed |= assign(update, ProductItemEntity::getComposition3, old, row);
        changed |= assign(update, ProductItemEntity::getWashing, old, row);
        changed |= assign(update, ProductItemEntity::getExecutionStandard, old, row);
        changed |= assign(update, ProductItemEntity::getSafetyCategory, old, row);
        changed |= assign(update, ProductItemEntity::getDescription, old, row);
        changed |= assign(update, ProductItemEntity::getReferenceUrl, old, row);
        changed |= assign(update, ProductItemEntity::getRemark, old, row);
        changed |= assign(update, ProductItemEntity::getTagPrice, old, row);
        changed |= assign(update, ProductItemEntity::getOutPrice, old, row);
        changed |= assign(update, ProductItemEntity::getCostPrice, old, row);
        changed |= assign(update, ProductItemEntity::getProcessingPrice, old, row);
        changed |= assign(update, ProductItemEntity::getDevelopmentPrice, old, row);
        changed |= assign(update, ProductItemEntity::getBulkPrice, old, row);
        changed |= assign(update, ProductItemEntity::getVolume, old, row);
        if (changed) {
            persist(old, new ProductItemEntity(), update);
        }
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销款号品牌，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setBrandsDeleted(ProductItemBrandEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeBrandsDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
        row.setPrimaryFlag(false);
    }

    /**
     * 按款号品牌唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param item 当前所属款号
     * @param forms 本次提交的整组明细
     * @param skus 本次已锁定的相关规格
     * @return 是否存在实际变更
     */
    private boolean syncBrands(ProductItemEntity item, List<ProductItemBrandUpdateDTO> forms, List<ProductSkuEntity> skus) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = item.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductItemBrandEntity> existing = super.baseMapper.readBrands(owner, false, scope());
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductItemBrandEntity> active = index(existing, ProductItemBrandEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<Long, ProductItemBrandEntity> history = index(super.baseMapper.readBrands(owner, true, scope()), ProductItemBrandEntity::getBrandId);
        // 先验证整组数据，避免请求顺序影响主选切换。
        List<ProductItemBrandEntity> requested = new ArrayList<>();
        for (ProductItemBrandUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
            ProductItemBrandEntity row = BeanUtil.copy(form, ProductItemBrandEntity.class);
            row.setItemId(owner);
            row.setPrimaryFlag(Boolean.TRUE.equals(row.getPrimaryFlag()));
            // 持久化原值用于版本判断与差异比较。
            ProductItemBrandEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款号品牌行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getBrandId().equals(old.getBrandId()), "不能改配款号品牌关系，请移除后重新添加");
            }
            requested.add(row);
        }
        check(requested.stream().filter(ProductItemBrandEntity::getPrimaryFlag).count() == (requested.isEmpty() ? 0 : 1), "已选品牌须指定一个主品牌");
        index(requested, ProductItemBrandEntity::getBrandId);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemBrandId())), "规格已经引用款号品牌，不能移除");
            setBrandsDeleted(removed, true);
            history.put(removed.getBrandId(), removed);
        }
        var submittedOrder = List.copyOf(requested);
        requested.sort(Comparator.comparing(ProductItemBrandEntity::getPrimaryFlag));
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductItemBrandEntity> current = index(existing, ProductItemBrandEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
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
            row.setId(old.getId());
        }
        changed |= pageDesign.saveRows(ITEM,owner,"brands",forms,forms.stream().map(r -> r.getId()).toList(),
                submittedOrder.stream().map(r -> r.getId()).toList(),false);
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的款号品牌列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateBrands(ProductItemBrandEntity old, ProductItemBrandEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductItemBrandEntity.class)
                .eq(ProductItemBrandEntity::getId, old.getId()).eq(ProductItemBrandEntity::getItemId, old.getItemId());
        update.eq(ProductItemBrandEntity::getPrimaryFlag, old.getPrimaryFlag());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductItemBrandEntity::getPrimaryFlag, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductItemBrandEntity patch = new ProductItemBrandEntity();
            patch.setVersion(old.getVersion());
            matched(brandDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销款号图片，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setImagesDeleted(ProductItemImageEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeImagesDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /**
     * 已审文件不能遗漏或被其他存量行跨过。插入新行、删除未审行引起的位置平移仍可保存。
     *
     * @param before 原始文件顺序
     * @param after 实际持久化后的顺序
     * @param locked 本组中的已审文件键
     */
    private static void verifyFileOrder(List<Long> before, List<Long> after, Set<Long> locked) {
        if (locked.isEmpty()) return;
        check(new HashSet<>(after).containsAll(locked), "文件资料已锁定，请先核对");
        var positions = new HashMap<Long, Integer>();
        int position = 0;
        for (var id : before) {
            boolean fixed = locked.contains(id);
            if (fixed) position++;
            positions.put(id, position);
            if (fixed) position++;
        }
        int last = 0;
        for (var id : after) {
            var current = positions.get(id);
            if (current == null) continue;
            check(current >= last, "文件资料已锁定，请先核对");
            last = current;
        }
    }

    /** 款图按实际排序值、创建时间及主键回读，不能靠更改相邻未审行或省略关系主键绕开已审位置。 */
    private static void verifyImageRows(List<ProductItemImageEntity> existing, Map<Long, ProductItemImageEntity> submitted) {
        var locked = new HashSet<Long>();
        for (var image : existing) {
            if (!Boolean.TRUE.equals(image.getApprovedFlag())) continue;
            var next = submitted.get(image.getFileId());
            check(next != null && Objects.equals(next.getId(), image.getId())
                    && Objects.equals(next.getImageType(), image.getImageType())
                    && Objects.equals(next.getSortOrder(), image.getSortOrder()), "文件资料已锁定，请先核对");
            locked.add(image.getFileId());
        }
        if (locked.isEmpty()) return;
        // 对应 readImages 的稳定顺序。相同文件删后重加会恢复原主键及创建时间。
        var retained = existing.stream().filter(row -> submitted.containsKey(row.getFileId()))
                .sorted(Comparator.comparing((ProductItemImageEntity row) -> submitted.get(row.getFileId()).getSortOrder())
                        .thenComparing(ProductItemImageEntity::getCreateTime, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ProductItemImageEntity::getId, Comparator.reverseOrder()))
                .map(ProductItemImageEntity::getFileId).toList();
        verifyFileOrder(existing.stream().map(ProductItemImageEntity::getFileId).toList(), retained, locked);
    }

    /**
     * 按款号图片唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param item 当前所属款号
     * @param forms 本次提交的整组明细
     * @return 是否存在实际变更
     */
    private boolean syncImages(ProductItemEntity item, List<ProductItemImageUpdateDTO> forms) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = item.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductItemImageEntity> existing = super.baseMapper.readImages(owner, false, scope());
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductItemImageEntity> active = index(existing, ProductItemImageEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<Long, ProductItemImageEntity> history = index(super.baseMapper.readImages(owner, true, scope()), ProductItemImageEntity::getFileId);
        // 先验证整组数据，避免请求顺序影响主选切换。
        List<ProductItemImageEntity> requested = new ArrayList<>();
        // 收集图片文件，避免相同文件重复请求。
        Set<Long> files = new HashSet<>();
        for (ProductItemImageUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
            ProductItemImageEntity row = BeanUtil.copy(form, ProductItemImageEntity.class);
            row.setItemId(owner);
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            // 持久化原值用于版本判断与差异比较。
            ProductItemImageEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款号图片行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getFileId().equals(old.getFileId()), "不能改配款号图片关系，请移除后重新添加");
            }
            if (old == null) files.add(row.getFileId());
            requested.add(row);
        }
        verifyNewFiles(files, true);
        check(requested.stream().filter(r -> ProductImageTypeEnum.FRONT.equalsValue(r.getImageType())).count() <= 1
                && requested.stream().filter(r -> ProductImageTypeEnum.BACK.equalsValue(r.getImageType())).count() <= 1,
                "正面和背面各允许一张图片");
        // 用业务唯一键发现重复并定位重排后的明细。
        Map<Long, ProductItemImageEntity> submitted = index(requested, ProductItemImageEntity::getFileId);
        verifyImageRows(existing, submitted);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            setImagesDeleted(removed, true);
            history.put(removed.getFileId(), removed);
        }
        for (var image : existing) {
            // 同一文件换用途时须先释放原先占用的正反面。
            var desired = submitted.get(image.getFileId());
            if (desired != null && desired.getId() != null && !image.getImageType().equals(desired.getImageType())) {
                setImagesDeleted(image, true);
                desired.setId(null);
                history.put(image.getFileId(), image);
            }
        }
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductItemImageEntity> current = index(existing, ProductItemImageEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
            ProductItemImageEntity old = row.getId() == null ? history.get(row.getFileId()) : current.get(row.getId());
            if (old == null) {
                row.setVersion(0);
                row.setApprovedFlag(false);
                matched(imageDao.insert(row) == 1);
                changed = true;
                continue;
            }
            if (row.getId() == null) {
                old.setImageType(row.getImageType());
                setImagesDeleted(old, false);
                changed = true;
            }
            changed |= updateImages(old, row);
        }
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的款号图片列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateImages(ProductItemImageEntity old, ProductItemImageEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductItemImageEntity.class)
                .eq(ProductItemImageEntity::getId, old.getId()).eq(ProductItemImageEntity::getItemId, old.getItemId());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductItemImageEntity::getImageType, old, row);
        changed |= assign(update, ProductItemImageEntity::getSortOrder, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductItemImageEntity patch = new ProductItemImageEntity();
            patch.setVersion(old.getVersion());
            update.eq(ProductItemImageEntity::getApprovedFlag, false);
            matched(imageDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销款色，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setColorsDeleted(ProductItemColorEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeColorsDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /**
     * 按款色唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param item 当前所属款号
     * @param forms 本次提交的整组明细
     * @param skus 本次已锁定的相关规格
     * @return 是否存在实际变更
     */
    private boolean syncColors(ProductItemEntity item, List<ProductItemColorUpdateDTO> forms, List<ProductSkuEntity> skus) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = item.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductItemColorEntity> existing = super.baseMapper.readColors(owner, false, scope());
        // 重复提交原有编码不能绕过来源和状态校验。
        Map<String, ProductItemColorEntity> activeCodes = index(existing, ProductItemColorEntity::getCode);
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductItemColorEntity> active = index(existing, ProductItemColorEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<String, ProductItemColorEntity> history = index(super.baseMapper.readColors(owner, true, scope()), ProductItemColorEntity::getCode);
        // 先验证整组数据，避免请求顺序影响主选切换。
        List<ProductItemColorEntity> requested = new ArrayList<>();
        // 收集图片文件，避免相同文件重复请求。
        Set<Long> files = new HashSet<>();
        for (ProductItemColorUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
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
            if (row.getId() == null && activeCodes.containsKey(row.getCode())) {
                row.setId(activeCodes.get(row.getCode()).getId());
            }
            // 持久化原值用于版本判断与差异比较。
            ProductItemColorEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款色行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
            }
            if (old == null) {
                old = new ProductItemColorEntity();
            }
            // 同一业务键恢复时仍需沿用无权修改的隐藏属性。
            var origin = row.getId() == null ? history.getOrDefault(row.getCode(), old) : old;
            row.setDisabledFlag(detailStatus(origin.getDisabledFlag(), row.getDisabledFlag(), "productItemColor"));
            // 独立字段以锁定原值兜底，旧客户端整组保存时不能清空新列。
            row.setEmbroideryColorCode(form.getSubmittedExtras().contains("embroideryColorCode") && fields.canEdit("productItemColor", "embroideryColorCode")
                    ? trim(row.getEmbroideryColorCode()) : origin.getEmbroideryColorCode());
            row.setEmbroideryColorName(form.getSubmittedExtras().contains("embroideryColorName") && fields.canEdit("productItemColor", "embroideryColorName")
                    ? trim(row.getEmbroideryColorName()) : origin.getEmbroideryColorName());
            validateColor(old, row, skus);
            if (row.getImageFileId() != null && !row.getImageFileId().equals(old.getImageFileId())) {
                files.add(row.getImageFileId());
            }
            if (row.getGarmentFileId() != null && !row.getGarmentFileId().equals(old.getGarmentFileId())) {
                files.add(row.getGarmentFileId());
            }
            requested.add(row);
        }
        verifyNewFiles(files, true);
        index(requested, ProductItemColorEntity::getCode);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemColorId())), "规格已经引用款色，不能移除");
            // 反向移除保护：存在未删除款工艺路线成衣颜色引用当前款色时禁止移除
            check(productItemRouteDao == null || !productItemRouteDao.existsByItemColorId(removed.getId()),
                    "款色已被款工艺路线引用，不能移除");
            setColorsDeleted(removed, true);
            history.put(removed.getCode(), removed);
        }
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductItemColorEntity> current = index(existing, ProductItemColorEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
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
            row.setId(old.getId());
        }
        changed |= pageDesign.saveRows(ITEM,owner,"colors",forms,forms.stream().map(r -> r.getId()).toList(),
                requested.stream().map(r -> r.getId()).toList(),false);
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的款色列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateColors(ProductItemColorEntity old, ProductItemColorEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getId, old.getId()).eq(ProductItemColorEntity::getItemId, old.getItemId());
        update.eq(ProductItemColorEntity::getDisabledFlag, old.getDisabledFlag());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductItemColorEntity::getColorId, old, row);
        changed |= assign(update, ProductItemColorEntity::getCode, old, row);
        changed |= assign(update, ProductItemColorEntity::getName, old, row);
        changed |= assign(update, ProductItemColorEntity::getEmbroideryColorCode, old, row);
        changed |= assign(update, ProductItemColorEntity::getEmbroideryColorName, old, row);
        changed |= assign(update, ProductItemColorEntity::getNameEn, old, row);
        changed |= assign(update, ProductItemColorEntity::getNameTw, old, row);
        changed |= assign(update, ProductItemColorEntity::getNameVi, old, row);
        changed |= assign(update, ProductItemColorEntity::getNameJa, old, row);
        changed |= assign(update, ProductItemColorEntity::getCustomerColorCode, old, row);
        changed |= assign(update, ProductItemColorEntity::getCustomerColorName, old, row);
        changed |= assign(update, ProductItemColorEntity::getLiningColorCode, old, row);
        changed |= assign(update, ProductItemColorEntity::getLiningColorName, old, row);
        changed |= assign(update, ProductItemColorEntity::getImageFileId, old, row);
        changed |= assign(update, ProductItemColorEntity::getGarmentFileId, old, row);
        changed |= assign(update, ProductItemColorEntity::getSortOrder, old, row);
        changed |= assign(update, ProductItemColorEntity::getDisabledFlag, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductItemColorEntity patch = new ProductItemColorEntity();
            patch.setVersion(old.getVersion());
            matched(colorDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销款码，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setSizesDeleted(ProductItemSizeEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeSizesDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /**
     * 执行流程：排除空集合 -> 在款号锁内检查实际受影响的款码 -> 发现有效系数时拒绝变更，不泄露版单号。
     * @param sizeIds 删除、换编码或换标准来源的原本款尺码主键
     */
    private void checkRatioReferences(Collection<Long> sizeIds) {
        // 只保护仍有效的系数，其他款码及单纯改名、调整顺序不改变引用。
        check(sizeIds.isEmpty() || super.baseMapper.linkedPatternRatio(sizeIds) == null,
                "款码已登记版单尺码比，请先核对并清除有效系数");
    }

    /**
     * 按款码唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param item 当前所属款号
     * @param forms 本次提交的整组明细
     * @param skus 本次已锁定的相关规格
     * @param groupChanged 是否需要复核全部尺码来源
     * @return 是否存在实际变更
     */
    private boolean syncSizes(ProductItemEntity item, List<ProductItemSizeUpdateDTO> forms, List<ProductSkuEntity> skus, boolean groupChanged) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = item.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductItemSizeEntity> existing = super.baseMapper.readSizes(owner, false, scope());
        // 重复提交原有编码不能绕过来源和状态校验。
        Map<String, ProductItemSizeEntity> activeCodes = index(existing, ProductItemSizeEntity::getCode);
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductItemSizeEntity> active = index(existing, ProductItemSizeEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<String, ProductItemSizeEntity> history = index(super.baseMapper.readSizes(owner, true, scope()), ProductItemSizeEntity::getCode);
        // 先验证整组数据，避免请求顺序影响主选切换。
        // 记录发生身份变化的原款码主键，最后与删除项一次复核。
        var changedRatioKeys = new LinkedHashSet<Long>();
        List<ProductItemSizeEntity> requested = new ArrayList<>();
        for (ProductItemSizeUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
            ProductItemSizeEntity row = BeanUtil.copy(form, ProductItemSizeEntity.class);
            row.setItemId(owner);
            row.setCode(trim(row.getCode()));
            row.setName(trim(row.getName()));
            row.setSizeSpec(trim(row.getSizeSpec()));
            row.setCupModel(trim(row.getCupModel()));
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            check(row.getCode() != null && row.getName() != null, "编码与名称不能为空");
            if (row.getId() == null && activeCodes.containsKey(row.getCode())) {
                row.setId(activeCodes.get(row.getCode()).getId());
            }
            // 持久化原值用于版本判断与差异比较。
            ProductItemSizeEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "款码行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
            }
            if (old == null) {
                old = new ProductItemSizeEntity();
            }
            // 同一业务键恢复时仍需沿用无权修改的隐藏属性。
            var origin = row.getId() == null ? history.getOrDefault(row.getCode(), old) : old;
            row.setDisabledFlag(detailStatus(origin.getDisabledFlag(), row.getDisabledFlag(), "productItemSize"));
            // 独立字段以锁定原值兜底，旧客户端整组保存时不能清空新列。
            row.setCustomerCode(form.getSubmittedExtras().contains("customerCode") && fields.canEdit("productItemSize", "customerCode")
                    ? trim(row.getCustomerCode()) : origin.getCustomerCode());
            row.setCustomerProductName(form.getSubmittedExtras().contains("customerProductName") && fields.canEdit("productItemSize", "customerProductName")
                    ? trim(row.getCustomerProductName()) : origin.getCustomerProductName());
            row.setPieceLength(form.getSubmittedExtras().contains("pieceLength") && fields.canEdit("productItemSize", "pieceLength")
                    ? row.getPieceLength() : origin.getPieceLength());
            row.setPieceWidth(form.getSubmittedExtras().contains("pieceWidth") && fields.canEdit("productItemSize", "pieceWidth")
                    ? row.getPieceWidth() : origin.getPieceWidth());
            row.setPieceHeight(form.getSubmittedExtras().contains("pieceHeight") && fields.canEdit("productItemSize", "pieceHeight")
                    ? row.getPieceHeight() : origin.getPieceHeight());
            row.setPieceVolume(form.getSubmittedExtras().contains("pieceVolume") && fields.canEdit("productItemSize", "pieceVolume")
                    ? row.getPieceVolume() : origin.getPieceVolume());
            row.setNetWeight(form.getSubmittedExtras().contains("netWeight") && fields.canEdit("productItemSize", "netWeight")
                    ? row.getNetWeight() : origin.getNetWeight());
            if (!fields.canEdit("productItemSize", "outPrice") || !form.isPriceSubmitted()) {
                row.setOutPrice(origin.getOutPrice());
            }
            // 名称与排序可维护，编码或标准来源变更会令已登记系数指向另一尺码。
            if (old.getId() != null && (!Objects.equals(old.getCode(), row.getCode())
                    || !Objects.equals(old.getSizeId(), row.getSizeId()))) {
                // 仅使用已核准属于本款的原主键。
                changedRatioKeys.add(old.getId());
            }
            validateSize(item, old, row, skus, groupChanged);
            requested.add(row);
        }
        index(requested, ProductItemSizeEntity::getCode);
        // 剩余原行即本次删除范围，连同换码行逐项检查，防止删后同编码换新键。
        changedRatioKeys.addAll(active.keySet());
        checkRatioReferences(changedRatioKeys);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            check(skus.stream().noneMatch(s -> removed.getId().equals(s.getItemSizeId())), "规格已经引用款码，不能移除");
            setSizesDeleted(removed, true);
            history.put(removed.getCode(), removed);
        }
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductItemSizeEntity> current = index(existing, ProductItemSizeEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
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
            row.setId(old.getId());
        }
        changed |= pageDesign.saveRows(ITEM,owner,"sizes",forms,forms.stream().map(r -> r.getId()).toList(),
                requested.stream().map(r -> r.getId()).toList(),false);
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的款码列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateSizes(ProductItemSizeEntity old, ProductItemSizeEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getId, old.getId()).eq(ProductItemSizeEntity::getItemId, old.getItemId());
        update.eq(ProductItemSizeEntity::getDisabledFlag, old.getDisabledFlag());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductItemSizeEntity::getSizeId, old, row);
        changed |= assign(update, ProductItemSizeEntity::getCode, old, row);
        changed |= assign(update, ProductItemSizeEntity::getName, old, row);
        changed |= assign(update, ProductItemSizeEntity::getCustomerCode, old, row);
        changed |= assign(update, ProductItemSizeEntity::getCustomerProductName, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPieceLength, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPieceWidth, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPieceHeight, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPieceVolume, old, row);
        changed |= assign(update, ProductItemSizeEntity::getNetWeight, old, row);
        changed |= assign(update, ProductItemSizeEntity::getSizeSpec, old, row);
        changed |= assign(update, ProductItemSizeEntity::getCupModel, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPieceWeight, old, row);
        changed |= assign(update, ProductItemSizeEntity::getCartonWeight, old, row);
        changed |= assign(update, ProductItemSizeEntity::getPiecesPerCarton, old, row);
        changed |= assign(update, ProductItemSizeEntity::getOutPrice, old, row);
        changed |= assign(update, ProductItemSizeEntity::getSortOrder, old, row);
        changed |= assign(update, ProductItemSizeEntity::getDisabledFlag, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductItemSizeEntity patch = new ProductItemSizeEntity();
            patch.setVersion(old.getVersion());
            matched(sizeDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销套装组成，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setPartsDeleted(ProductSetPartEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changePartsDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
        row.setPrimaryFlag(false);
    }

    /**
     * 按套装组成唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param item 当前所属款号
     * @param forms 本次提交的整组明细
     * @param children 已锁定的子款索引
     * @param skus 本次已锁定的相关规格
     * @return 是否存在实际变更
     */
    private boolean syncParts(ProductItemEntity item, List<ProductSetPartUpdateDTO> forms, Map<Long, ProductItemEntity> children, List<ProductSkuEntity> skus) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = item.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductSetPartEntity> existing = super.baseMapper.readParts(owner, false, scope());
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductSetPartEntity> active = index(existing, ProductSetPartEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<Long, ProductSetPartEntity> history = index(super.baseMapper.readParts(owner, true, scope()), ProductSetPartEntity::getChildItemId);
        // 先验证整组数据，避免请求顺序影响主选切换。
        List<ProductSetPartEntity> requested = new ArrayList<>();
        check(forms.isEmpty() || item.getSetFlag(), "普通款不能设置套装组成");
        for (ProductSetPartUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
            ProductSetPartEntity row = BeanUtil.copy(form, ProductSetPartEntity.class);
            row.setSetItemId(owner);
            row.setPrimaryFlag(Boolean.TRUE.equals(row.getPrimaryFlag()));
            row.setSortOrder(Objects.requireNonNullElse(row.getSortOrder(), 0));
            row.setChildItemId(resolveChild(item, form, children));
            // 持久化原值用于版本判断与差异比较。
            ProductSetPartEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "套装组成行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getChildItemId().equals(old.getChildItemId()), "不能改配套装组成关系，请移除后重新添加");
            }
            requested.add(row);
        }
        check(requested.stream().filter(ProductSetPartEntity::getPrimaryFlag).count() <= 1, "套装最多一个主件");
        // 用业务唯一键发现重复并定位重排后的明细。
        Map<Long, ProductSetPartEntity> submitted = index(requested, ProductSetPartEntity::getChildItemId);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        if (skus.stream().anyMatch(s -> !s.getDisabledFlag())) {
            check(active.isEmpty() && requested.size() == existing.size() && existing.stream()
                    .allMatch(r -> samePart(r, submitted.get(r.getChildItemId()))), "修改套装组成前请停用套装全部启用规格");
        }
        // 同一主档行锁下先复核独立技术组，防止移除组成后留下无法识别的子包装。
        if (!active.isEmpty()) itemTech.verifyPackParts(owner, active.keySet());
        for (var removed : active.values()) {
            check(!submitted.containsKey(removed.getChildItemId()), "保留子款请勿清除原组成行标识");
            detach(removed, children.get(removed.getChildItemId()));
            setPartsDeleted(removed, true);
            history.put(removed.getChildItemId(), removed);
        }
        var submittedOrder = List.copyOf(requested);
        requested.sort(Comparator.comparing(ProductSetPartEntity::getPrimaryFlag));
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductSetPartEntity> current = index(existing, ProductSetPartEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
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
            row.setId(old.getId());
        }
        changed |= pageDesign.saveRows(ITEM,owner,"parts",forms,forms.stream().map(r -> r.getId()).toList(),
                submittedOrder.stream().map(r -> r.getId()).toList(),false);
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的套装组成列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateParts(ProductSetPartEntity old, ProductSetPartEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductSetPartEntity.class)
                .eq(ProductSetPartEntity::getId, old.getId()).eq(ProductSetPartEntity::getSetItemId, old.getSetItemId());
        update.eq(ProductSetPartEntity::getPrimaryFlag, old.getPrimaryFlag());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductSetPartEntity::getQuantity, old, row);
        changed |= assign(update, ProductSetPartEntity::getPrimaryFlag, old, row);
        changed |= assign(update, ProductSetPartEntity::getSortOrder, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductSetPartEntity patch = new ProductSetPartEntity();
            patch.setVersion(old.getVersion());
            matched(partDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 以所属主键、旧版本和删除状态为条件恢复或撤销套装规格对照，避免抢占历史唯一键。
     *
     * 执行流程：绑定操作者及时间 -> 按范围变更 -> 保持内存版本与数据库一致。
     *
     * @param row 拟保存的明细或主档
     * @param deleted 目标删除状态
     */
    private void setMappingsDeleted(ProductSetSkuEntity row, boolean deleted) {
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeMappingsDeleted(row, deleted, scope()) == 1);
        row.setVersion(row.getVersion() + 1);
    }

    /**
     * 按套装规格对照唯一键核对新增、移除、恢复与原行修改。
     *
     * 执行流程：按业务键及行主键核对 -> 先移除旧项 -> 恢复、创建或按差异更新。
     *
     * @param sku 当前操作的规格
     * @param forms 本次提交的整组明细
     * @return 是否存在实际变更
     */
    private boolean syncMappings(ProductSkuEntity sku, List<ProductSetSkuUpdateDTO> forms) {
        // 以本次锁定主档或规格限定整组明细。
        Long owner = sku.getId();
        // 仅加载归属已确认的当前明细。
        List<ProductSetSkuEntity> existing = super.baseMapper.readMappings(owner, false, scope());
        // 处理一行移除一个已匹配主键，余下即为待撤销项。
        Map<Long, ProductSetSkuEntity> active = index(existing, ProductSetSkuEntity::getId);
        // 已删除行仍占用唯一键，重新添加时恢复原行。
        Map<Long, ProductSetSkuEntity> history = index(super.baseMapper.readMappings(owner, true, scope()), ProductSetSkuEntity::getPartId);
        // 先验证整组数据，避免请求顺序影响主选切换。
        List<ProductSetSkuEntity> requested = new ArrayList<>();
        for (ProductSetSkuUpdateDTO form : forms) {
            // 从输入复制业务列，归属重新由服务端绑定。
            ProductSetSkuEntity row = BeanUtil.copy(form, ProductSetSkuEntity.class);
            row.setSetSkuId(owner);
            // 持久化原值用于版本判断与差异比较。
            ProductSetSkuEntity old = row.getId() == null ? null : active.remove(row.getId());
            if (row.getId() != null) {
                check(old != null, "套装规格对照行不属于当前档案或已重复提交");
                matched(row.getVersion() == null || row.getVersion().equals(old.getVersion()));
                check(row.getPartId().equals(old.getPartId()), "不能改配套装规格对照关系，请移除后重新添加");
            }
            requested.add(row);
        }
        index(requested, ProductSetSkuEntity::getPartId);
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = !active.isEmpty();
        for (var removed : active.values()) {
            setMappingsDeleted(removed, true);
            history.put(removed.getPartId(), removed);
        }
        // 通过原始主键定位修改目标，拒绝其他款号的明细。
        Map<Long, ProductSetSkuEntity> current = index(existing, ProductSetSkuEntity::getId);
        for (var row : requested) {
            // 持久化原值用于版本判断与差异比较。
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
            row.setId(old.getId());
        }
        // 一个套装有多个尺码，当前请求只拥有当前套装规格下的映射，保留其他尺码的值。
        changed |= pageDesign.saveRowChanges(ITEM,sku.getItemId(),"mappings",forms,
                forms.stream().map(ProductSetSkuUpdateDTO::getId).toList(),
                requested.stream().map(ProductSetSkuEntity::getId).toList(),active.keySet());
        return changed;
    }

    /**
     * 使用原归属、版本及必要的原状态，仅写入变化的套装规格对照列。
     *
     * 执行流程：核对实际字段差异 -> 有变化时限定原归属和版本写入。
     *
     * @param old 加锁后的原值
     * @param row 拟保存的明细或主档
     * @return 是否存在实际变更
     */
    private boolean updateMappings(ProductSetSkuEntity old, ProductSetSkuEntity row) {
        // 仅登记发生变化的列，避免覆盖并发资料。
        var update = Wrappers.lambdaUpdate(ProductSetSkuEntity.class)
                .eq(ProductSetSkuEntity::getId, old.getId()).eq(ProductSetSkuEntity::getSetSkuId, old.getSetSkuId());
        // 归集实际写入，全部相同时不递增主档版本。
        boolean changed = false;
        changed |= assign(update, ProductSetSkuEntity::getChildSkuId, old, row);
        if (changed) {
            // 仅提交获准变更的字段和版本。
            ProductSetSkuEntity patch = new ProductSetSkuEntity();
            patch.setVersion(old.getVersion());
            matched(mappingDao.update(patch, update) == 1);
        }
        return changed;
    }

    /**
     * 金额按数值比较，避免前端字符串精度导致无变化提交仍推进版本。
     *
     * 执行流程：区分空值 -> 有值按精度无关的数值比较。
     *
     * @param old 加锁后的原值
     * @param next 本次希望保存的值
     * @return 数值是否等价
     */
    private static boolean sameAmount(BigDecimal old, BigDecimal next) {
        return old == null ? next == null : next != null && old.compareTo(next) == 0;
    }

    /**
     * 启用中的套装允许保存其他字段，组成必须完全不变。
     *
     * 执行流程：限定组成行 -> 核对用量、主件和排序。
     *
     * @param old 加锁后的原值
     * @param next 本次希望保存的值
     * @return 组成和顺序是否一致
     */
    private static boolean samePart(ProductSetPartEntity old, ProductSetPartEntity next) {
        return next != null && old.getId().equals(next.getId()) && old.getQuantity().equals(next.getQuantity())
                && old.getPrimaryFlag().equals(next.getPrimaryFlag()) && old.getSortOrder().equals(next.getSortOrder());
    }

    /**
     * 以库内关系主键构造规格唯一键，未分品牌时对应唯一索引中的零值。
     *
     * 执行流程：取色码关系主键 -> 将可空品牌转换为唯一键值。
     *
     * @param color 组合中的款色
     * @param size 组合中的款码
     * @param brand 可空的款号品牌关系键
     * @return 可直接比较的组合键
     */
    private static List<Long> spec(Long color, Long size, Long brand) {
        return List.of(color, size, brand == null ? 0L : brand);
    }

    /**
     * 添加品牌时与品牌停用共用锁次序，已有关系保留旧值。
     *
     * 执行流程：选取新增行 -> 依品牌主键排序 -> 先锁定品牌再锁定规格。
     *
     * @param forms 已过滤的款号品牌关系，未提交时为空
     */
    private void lockAddedBrands(List<ProductItemBrandUpdateDTO> forms) {
        if (forms == null || forms.isEmpty()) {
            return;
        }
        // 保留关系由 syncBrands 逐行校验，不允许改配。
        List<Long> added = forms.stream().filter(row -> row.getId() == null)
                .map(ProductItemBrandUpdateDTO::getBrandId).distinct().sorted().toList();
        for (Long id : added) {
            check(Boolean.FALSE.equals(super.baseMapper.lockBrandDisabled(id, resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND))),
                    "品牌已停用或不可选");
        }
    }

    /**
     * 列出可生成的品牌关系，未分品牌仅有一个不带品牌的组合。
     *
     * 执行流程：不分品牌时只用空关系 -> 分品牌时逐个锁定可引用品牌。
     *
     * @param item 当前所属款号
     * @param generating 批量生成时必须能核对所有品牌，启用单条规格只要求对应品牌有效
     * @return 候选品牌关系主键列表
     */
    private List<Long> availableBrands(ProductItemEntity item, boolean generating) {
        if (!item.getSplitBrandFlag()) {
            return Collections.singletonList(null);
        }
        requireView(ITEM, "brands");
        // 仅收录当前允许生成规格的品牌关系。
        List<Long> result = new ArrayList<>();
        // 关联主键属于本款，名称仍按品牌自身范围过滤。
        List<ProductItemBrandEntity> brands = super.baseMapper.readBrands(item.getId(), false, scope()).stream()
                .sorted(Comparator.comparing(ProductItemBrandEntity::getBrandId)).toList();
        // 品牌独立解析范围，不能沿用款号的部门授权。
        ResolvedDataScope brandScope = resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND);
        for (var link : brands) {
            // 空值代表当前无法核对该品牌，不能等同于已停用。
            Boolean disabled = super.baseMapper.lockBrandDisabled(link.getBrandId(), brandScope);
            check(!generating || disabled != null, "关联品牌不存在或超出当前范围，不能部分生成规格");
            if (Boolean.FALSE.equals(disabled)) {
                result.add(link.getId());
            }
        }
        check(!result.isEmpty(), "分品牌生成至少需要一个可用品牌");
        return result;
    }

    /**
     * 创建单个尚未启用的组合；条码批量发号在全部组合确定之后执行。
     *
     * 执行流程：填入组合与条码 -> 初始化停用未审 -> 按优先级带价。
     *
     * @param item 当前所属款号
     * @param color 组合中的款色
     * @param size 组合中的款码
     * @param brandId 本款品牌关系主键
     * @param barcode 可选外部条码
     * @return 待持久化的新规格
     */
    private static ProductSkuEntity draft(ProductItemEntity item, ProductItemColorEntity color,
                                           ProductItemSizeEntity size, Long brandId, String barcode) {
        // 由款号与规格双重定位，禁止跨款操作。
        ProductSkuEntity sku = new ProductSkuEntity();
        sku.setItemId(item.getId());
        sku.setItemColorId(color.getId());
        sku.setItemSizeId(size.getId());
        sku.setItemBrandId(brandId);
        sku.setBarcode(barcode);
        sku.setSubItemCode("");
        sku.setBarcodeApprovedFlag(false);
        sku.setDisabledFlag(true);
        sku.setPriceApprovedFlag(false);
        sku.setTagPrice(item.getTagPrice());
        sku.setOutPrice(size.getOutPrice() == null ? item.getOutPrice() : size.getOutPrice());
        sku.setCostPrice(item.getCostPrice());
        return sku;
    }

    /**
     * 避免把单规格操作错误解释为旧版整款操作。
     *
     * 执行流程：检查单规格标识及对照 -> 拒绝混入启停或审价指令，显式 false 也属于操作。
     *
     * @param input 已核对所属款号的批量动作请求
     */
    private static void requireBatchSkuAction(ProductItemActionDTO input) {
        check(input.getSkuId() == null && input.getMappings() == null
                        && input.getDisabledFlag() == null && input.getPriceApprovedFlag() == null,
                "批量生成规格或更新价格不能同时指定单个规格、套装对照、启停或审价状态");
    }

    /**
     * 仅为缺失的有效组合创建规格，外部条码不得覆盖旧规格。
     *
     * 执行流程：锁定款号 -> 校验勾选范围及外码与实际缺失组合一致 -> 批量发号并保存。
     *
     * @param input 已经绑定并校验的请求
     * @return 本次新生成数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "按款号批量生成规格")
    public Integer generateSkus(ProductItemActionDTO input) {
        log.info("款号档案 - 生成规格, itemId: {}", input.getId());
        requireSkuGeneration(input);
        // 独立生成只在确实新增规格时推进一次主档版本。
        ProductItemEntity item = current(input);
        int generated = supplementSkus(item, input);
        if (generated > 0) touch(item);
        return generated;
    }

    /** 规格生成与转正时补规格共用字段、条码和指定组合的授权。 */
    private void requireSkuGeneration(ProductItemActionDTO input) {
        // 防止误把调价选择发至补发入口后按默认范围执行。
        check(input.getPriceTargets() == null, "生成规格不能提交调价范围");
        fields.requireEdit(ITEM, "skus");
        requireView(ITEM, "code", "colors", "sizes");
        if (input.getSkuCombinations() != null) {
            // 勾选组合需要能辨认已有原款及子款，禁止只凭盲传的关系键补发。
            StpAdminUtil.checkPermission("product:item:query");
            StpAdminUtil.checkPermission("product:barcode:query");
            requireView(ITEM, "skus", "splitBrandFlag", "disabledFlag");
            requireView(BARCODE, "subItemCode");
            requireView("productItemColor", "disabledFlag");
            requireView("productItemSize", "disabledFlag");
            check(!input.getSkuCombinations().isEmpty(), "请勾选需要生成的规格组合");
        }
        // 自动发号和手填条码都须取得规格首次填写权。
        requireBarcodeCreation();
    }

    /**
     * 为锁定款号补齐缺失的原款规格，所属动作统一更新主档版本。
     *
     * 执行流程：核对当前款色、款码及品牌 -> 按真实组合去重 -> 写入新规格和动态值。
     *
     * @param item 锁内核准的目标款号，改号转正时使用同事务待提交的新号
     * @param input 已核对授权的生成请求
     * @return 本次新生成的规格数
     */
    private int supplementSkus(ProductItemEntity item, ProductItemActionDTO input) {
        // 规格以可用款号为来源，停用期间不得继续占用组合或分配条码。
        check(!item.getDisabledFlag(), "所属款号已停用");
        // 先保留父档状态校验，再阻止单行操作进入旧版整款补发分支。
        requireBatchSkuAction(input);
        // 仅启用款色参与补齐组合。
        var allColors = super.baseMapper.readColors(item.getId(), false, scope());
        List<ProductItemColorEntity> colors = allColors.stream()
                .filter(c -> !c.getDisabledFlag()).toList();
        // 价格和组合以款内实际尺码为准。
        List<ProductItemSizeEntity> sizes = super.baseMapper.readSizes(item.getId(), false, scope()).stream()
                .filter(s -> !s.getDisabledFlag()).toList();
        // 不用虚拟色码填充设计稿，也不能因缺一项而伪造生成成功。
        check(!colors.isEmpty() || !sizes.isEmpty(), "请先维护启用的款色和款码");
        check(!colors.isEmpty(), "请先维护启用的款色");
        check(!sizes.isEmpty(), "请先维护启用的款码");
        // 关联主键属于本款，名称仍按品牌自身范围过滤。
        List<Long> brands = availableBrands(item, true);
        if (item.getSplitBrandFlag()) {
            // 不能靠批量生成绕过品牌范围和首次填写权。
            check(readableSku(BARCODE, "itemBrandId"), "无权使用关联品牌");
            fields.requireEdit("productBarcodeCreate", "itemBrandId");
        }
        brands = selectedSkuBrands(brands, input.getItemBrandIds());
        // 外部条码仅可绑定未生成的有效组合。
        Map<List<Long>, String> manual = new HashMap<>();
        if (input.getBarcodes() != null) {
            for (ProductSkuAddDTO entry : input.getBarcodes()) {
                check(manual.put(spec(entry.getItemColorId(), entry.getItemSizeId(), entry.getItemBrandId()),
                        trim(entry.getBarcode())) == null, "同一规格重复指定条码");
            }
        }
        // 仅加载归属已确认的当前明细。
        List<ProductSkuEntity> existing = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        // 批量生成只补原款。历史子款可有相同款色码和品牌，不能合并，也不能挡住原款发号。
        Map<List<Long>, ProductSkuEntity> taken = index(existing.stream()
                .filter(s -> StringUtils.isEmpty(s.getSubItemCode())).toList(),
                s -> spec(s.getItemColorId(), s.getItemSizeId(), s.getItemBrandId()));
        // 仅保存本次缺失的组合，保留历史价格和状态。
        List<ProductSkuEntity> drafts = new ArrayList<>();
        if (input.getSkuCombinations() == null) {
            // 旧调用未提供精确范围，保留其按启用品牌补齐全部色码的语义。
            for (var color : colors) {
                for (var size : sizes) {
                    for (Long brand : brands) {
                        // 按品牌规则生成与数据库一致的组合标识。
                        List<Long> key = spec(color.getId(), size.getId(), brand);
                        if (!taken.containsKey(key)) {
                            drafts.add(draft(item, color, size, brand, manual.remove(key)));
                        }
                    }
                }
            }
        } else {
            // 按本次锁定的实际款内关系建立索引，只处理指定组合，无须展开全部色码品牌。
            var byColor = index(colors, ProductItemColorEntity::getId);
            // 价格和码号不得使用客户端提供的快照。
            var bySize = index(sizes, ProductItemSizeEntity::getId);
            // 不分品牌只接受空关系，分品牌只接受当前可用且在指定范围内的关系。
            var allowedBrands = new HashSet<>(brands);
            // 重复选择和已存在的原款都不允许在确认后静默跳过。
            var selected = index(input.getSkuCombinations(),
                    row -> spec(row.itemColorId(), row.itemSizeId(), row.itemBrandId()));
            selected.forEach((key, row) -> {
                check(byColor.containsKey(row.itemColorId()) && bySize.containsKey(row.itemSizeId())
                        && allowedBrands.contains(row.itemBrandId()), "请勾选本款启用且在本次范围内的款色、款码和品牌");
                check(!taken.containsKey(key), "所选组合已有原款规格，请刷新后重新勾选");
                drafts.add(draft(item, byColor.get(row.itemColorId()), bySize.get(row.itemSizeId()),
                        row.itemBrandId(), manual.remove(key)));
            });
        }
        check(manual.isEmpty(), "外部条码必须对应本次选中的本款缺失组合");
        if (drafts.isEmpty()) {
            return 0;
        }
        // 缺乏来源权或新建价格权时留空，后续由有权人员在价格页定价。
        if (!copyPrice("tagPrice")) drafts.forEach(s -> s.setTagPrice(null));
        if (!copyPrice("outPrice") || !fields.canView("productItemSize", "outPrice")) {
            drafts.forEach(s -> s.setOutPrice(null));
        }
        if (!copyPrice("costPrice")) drafts.forEach(s -> s.setCostPrice(null));
        // 已指定外部条码的行不占用系统编号。
        List<ProductSkuEntity> generated = drafts.stream().filter(s -> s.getBarcode() == null).toList();
        if (!generated.isEmpty() && barcodeAutomation.get(ProductBarcodePolicies.ENABLED)) {
            // 只给本次新增且未填外部条码的原款组合发号，不回刷历史条码。
            assignCompositeBarcodes(item,allColors,sizes,generated);
        } else if (!generated.isEmpty()) {
            // 未启用组合规则时保留项目统一前缀和 Redis 占位规则。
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
        // 批次初始值只写本次补发的规格，按新增权限和必填规则逐行验证。
        pageDesign.saveRowChanges(ITEM,item.getId(),"skus",Collections.nCopies(drafts.size(),input),
                Collections.nCopies(drafts.size(),null),drafts.stream().map(ProductSkuEntity::getId).toList(),Set.of());
        return drafts.size();
    }

    /** 执行流程：省略时保留全量 -> 检查品牌关系归属和重复 -> 按原品牌锁顺序补发。 */
    private static List<Long> selectedSkuBrands(List<Long> active, List<Long> requested) {
        if (requested == null) return active;
        Set<Long> selected = new HashSet<>(requested);
        check(!selected.isEmpty() && !selected.contains(null) && selected.size() == requested.size()
                && active.containsAll(selected), "请选择本款启用的品牌关系，不能重复、跨款或指定停用品牌");
        return active.stream().filter(selected::contains).toList();
    }

    /**
     * 执行流程：读公司规则 -> 核对单色及来源权限 -> 使用已锁定款号下的当前色码快照发号。
     * @param item 已锁定的款号
     * @param colors 当前款全部未删除颜色，仅单色规则校验包含已停用色
     * @param sizes 当前启用尺码
     * @param drafts 本次需自动发号的缺失组合
     */
    private void assignCompositeBarcodes(ProductItemEntity item, List<ProductItemColorEntity> colors,
                                         List<ProductItemSizeEntity> sizes, List<ProductSkuEntity> drafts) {
        String rule = barcodeAutomation.get(ProductBarcodePolicies.RULE);
        String separator = barcodeAutomation.get(ProductBarcodePolicies.SEPARATOR);
        if ("11".equals(rule)) {
            check(colors.stream().map(ProductItemColorEntity::getCode).distinct().count() == 1,
                    "客户款号加码号只适用于单色款，请调整组合规则或手填条码");
        }
        String customerCode = "4".equals(rule) || "11".equals(rule) ? barcodeCustomer(item.getId()) : null;
        Map<Long,String> brandCodes = new HashMap<>();
        if ("3".equals(rule)) {
            check(Boolean.TRUE.equals(item.getSplitBrandFlag()),"包含品牌编码的条码规则须在款号启用分品牌");
            // availableBrands 已核对品牌查询权和锁次序，这里补核品牌编码与范围，不能使用无权查看的名称替代。
            requireView("productBrand","code");
            var brandScope = resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND);
            Set<Long> selected = drafts.stream().map(ProductSkuEntity::getItemBrandId).collect(Collectors.toSet());
            for (var link : super.baseMapper.readBrands(item.getId(),false,scope())) {
                if (!selected.contains(link.getId())) continue;
                var brand = barcodeBrands.lockTarget(link.getBrandId(),brandScope);
                check(brand != null && Boolean.FALSE.equals(brand.getDisabledFlag()),"品牌已停用或不可选");
                brandCodes.put(link.getId(),brand.getCode());
            }
        }
        Map<Long,ProductItemColorEntity> byColor = index(colors,ProductItemColorEntity::getId);
        Map<Long,ProductItemSizeEntity> bySize = index(sizes,ProductItemSizeEntity::getId);
        for (ProductSkuEntity row : drafts) {
            row.setBarcode(ProductBarcodePolicies.compose(rule,separator,item.getCode(),customerCode,
                    byColor.get(row.getItemColorId()),bySize.get(row.getItemSizeId()),brandCodes.get(row.getItemBrandId())));
        }
    }

    /** 执行流程：核对主客户、客户款号查看权 -> 校验唯一主客户仍启用 -> 返回主客户款号快照。 */
    private String barcodeCustomer(Long itemId) {
        if (!canReadCustomers()) throw failure(UserErrorCode.NO_PERMISSION,"缺少客户档案或款号客户查询权限");
        requireView(ITEM_CUSTOMER,"customerId","primaryFlag","customerItemCode");
        var primary = super.baseMapper.readCustomers(itemId,false,scope()).stream()
                .filter(link -> Boolean.TRUE.equals(link.getPrimaryFlag())).toList();
        check(primary.size() == 1 && StringUtils.isNotBlank(primary.getFirst().getCustomerItemCode()),
                "请先设置唯一主客户并填写客户款号");
        var customer = primary.getFirst();
        check(customerArchives.lockByIds(List.of(customer.getCustomerId())).stream().anyMatch(c ->
                customer.getCustomerId().equals(c.getId()) && CustomerStatusEnum.ENABLED.getValue().equals(c.getStatus())),
                "主客户已停用或不可选");
        return customer.getCustomerItemCode();
    }

    /**
     * 在锁定规格集中定位本款规格，防止跨款改价、审核和启停。
     *
     * 执行流程：按款号和规格主键匹配 -> 无匹配即拒绝。
     *
     * @param skus 本次已锁定的相关规格
     * @param itemId 受控的所属款号
     * @param skuId 本次操作的规格主键
     * @return 属于当前款号的指定规格
     */
    private static ProductSkuEntity ownedSku(Collection<ProductSkuEntity> skus, Long itemId, Long skuId) {
        return skus.stream().filter(s -> itemId.equals(s.getItemId()) && s.getId().equals(skuId)).findFirst()
                .orElseThrow(() -> failure(UserErrorCode.DATA_NOT_EXIST, "未找到所属款号的规格"));
    }

    /**
     * 已锁定所属款号及其规格，按旧版本和旧状态提交局部变化。
     *
     * 执行流程：校验双状态和业务主键 -> 按版本局部更新。
     *
     * @param old 加锁后的原值
     * @param update 本次更新的受控条件
     */
    private void saveSku(ProductSkuEntity old, LambdaUpdateWrapper<ProductSkuEntity> update) {
        // 仅提交获准变更的字段和版本。
        ProductSkuEntity patch = new ProductSkuEntity();
        patch.setVersion(old.getVersion());
        update.eq(ProductSkuEntity::getId, old.getId()).eq(ProductSkuEntity::getItemId, old.getItemId())
                .eq(ProductSkuEntity::getPriceApprovedFlag, old.getPriceApprovedFlag())
                .eq(ProductSkuEntity::getBarcodeApprovedFlag, old.getBarcodeApprovedFlag())
                .eq(ProductSkuEntity::getDisabledFlag, old.getDisabledFlag());
        matched(skuDao.update(patch, update) == 1);
    }

    /**
     * 显式刷新原款未审核价格，款码零出货价要优先于款号出货价。
     *
     * 执行流程：核验来源与目标权限 -> 锁定并核对所选规格版本和状态 -> 仅写有来源且变化的价格。
     *
     * @param input 已经绑定并校验的请求
     * @return 已刷新的未审规格数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "按款号刷新规格价格")
    public Integer updatePrices(ProductItemActionDTO input) {
        log.info("款号档案 - 刷新未审规格价格, itemId: {}", input.getId());
        // 生成组合、外码和新行动态列不能改变价格更新范围，错传时拒绝整批。
        check(input.getSkuCombinations() == null && input.getItemBrandIds() == null
                        && input.getBarcodes() == null && input.getRowExtensions() == null,
                "更新价格不能提交生成组合、品牌、外码或新增规格动态列，请使用规格和版本列表指定范围");
        if (input.getPriceTargets() != null) {
            // 批次预览涉及原价及审核状态，不能仅凭主键绕过价格页和款内规格的查看权。
            StpAdminUtil.checkPermission("product:item:query");
            StpAdminUtil.checkPermission("product:price:query");
            requireView(ITEM, "splitBrandFlag", "disabledFlag");
            requireView(SKU, "tagPrice", "outPrice", "costPrice", "priceApprovedFlag");
            requireView(PRICE, "tagPrice", "outPrice", "costPrice", "priceApprovedFlag");
            check(!input.getPriceTargets().isEmpty(), "请勾选需要更新价格的规格");
        }
        requireView(ITEM, "skus", "tagPrice", "outPrice", "costPrice");
        requireView(ITEM, "sizes");
        requireView("productItemSize", "outPrice");
        fields.requireEdit(SKU, "tagPrice");
        fields.requireEdit(SKU, "outPrice");
        fields.requireEdit(SKU, "costPrice");
        // 批量更新不允许越过价格页的三项独立修改权。
        for (String key : List.of("tagPrice", "outPrice", "costPrice")) fields.requireEdit(PRICE, key);
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = current(input);
        // 锁定后按实际状态核对，禁止通过整款刷新绕过价格页的停用限制。
        check(!item.getDisabledFlag(), "所属款号已停用");
        // 与单条定价使用相同的品牌锁顺序和范围，防止从款号入口批量改动无权品牌。
        var brands = skuBrands(item, PRICE);
        // 锁定实际规格，避免并发改配或启停。
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(List.of(item.getId()), scope());
        if (input.getSkuId() != null) {
            // 旧动作共用请求模型。先验证真实归属与原品牌权限，不能把单个未带版本的标识解释成整款。
            requirePriceIdentity(ownedSku(skus, item.getId(), input.getSkuId()), brands);
        }
        // 已验证归属及原品牌后再拒绝与调价无关的操作内容，不能回退为整款更新。
        requireBatchSkuAction(input);
        // 价格和组合以款内实际尺码为准。
        Map<Long, ProductItemSizeEntity> sizes = index(super.baseMapper.readSizes(item.getId(), false, scope()), ProductItemSizeEntity::getId);
        // 收到重复主键立即拒绝，省略时才沿用旧调用的整款未审范围。
        var remaining = input.getPriceTargets() == null ? null
                : index(input.getPriceTargets(), ProductItemActionDTO.PriceTarget::id);
        // 先核对所有目标与原值，再保存历史和价格，避免后续行校验失败时提前写库。
        Map<ProductSkuEntity, LambdaUpdateWrapper<ProductSkuEntity>> changes = new LinkedHashMap<>();
        for (ProductSkuEntity sku : skus) {
            if (remaining != null) {
                // 仅消费当前款已锁定且在勾选范围内的规格。
                var target = remaining.remove(sku.getId());
                if (target == null) continue;
                matched(item.getId().equals(sku.getItemId()) && target.version().equals(sku.getVersion()));
                check(Boolean.FALSE.equals(sku.getPriceApprovedFlag()) && StringUtils.isEmpty(sku.getSubItemCode()),
                        "所选规格包含已审价格或子款，请重新勾选原款未审规格");
            } else if (sku.getPriceApprovedFlag() || StringUtils.isNotEmpty(sku.getSubItemCode())) {
                // 旧调用仍跳过已审核价格及独立定价的子款。
                continue;
            }
            requirePriceIdentity(sku, brands);
            // 按规格来源款码获取生效的分码价格。
            ProductItemSizeEntity size = sizes.get(sku.getItemSizeId());
            check(size != null, "规格所属款码不可用");
            // 款码价为零时仍优先于款号默认价。
            BigDecimal out = size.getOutPrice() == null ? item.getOutPrice() : size.getOutPrice();
            // 缺价不代表清空，只有有值且与原价不同的列进入更新语句。
            boolean tagChanged = item.getTagPrice() != null && !sameAmount(sku.getTagPrice(), item.getTagPrice());
            // 款码与款号均未维护出货价时保留规格原价。
            boolean outChanged = out != null && !sameAmount(sku.getOutPrice(), out);
            // 成本价使用同一精确比较规则。
            boolean costChanged = item.getCostPrice() != null && !sameAmount(sku.getCostPrice(), item.getCostPrice());
            if (!tagChanged && !outChanged && !costChanged) continue;
            if (!priced(sku)) {
                // 首次定价只核对本行确实要写入的列。
                if (tagChanged) fields.requireEdit("productPriceCreate", "tagPrice");
                if (outChanged) fields.requireEdit("productPriceCreate", "outPrice");
                if (costChanged) fields.requireEdit("productPriceCreate", "costPrice");
            }
            changes.put(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class)
                    .set(tagChanged, ProductSkuEntity::getTagPrice, item.getTagPrice())
                    .set(outChanged, ProductSkuEntity::getOutPrice, out)
                    .set(costChanged, ProductSkuEntity::getCostPrice, item.getCostPrice()));
        }
        // 锁定结果缺少任意指定行即整批失败，不允许跨款、删除或无权行静默漏掉。
        check(remaining == null || remaining.isEmpty(), "所选规格不属于本款或已不可访问，请刷新后重新勾选");
        if (!changes.isEmpty()) {
            RequestUtil.verifyCurrentSession();
            changes.forEach((sku, update) -> {
                // 按款号刷新与人工改价共用同一原价保护和版本检查。
                retainPrice(sku);
                saveSku(sku, update);
            });
            touch(item);
        }
        return changes.size();
    }

    /**
     * 审核或撤销单规格价格，重复操作不改变版本。
     *
     * 执行流程：核对价格可见性及审价权 -> 锁定目标 -> 必要时切换状态。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "按款号变更规格审价状态")
    public void approvePrice(ProductItemActionDTO input) {
        log.info("款号档案 - 规格审价, itemId: {}", input.getId());
        requireView(ITEM, "skus");
        requireView(SKU, "tagPrice", "outPrice", "costPrice");
        fields.requireEdit(SKU, "priceApprovedFlag");
        check(input.getPriceApprovedFlag() != null, "须提供目标审核状态");
        // 原入口共用一个按钮，必须按目标状态重新检查独立操作授权。
        StpAdminUtil.checkPermission(input.getPriceApprovedFlag() ? "product:price:approve" : "product:price:revoke");
        requireView(PRICE, "tagPrice", "outPrice", "costPrice", "effectiveFrom", "effectiveTo");
        fields.requireEdit(PRICE, "priceApprovedFlag");
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = current(input);
        // 旧款号审价入口不能绕过独立价格页面上的品牌、子款号来源授权。
        var brands = skuBrands(item, PRICE);
        ProductSkuEntity sku = ownedSku(super.baseMapper.lockSkus(List.of(item.getId()), scope()), item.getId(), input.getSkuId());
        requirePriceIdentity(sku, brands);
        // 保留历史空价的反审入口，但不能审核没有价格的记录。
        check(!item.getDisabledFlag(), "所属款号已停用");
        check(!input.getPriceApprovedFlag() || priced(sku), "未填写价格的规格不能审核");
        if (!sku.getPriceApprovedFlag().equals(input.getPriceApprovedFlag())) {
            saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class)
                    .set(ProductSkuEntity::getPriceApprovedFlag, input.getPriceApprovedFlag()));
            touch(item);
        }
    }

    /**
     * 启用时重新核对本款色码与关联品牌状态，来源标准色及尺码变更不影响款内实际值。
     *
     * 执行流程：检查款和色码 -> 校验品牌规则和条码。
     *
     * @param item 当前所属款号
     * @param sku 当前操作的规格
     * @param brands 按品牌主键顺序预先锁定并核实的品牌关系
     */
    private void validateIdentity(ProductItemEntity item, ProductSkuEntity sku, List<Long> brands) {
        check(!item.getDisabledFlag(), "所属款号已停用");
        check(super.baseMapper.readColors(item.getId(), false, scope()).stream()
                .anyMatch(c -> c.getId().equals(sku.getItemColorId()) && !c.getDisabledFlag()), "款色已停用或不属于该款");
        check(super.baseMapper.readSizes(item.getId(), false, scope()).stream()
                .anyMatch(s -> s.getId().equals(sku.getItemSizeId()) && !s.getDisabledFlag()), "款码已停用或不属于该款");
        check(item.getSplitBrandFlag() == (sku.getItemBrandId() != null)
                && brands.contains(sku.getItemBrandId()), "规格的品牌不符合当前规则");
        check(StringUtils.isNotBlank(sku.getBarcode()), "未分配条码");
    }

    /**
     * 校验每条映射归属，启用时进一步要求逐件完整覆盖、唯一主件和可用子规格。
     *
     * 执行流程：检查唯一主件与覆盖总数 -> 验证每个组成的子规格。
     *
     * @param item 当前所属款号
     * @param items 本次范围内的款号索引
     * @param parts 当前套装的有效组成
     * @param skus 本次已锁定的相关规格
     * @param links 组成行到实际子规格的对照
     */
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

    /**
     * 子规格只能来自当前组成指向的普通款，且所属套装为空或恰为当前套装。
     *
     * 执行流程：核对组成归属 -> 核对子款类型与实际子规格状态。
     *
     * @param item 当前所属款号
     * @param part 待核对的套装组成
     * @param items 本次范围内的款号索引
     * @param skus 本次已锁定的相关规格
     * @param childSkuId 实际采用的子规格主键
     */
    private static void verifyLink(ProductItemEntity item, ProductSetPartEntity part, Map<Long, ProductItemEntity> items,
                                   List<ProductSkuEntity> skus, Long childSkuId) {
        check(part != null && item.getId().equals(part.getSetItemId()), "规格对照中的组成不属于当前套装");
        // 内建款只能在当前所属套装中使用。
        ProductItemEntity child = items.get(part.getChildItemId());
        check(child != null && !child.getSetFlag() && !child.getDisabledFlag()
                && (child.getOwnerSetId() == null || item.getId().equals(child.getOwnerSetId())), "子款不属于该套装或已停用");
        check(!ownedSku(skus, child.getId(), childSkuId).getDisabledFlag(), "子规格未启用");
    }

    /**
     * 按统一顺序锁定套装、各子款及规格，核对映射后切换状态；停用时反查启用套装。
     *
     * 执行流程：锁定相关款号规格 -> 按方向校验依赖 -> 复核会话并更新。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "按款号变更条码启停")
    public void updateSkuStatus(ProductItemActionDTO input) {
        log.info("款号档案 - 切换规格状态, itemId: {}", input.getId());
        requireView(ITEM, "skus");
        fields.requireEdit(SKU, "disabledFlag");
        fields.requireEdit(BARCODE, "disabledFlag");
        check(input.getDisabledFlag() != null, "须提供目标规格状态");
        // 款号入口以整款版本控制并发；独立条码入口还提供规格版本。
        changeSkuStatus(input, null);
    }

    /**
     * 执行流程：按序锁定套装及子款 -> 核验主档和可选的规格版本 -> 复核组成或停用前提 -> 推进版本。
     *
     * @param input 目标状态
     * @param expectedVersion 从条码管理进入时须提供原规格版本
     */
    private void changeSkuStatus(ProductItemActionDTO input, Integer expectedVersion) {
        // 先检查全部锁定结果，避免只处理可见子集。
        Map<Long, ProductItemEntity> items = lock(input.getId(), input.getVersion(), input.getOwnerSetId(),
                input.getDisabledFlag() ? null : List.of());
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = items.get(input.getId());
        // 独立条码和旧款号两个入口均以加锁后的所属款号状态为准。
        check(!Boolean.TRUE.equals(item.getDisabledFlag()), "所属款号已停用");
        // 先锁品牌再锁规格，与品牌档案停用时的加锁顺序一致。
        List<Long> brands = skuBrands(item, BARCODE);
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(items.keySet(), scope());
        // 由款号与规格双重定位，禁止跨款操作。
        ProductSkuEntity sku = ownedSku(skus, item.getId(), input.getSkuId());
        // 独立页面必须核对用户打开时的规格版本，而不能使用刚从数据库读取的版本替代。
        if (expectedVersion != null) matched(expectedVersion.equals(sku.getVersion()));
        check(brands.contains(sku.getItemBrandId()), "原规格品牌已停用或超出授权范围");
        requireVariantSource(sku, BARCODE);
        if (sku.getDisabledFlag().equals(input.getDisabledFlag())) {
            return;
        }
        if (input.getDisabledFlag()) {
            check(!super.baseMapper.inEnabledSet(sku.getId()), "仍有启用套装引用当前规格");
        } else {
            validateIdentity(item, sku, brands);
            if (item.getSetFlag()) {
                // 以库内有效组成确定允许映射的完整集合。
                List<ProductSetPartEntity> parts = super.baseMapper.readParts(item.getId(), false, scope());
                // 按组成行主键定位实际对应的规格。
                Map<Long, Long> links = super.baseMapper.readMappings(sku.getId(), false, scope()).stream()
                        .collect(Collectors.toMap(ProductSetSkuEntity::getPartId, ProductSetSkuEntity::getChildSkuId));
                verifyMappings(item, items, parts, skus, links);
            }
        }
        RequestUtil.verifyCurrentSession();
        saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class).set(ProductSkuEntity::getDisabledFlag, input.getDisabledFlag()));
        touch(item);
    }

    /** 条码页面独立字段授权。 */
    private static final String BARCODE = "productBarcode";

    /** 按条码字段逐一校验首次填写、审码及来源查看权限，不将文字作为外键。 */
    private static final List<String> VARIANT_TEXT = List.of("subItemCode", "subItemName", "brandItemCode",
            "oldBarcode", "externalBarcode");

    /** 价格页面独立字段授权。 */
    private static final String PRICE = "productPrice";

    /** 单次导出最多一万行，多取一行用于拒绝可能被截断的工作簿。 */
    private static final int SKU_EXPORT_LIMIT = 10_000;

    /**
     * 执行流程：遍历必需的款色码和条码 -> 同时校验页面查看和独立首次填写。
     */
    private void requireBarcodeCreation() {
        // 手动分配和自动生成使用同一授权集合。
        for (String key : List.of("itemId", "itemColorId", "itemSizeId", "barcode")) {
            requireView(BARCODE, key);
            fields.requireEdit("productBarcodeCreate", key);
        }
    }

    /**
     * 执行流程：核对原款号价格来源 -> 核对规格价格页面的查看及首次填写授权。
     *
     * @param key 价格列名
     * @return 可从原款带入此列时为真
     */
    private boolean copyPrice(String key) {
        // 默认价格复制也属于首次定价。
        return fields.canView(ITEM, key) && fields.canView(PRICE, key) && fields.canEdit("productPriceCreate", key);
    }

    /**
     * 核验页面与来源的双重权限。执行流程：解析展示别名 -> 检查当前页面 -> 检查实际来源字段。
     *
     * @param resource 服务端选择的页面
     * @param key 筛选或显示属性
     * @return 可参与显示、搜索或排序时为真
     */
    private boolean readableSku(String resource, String key) {
        // 页面使用关联键授权，名称与对应的键共同收敛。
        String grant = switch (key) {
            case "itemCode", "itemVersion" -> "itemId";
            case "colorName" -> "itemColorId";
            case "sizeName" -> "itemSizeId";
            case "brandName" -> "itemBrandId";
            default -> key;
        };
        // 来源款色和款码为款内名称，品牌来自品牌主档。
        return fields.canView(resource, grant) && switch (grant) {
            case "itemId" -> fields.canView(ITEM, "code");
            case "itemName" -> fields.canView(ITEM, "name");
            case "itemColorId" -> fields.canView(ITEM, "colors");
            case "itemSizeId" -> fields.canView(ITEM, "sizes");
            case "itemBrandId" -> fields.canView(ITEM, "brands") && fields.canView("productBrand", "name")
                    && StpAdminUtil.hasPermission("product:brand:query");
            case "barcode", "subItemCode", "subItemName", "brandItemCode", "oldBarcode", "externalBarcode", "barcodeApprovedFlag" ->
                    BARCODE.equals(resource) || (fields.canView(BARCODE, grant)
                            && StpAdminUtil.hasPermission("product:barcode:query"));
            default -> true;
        };
    }

    /**
     * 执行流程：列表、详情和导出沿用款号本人关联只读范围，发号与首次定价候选只取原操作范围。
     *
     * @param candidates 是否为将要写入的规格候选
     * @return 规格所属款号的授权范围
     */
    private ResolvedDataScope skuReadScope(boolean candidates) {
        // 关联本人只扩展查看范围，不因此允许向该款号追加规格或价格。
        return candidates ? scope() : resolver.read(DataScopeTypeEnum.PRODUCT_ITEM);
    }

    /**
     * 执行流程：检查款号入口和规格查看权限 -> 拒绝无权筛选和排序 -> 解析仅可见的主档扩展筛选。
     *
     * @param query 提交的筛选条件
     * @param resource 规格业务页
     * @param candidates 候选不支持来源扩展过滤
     * @return 授权品牌范围，无品牌查看权时关联查询匹配零行
     */
    private ResolvedDataScope prepareSkuQuery(ProductSkuQueryDTO query, String resource, boolean candidates) {
        // 查阅款号权限与规格组权限同时成立，避免脱离来源单独读取。
        requireAction("query");
        requireView(ITEM, "skus");
        // 表头按各入口的声明校验，旧协议不能抢占排序。
        query.setSortItemList(null);
        PageUtil.validateHeaders(query);
        // 通过搜索、排序和关联筛选也不能推断未授权资料。
        Set<String> keys = new HashSet<>();
        if (query.getItemId() != null || StringUtils.isNotEmpty(query.getItemCode())
                || StringUtils.isNotEmpty(query.getKeyword())) keys.add("itemId");
        if (StringUtils.isNotEmpty(query.getItemName())) keys.add("itemName");
        if (StringUtils.isNotEmpty(query.getColorName())) keys.add("itemColorId");
        if (StringUtils.isNotEmpty(query.getSizeName())) keys.add("itemSizeId");
        if (StringUtils.isNotEmpty(query.getBrandName())) keys.add("itemBrandId");
        if (StringUtils.isNotEmpty(query.getBarcode())) keys.add("barcode");
        query.setSubItemCode(trim(query.getSubItemCode()));
        if (query.getSubItemCode() != null) keys.add("subItemCode");
        if (StringUtils.isNotEmpty(query.getSubItemName())) keys.add("subItemName");
        if (StringUtils.isNotEmpty(query.getBrandItemCode())) keys.add("brandItemCode");
        if (StringUtils.isNotEmpty(query.getOldBarcode())) keys.add("oldBarcode");
        if (StringUtils.isNotEmpty(query.getExternalBarcode())) keys.add("externalBarcode");
        if (query.getBarcodeApprovedFlag() != null) keys.add("barcodeApprovedFlag");
        if (query.getDisabledFlag() != null) keys.add("disabledFlag");
        if (query.getPriceApprovedFlag() != null) keys.add("priceApprovedFlag");
        if (query.getEffectiveDate() != null) {
            // 期间查询依赖起止日期，两端均须可读。
            check(PRICE.equals(resource) && !candidates, "只有已定价规格支持生效日期筛选");
            keys.add("effectiveFrom");
            keys.add("effectiveTo");
        }
        // 来源权限同样约束表头筛选、排序与可选组合。
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(f -> keys.add(f.getField()));
        if (query.getHeaderSort() != null) keys.add(query.getHeaderSort().getField());
        if (candidates && BARCODE.equals(resource)) {
            // 发号候选定位未占用的组合，不允许按已存规格的值反推。
            check(Set.of("itemId", "itemName", "itemColorId", "itemSizeId", "itemBrandId", "subItemCode",
                    "itemCode", "colorName", "sizeName", "brandName").containsAll(keys), "发号候选仅支持款色码、品牌及子款号");
        }
        if (candidates) keys.addAll(List.of("itemId", "itemColorId", "itemSizeId"));
        check(keys.stream().allMatch(key -> readableSku(resource, key)), "无权使用所选规格字段");
        // 来源动态字段只允许使用已有款号的主档值，明细条件不可通过投影页面传入。
        check(!candidates || StringUtils.isBlank(query.getExtensionFilter()), "候选不支持动态筛选");
        // 人员和动态字段都作用于原款号。先核关联两端，再解析字段与候选，清空筛选仍允许查规格。
        String filter = query.getExtensionFilter();
        if (PageDesignService.hasProjectionFilter(filter) && !readableSku(resource, "itemId")) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少款号来源字段查看权限");
        }
        query.prepareFilters(pageDesign, ITEM, filter);
        if (!query.dynamicConditions().isEmpty()) {
            // 仅接受实际发布且在只读投影中可见的字段。
            var codes = pageDesign.schema(ITEM).fields().stream().filter(v -> !v.field().detail())
                    .map(v -> v.field().code()).collect(Collectors.toSet());
            check(query.dynamicConditions().stream().allMatch(f -> codes.contains(f.code())), "不支持该来源字段");
        }
        // 关联品牌单独解析范围，禁止复用款号范围。
        return readableSku(resource, "itemBrandId") ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null;
    }

    /**
     * 执行流程：先裁剪无权的关联键、标签和条码 -> 按可读的真实款号去重 -> 页面批量取值。
     *
     * @param rows 仅由下方两个规格查询提供的已授权行
     * @param resource 条码或价格入口
     * @param fill 是否需要界面上的来源扩展值
     */
    private void protectSkuRows(List<?> rows, String resource, boolean fill) {
        // 仅用服务端固定属性操作两种独立的授权输出，避免候选及导出遗漏来源检查。
        var beans = rows.stream().map(BeanWrapperImpl::new).toList();
        // 读者不具备来源查看权时，授权列对应的真实值不能流入导出和详情。
        for (String key : List.of("itemId", "itemCode", "itemVersion", "itemColorId", "colorName", "itemSizeId", "sizeName",
                "itemName", "itemBrandId", "brandName", "barcode", "subItemCode", "subItemName", "brandItemCode",
                "oldBarcode", "externalBarcode", "barcodeApprovedFlag")) {
            if (!readableSku(resource, key)) {
                // 关联键与名称同步清除。
                beans.forEach(b -> b.setPropertyValue(key, null));
            }
        }
        // 仅使用已通过记录范围和字段裁剪的款号键，不能借规格主键或请求参数寻找来源。
        Map<Long, PageRecords.Entry> sources = new LinkedHashMap<>();
        for (var bean : beans) {
            bean.setPropertyValue("extensions", null);
            if (!fill) continue;
            Long owner = (Long) bean.getPropertyValue("itemId");
            if (owner == null || owner <= 0 || sources.containsKey(owner)) continue;
            var entry = new PageRecords.Entry();
            entry.setId(owner);
            sources.put(owner, entry);
        }
        if (sources.isEmpty()) return;
        // 同款多规格只读取一次，缺少来源的行保持空值。
        pageDesign.fill(ITEM, List.copyOf(sources.values()));
        for (var bean : beans) {
            var source = sources.get(bean.getPropertyValue("itemId"));
            if (source != null) bean.setPropertyValue("extensions", source.getExtensions());
        }
    }

    /**
     * 执行流程：校验条码查询字段和页码 -> 按款号范围分页 -> 正式记录补充来源动态字段。
     *
     * @param query 筛选条件
     * @param candidates 是否查询候选
     * @return 条码分页
     */
    @Override
    public PageResult<ProductBarcodeVO> queryBarcodes(ProductSkuQueryDTO query, boolean candidates) {
        // 分页前校验授权，禁止通过负数关闭分页。
        log.info("规格条码 - 分页查询, page: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "分页参数必须为正数");
        var brands = prepareSkuQuery(query, BARCODE, candidates);
        // 共用计数条件，停用组合保持占用。
        Page<?> page = PageUtil.convert2PageQuery(query);
        var rows = skuDao.queryBarcodes(page, query, skuReadScope(candidates), candidates, brands);
        // 规格的动态字段只读取实际款号的主档数据。
        protectSkuRows(rows, BARCODE, !candidates);
        // 原行范围和字段裁剪完成后，按款内主键补充可见的标准档案键。
        if (skuArchiveReferences != null) skuArchiveReferences.barcodes(rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 执行流程：限定规格主键 -> 查询范围内记录 -> 未命中时拒绝，否则按列表规则裁剪。
     *
     * @param id 规格主键
     * @return 可见的条码详情
     */
    @Override
    public ProductBarcodeVO queryBarcode(Long id) {
        // 主键条件不改变记录范围和来源检查。
        log.info("规格条码 - 读取详情, id: {}", id);
        var query = new ProductSkuQueryDTO();
        query.setId(id);
        var brands = prepareSkuQuery(query, BARCODE, false);
        // 使用已授权数据集定位，越界与不存在采用同一响应。
        var rows = skuDao.queryBarcodes(null, query, skuReadScope(false), false, brands);
        check(rows.size() == 1, "规格条码不存在或超出授权范围");
        protectSkuRows(rows, BARCODE, true);
        // 原行范围和字段裁剪完成后，按款内主键补充可见的标准档案键。
        if (skuArchiveReferences != null) skuArchiveReferences.barcodes(rows);
        return rows.get(0);
    }

    /**
     * 执行流程：校验条码查询条件 -> 限量读取完整结果，超限拒绝 -> 按导出模型转换状态。
     *
     * @param query 不含页面限制的完整筛选
     * @return 条码导出行
     */
    @Override
    public List<ProductBarcodeExcelVO> exportBarcodes(ProductSkuQueryDTO query) {
        // 复用页面的过滤条件，不沿用用户当前页。
        var brands = prepareSkuQuery(query, BARCODE, false);
        var rows = skuDao.queryBarcodes(new Page<>(1, SKU_EXPORT_LIMIT + 1, false), query, skuReadScope(false), false, brands);
        // 上限以实际授权结果计算，不能截断成伪完整文件。
        log.info("规格条码 - 导出, rows: {}", rows.size());
        check(rows.size() <= SKU_EXPORT_LIMIT, "导出最多一万行，请缩小筛选范围");
        protectSkuRows(rows, BARCODE, false);
        // 码值保持字符串，状态转换成中文。
        return rows.stream().map(row -> {
            // 统一导出器将再次核对每个导出列的页面授权。
            var out = BeanUtil.copy(row, ProductBarcodeExcelVO.class);
            out.setDisabledFlag(row.getDisabledFlag() ? "停用" : "启用");
            out.setPriceApprovedFlag(row.getPriceApprovedFlag() ? "已审核" : "未审核");
            out.setBarcodeApprovedFlag(row.getBarcodeApprovedFlag() == null ? null
                    : row.getBarcodeApprovedFlag() ? "已审核" : "未审核");
            return out;
        }).toList();
    }

    /**
     * 执行流程：校验价格查询字段和页码 -> 按款号范围分页 -> 正式记录补充来源动态字段。
     *
     * @param query 筛选条件
     * @param candidates 是否查询候选
     * @return 价格分页
     */
    @Override
    public PageResult<ProductPriceVO> queryPrices(ProductSkuQueryDTO.Price query, boolean candidates) {
        // 分页前校验授权，禁止通过负数关闭分页。
        log.info("规格价格 - 分页查询, page: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "分页参数必须为正数");
        var brands = prepareSkuQuery(query, PRICE, candidates);
        // 共用计数条件，停用组合保持占用。
        Page<?> page = PageUtil.convert2PageQuery(query);
        var rows = skuDao.queryPrices(page, query, skuReadScope(candidates), candidates, brands);
        // 规格的动态字段只读取实际款号的主档数据。
        protectSkuRows(rows, PRICE, !candidates);
        // 原行范围和字段裁剪完成后，按款内主键补充可见的标准档案键。
        if (skuArchiveReferences != null) skuArchiveReferences.prices(rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 执行流程：限定规格主键 -> 查询范围内记录 -> 未命中时拒绝，否则按列表规则裁剪。
     *
     * @param id 规格主键
     * @return 可见的价格详情
     */
    @Override
    public ProductPriceVO queryPrice(Long id) {
        // 主键条件不改变记录范围和来源检查。
        log.info("规格价格 - 读取详情, id: {}", id);
        var query = new ProductSkuQueryDTO.Price();
        query.setId(id);
        var brands = prepareSkuQuery(query, PRICE, false);
        // 使用已授权数据集定位，越界与不存在采用同一响应。
        var rows = skuDao.queryPrices(null, query, skuReadScope(false), false, brands);
        check(rows.size() == 1, "规格价格不存在或超出授权范围");
        protectSkuRows(rows, PRICE, true);
        // 原行范围和字段裁剪完成后，按款内主键补充可见的标准档案键。
        if (skuArchiveReferences != null) skuArchiveReferences.prices(rows);
        // 历史只跟随有权查看的同一规格，明细的每项金额和日期由字段映射再次过滤。
        if (fields.canView(PRICE, "updateTime") && (fields.canView(PRICE, "tagPrice")
                || fields.canView(PRICE, "outPrice") || fields.canView(PRICE, "costPrice"))) {
            // 限制为已读取主记录的先前版本，防止并发调价的后续记录混入。
            var previous = priceHistory.selectList(new Page<>(1, PRICE_HISTORY_LIMIT, false),
                    Wrappers.lambdaQuery(ProductPriceHistoryEntity.class)
                            .eq(ProductPriceHistoryEntity::getSkuId, id)
                            .lt(ProductPriceHistoryEntity::getSourceVersion, rows.get(0).getVersion())
                            .orderByDesc(ProductPriceHistoryEntity::getSourceVersion));
            rows.get(0).setPreviousPrices(previous.stream().map(entry -> {
                // 历史表写入时间对应原价格被修改的时点，使用主记录更新时间的查看权。
                var old = BeanUtil.copy(entry, ProductPriceVO.Previous.class);
                old.setChangeTime(entry.getCreateTime());
                return old;
            }).toList());
        }
        return rows.get(0);
    }

    /**
     * 执行流程：校验价格查询条件 -> 限量读取完整结果，超限拒绝 -> 按导出模型转换状态。
     *
     * @param query 不含页面限制的完整筛选
     * @return 价格导出行
     */
    @Override
    public List<ProductPriceExcelVO> exportPrices(ProductSkuQueryDTO.Price query) {
        // 复用页面的过滤条件，不沿用用户当前页。
        var brands = prepareSkuQuery(query, PRICE, false);
        var rows = skuDao.queryPrices(new Page<>(1, SKU_EXPORT_LIMIT + 1, false), query, skuReadScope(false), false, brands);
        // 上限以实际授权结果计算，不能截断成伪完整文件。
        log.info("规格价格 - 导出, rows: {}", rows.size());
        check(rows.size() <= SKU_EXPORT_LIMIT, "导出最多一万行，请缩小筛选范围");
        protectSkuRows(rows, PRICE, false);
        // 码值保持字符串，状态转换成中文。
        return rows.stream().map(row -> {
            // 统一导出器将再次核对每个导出列的页面授权。
            var out = BeanUtil.copy(row, ProductPriceExcelVO.class);
            out.setDisabledFlag(row.getDisabledFlag() ? "停用" : "启用");
            out.setPriceApprovedFlag(row.getPriceApprovedFlag() ? "已审核" : "未审核");
            out.setBarcodeApprovedFlag(row.getBarcodeApprovedFlag() == null ? null
                    : row.getBarcodeApprovedFlag() ? "已审核" : "未审核");
            return out;
        }).toList();
    }

    /**
     * 执行流程：检查款号和来源字段 -> 以款号为根按固定顺序锁定 -> 排除内建款与停用款。
     *
     * @param id 请求中的所属款号
     * @param resource 服务端固定的业务入口
     * @return 可维护规格的有效主档
     */
    private ProductItemEntity skuOwner(Long id, String resource) {
        // 所有写入均复核父档读取范围和原始来源权限。
        requireAction("query");
        requireView(ITEM, "skus", "code");
        requireView(resource, "itemId");
        // 按款号范围加锁，指定其他款号无法影响不属于该款的规格。
        var owners = index(super.baseMapper.lockItems(List.of(id), scope()), ProductItemEntity::getId);
        var item = target(owners, id, null);
        check(!item.getDisabledFlag(), "所属款号已停用");
        RequestUtil.verifyCurrentSession();
        return item;
    }

    /**
     * 执行流程：锁定本款规格 -> 校验目标归属及版本 -> 返回当前数据库原值。
     *
     * @param item 所属款号
     * @param id 规格主键
     * @param version 界面持有的规格版本
     * @return 通过归属校验的规格
     */
    private ProductSkuEntity currentSku(ProductItemEntity item, Long id, Integer version) {
        // 与批量发号、调价遵循同一顺序，防止跨款和旧版本覆盖。
        var sku = ownedSku(super.baseMapper.lockSkus(List.of(item.getId()), scope()), item.getId(), id);
        matched(version.equals(sku.getVersion()));
        return sku;
    }

    /**
     * 执行流程：核对款内颜色与尺码 -> 仅分品牌款需要品牌来源权 -> 复用原品牌范围和启用校验。
     *
     * @param item 已锁定所属款
     * @param resource 当前页面
     * @return 该款可用的品牌关系
     */
    private List<Long> skuBrands(ProductItemEntity item, String resource) {
        // 品牌、款色、码均按本款持有的关系授权。
        requireView(ITEM, "colors", "sizes");
        requireView(resource, "itemColorId", "itemSizeId");
        if (item.getSplitBrandFlag()) {
            // 品牌名称和候选要求同一来源授权。
            check(readableSku(resource, "itemBrandId"), "无权使用关联品牌");
        }
        return availableBrands(item, false);
    }

    /**
     * 执行流程：核对字段首次填写权 -> 校验组合和原款版本 -> 创建未定价停用规格，唯一键冲突回滚。
     *
     * @param input 单一款色码组合与条码
     * @return 新规格主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "新增规格条码")
    public String createBarcode(ProductBarcodeAddDTO input) {
        // 条码单独新增不会顺带写入未经授权的默认价格。
        log.info("条码管理 - 新增条码, itemId: {}", input.getItemId());
        var item = skuOwner(input.getItemId(), BARCODE);
        matched(input.getItemVersion().equals(item.getVersion()));
        requireBarcodeCreation();
        if (item.getSplitBrandFlag()) fields.requireEdit("productBarcodeCreate", "itemBrandId");
        // 复用款号状态、品牌与色码规格规则。
        var brands = skuBrands(item, BARCODE);
        var row = BeanUtil.copy(input, ProductSkuEntity.class);
        row.setBarcode(trim(input.getBarcode()));
        normalizeVariant(row, VARIANT_TEXT);
        var supplied = new BeanWrapperImpl(row);
        for (String key : VARIANT_TEXT) {
            // 非空附加值只允许写到获得首次填写权的字段。
            if (StringUtils.isNotEmpty((String) supplied.getPropertyValue(key))) {
                requireView(BARCODE, key);
                fields.requireEdit("productBarcodeCreate", key);
            }
        }
        row.setBarcodeApprovedFlag(false);
        row.setDisabledFlag(true);
        row.setPriceApprovedFlag(false);
        validateIdentity(item, row, brands);
        try {
            // 并发占用同一组合或同一条码由两条唯一索引最终裁决。
            matched(skuDao.insert(row) == 1);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "规格组合或条码已被占用");
        }
        // 单独发号与批量发号复用相同新增列规则和真实规格主键。
        pageDesign.saveRowChanges(ITEM,item.getId(),"skus",List.of(input),Collections.singletonList(null),
                List.of(row.getId()),Set.of());
        // 与款号页面共享主档版本，避免另一入口覆盖当前修改。
        touch(item);
        return row.getId().toString();
    }

    /**
     * 执行流程：锁定原规格 -> 合并实际提交的授权字段 -> 核实停用、审核和套装关系 -> 仅保存差异。
     *
     * @param input 待合并的条码与组合
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "修改规格条码")
    public void updateBarcode(ProductBarcodeUpdateDTO input) {
        // 品牌锁必须先于规格锁，遵循既有启用流程。
        log.info("条码管理 - 修改条码, id: {}", input.getId());
        var item = skuOwner(input.getItemId(), BARCODE);
        var brands = skuBrands(item, BARCODE);
        var old = currentSku(item, input.getId(), input.getVersion());
        check(!Boolean.TRUE.equals(old.getBarcodeApprovedFlag()), "请先撤销条码审核");
        check(old.getDisabledFlag() && !old.getPriceApprovedFlag(), "请先停用条码并撤销价格审核");
        // 先按锁定的原品牌核对来源权限，再校验合并后的目标品牌，防止借合法新品牌移走越界规格。
        check(brands.contains(old.getItemBrandId()), "原规格品牌已停用或超出授权范围");
        requireVariantSource(old, BARCODE);
        // 有套装引用或作为套装已有配套关系时，不允许改换其组合。
        check(mappingDao.selectCount(Wrappers.lambdaQuery(ProductSetSkuEntity.class)
                .eq(ProductSetSkuEntity::getSetSkuId, old.getId()).or()
                .eq(ProductSetSkuEntity::getChildSkuId, old.getId())) == 0, "该规格已有套装对照，不能修改");
        // 未提交字段保留原值，修改入口不接收换款或改价。
        var merged = fields.merge(BeanUtil.copy(old, ProductBarcodeUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, ProductSkuEntity.class);
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted == null) submitted = Set.of();
        // 兼容已有非标准条码及子款文字。局部修改不得顺带清洗未提交或无权字段。
        if (submitted.contains("barcode")) row.setBarcode(trim(row.getBarcode()));
        normalizeVariant(row, submitted);
        validateIdentity(item, row, brands);
        // 有定价的规格不能通过重绑转移到另一颜色、尺码或品牌。
        var update = Wrappers.lambdaUpdate(ProductSkuEntity.class);
        boolean changed = assign(update, ProductSkuEntity::getItemColorId, old, row);
        changed |= assign(update, ProductSkuEntity::getItemSizeId, old, row);
        changed |= assign(update, ProductSkuEntity::getItemBrandId, old, row);
        changed |= assign(update, ProductSkuEntity::getSubItemCode, old, row);
        check(!changed || (!priced(old) && !skuDao.hasCustomerPrice(old.getId())),
                "已定价的规格不可更换款色、尺码、品牌或子款号");
        // 仅改配时复核下游引用，允许修订旧条码等非组合信息。
        check(!changed || !skuDao.hasDocumentReferences(old.getId()),
                "已有单据引用该规格，不可更换款色、尺码、品牌或子款号");
        changed |= assign(update, ProductSkuEntity::getSubItemName, old, row);
        changed |= assign(update, ProductSkuEntity::getBrandItemCode, old, row);
        changed |= assign(update, ProductSkuEntity::getOldBarcode, old, row);
        changed |= assign(update, ProductSkuEntity::getExternalBarcode, old, row);
        changed |= assign(update, ProductSkuEntity::getBarcode, old, row);
        if (!changed) return;
        try {
            // 同一事务内更新条码与聚合根版本，冲突不允许部分成功。
            saveSku(old, update);
            touch(item);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "规格组合或条码已被占用");
        }
    }

    /**
     * 执行流程：校验启停字段权 -> 读取当前款号版本 -> 复用套装锁顺序与目标规格版本检查。
     *
     * @param input 目标启停状态
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "切换规格条码启停")
    public void changeBarcodeStatus(ProductBarcodeUpdateDTO.Status input) {
        // 先读取版本而不预锁目标，套装需要统一按主键锁定全部子款。
        log.info("条码管理 - 切换启停, id: {}", input.getId());
        requireAction("query");
        requireView(ITEM, "skus", "code");
        requireView(BARCODE, "itemId");
        fields.requireEdit(BARCODE, "disabledFlag");
        var item = target(visible(List.of(input.getItemId())), input.getItemId(), null);
        check(!item.getDisabledFlag(), "所属款号已停用");
        // 锁后再次校验主档及规格版本，合法启用仍须通过原套装完整性检查。
        var action = new ProductItemActionDTO();
        action.setId(input.getItemId());
        action.setVersion(item.getVersion());
        action.setSkuId(input.getId());
        action.setDisabledFlag(input.getDisabledFlag());
        changeSkuStatus(action, input.getVersion());
    }

    /**
     * 执行流程：逐项检查金额存在性 -> 零元也算已定价。
     *
     * @param sku 当前规格
     * @return 至少一项金额存在
     */
    private static boolean priced(ProductSkuEntity sku) {
        // 不能用金额大于零判断新增或修改。
        return sku.getTagPrice() != null || sku.getOutPrice() != null || sku.getCostPrice() != null;
    }

    /**
     * 执行流程：按款锁定规格 -> 验证定价权限和每项原值 -> 只合并变更列 -> 与接收回执一起提交。
     * 已审核、金额超出精度或任一原值不符时拒绝整笔，禁止把报价单的其他内容带过来。
     * @param itemId 本地款号
     * @param id 本地规格
     * @param before 来源原值
     * @param after 来源新值
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "同步规格价格")
    public void applySourcePrice(Long itemId, Long id, Map<String, String> before, Map<String, String> after) {
        // 不接收通用属性路径，尤其不得通过调价写入审核标志、库存和来源。
        log.info("价格管理 - 接收档案调价, id: {}", id);
        check(!after.isEmpty() && after.keySet().equals(before.keySet()), "价格前后列不一致");
        // 查询、款号归属和审核状态各自受原业务权限保护。
        StpAdminUtil.checkPermission("product:price:query");
        requireView(PRICE, "priceApprovedFlag");
        // 先锁主档及品牌，再锁本款规格，保持与现有调价一致的锁序。
        var item = skuOwner(itemId, PRICE);
        var brands = skuBrands(item, PRICE);
        var old = ownedSku(super.baseMapper.lockSkus(List.of(itemId), scope()), itemId, id);
        requirePriceIdentity(old, brands);
        check(!old.getPriceApprovedFlag(), "请先撤审规格价格");
        // 首次定价沿用新增授权，不能用修改权限补填一条未定价规格。
        boolean existing = priced(old);
        StpAdminUtil.checkPermission(existing ? "product:price:update" : "product:price:add");
        RequestUtil.requireOpenRoute(existing ? "PUT /openapi/product/price" : "POST /openapi/product/price");
        // 复制原值以保留其他价格、生效期及本地独有资料。
        var next = BeanUtil.copy(old, ProductSkuEntity.class);
        for (String column : after.keySet()) {
            // 仅允许已确认的价格列，先检查权限，再比对原值。
            String field = switch (column) {
                case "tag_price" -> "tagPrice";
                case "out_price" -> "outPrice";
                case "cost_price" -> "costPrice";
                default -> throw failure(UserErrorCode.PARAM_ERROR, "不支持的规格调价列");
            };
            requireView(PRICE, field);
            fields.requireEdit(existing ? PRICE : "productPriceCreate", field);
            // 数值等价即可，零价与空值严格区分。
            BigDecimal previous = sourceAmount(before.get(column));
            BigDecimal amount = sourceAmount(after.get(column));
            switch (column) {
                case "tag_price" -> {
                    matched(sameAmount(old.getTagPrice(), previous));
                    next.setTagPrice(amount);
                }
                case "out_price" -> {
                    matched(sameAmount(old.getOutPrice(), previous));
                    next.setOutPrice(amount);
                }
                case "cost_price" -> {
                    matched(sameAmount(old.getCostPrice(), previous));
                    next.setCostPrice(amount);
                }
            }
        }
        // 复用已有历史记录、版本条件、金额非全空和款号刷新规则。
        persistPrice(item, old, next);
    }

    /** 执行流程：保留空值 -> 按衣智 decimal(10,4) 与本地非负约束校验 -> 无舍入解析。 */
    private static BigDecimal sourceAmount(String value) {
        if (value == null) {
            return null;
        }
        // 只接受原始十进制文本，禁止指数、负数和多余精度。
        check(value.matches("[0-9]{1,6}([.][0-9]{1,4})?"), "规格价格超出可同步范围");
        return new BigDecimal(value);
    }

    /**
     * 执行流程：按父档范围锁定规格 -> 复核来源款色码和规格版本 -> 仅更新用户确认的出货价。
     * 报价金额由来源服务从已审单读取，不覆盖既有的生效期、客户价或其他价格。
     *
     * @param itemId 已审报价所属款号
     * @param prices 当前款号明确勾选的规格和授权金额
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "已审报价回写规格出货价")
    public void applyQuotedPrices(Long itemId, List<QuotedPrice> prices) {
        StpAdminUtil.checkPermission("sample:quote:transferPrice");
        StpAdminUtil.checkPermission("product:price:query");
        requireView(PRICE, "outPrice", "priceApprovedFlag");
        var item = skuOwner(itemId, PRICE);
        var brands = skuBrands(item, PRICE);
        var skus = index(super.baseMapper.lockSkus(List.of(itemId), scope()), ProductSkuEntity::getId);
        var colors = index(super.baseMapper.readColors(itemId, false, scope()), ProductItemColorEntity::getId);
        var sizes = index(super.baseMapper.readSizes(itemId, false, scope()), ProductItemSizeEntity::getId);
        boolean changed = false;
        for (var row : prices) {
            var sku = skus.get(row.skuId());
            check(sku != null && itemId.equals(sku.getItemId()), "目标规格不属于所选报价款号");
            matched(row.version().equals(sku.getVersion()));
            requirePriceIdentity(sku, brands);
            check(!sku.getPriceApprovedFlag(), "请先撤审规格价格");
            var color = colors.get(sku.getItemColorId());
            var size = sizes.get(sku.getItemSizeId());
            check(color != null && !color.getDisabledFlag() && (row.color() == null || row.color().equals(color.getName())),
                    "目标款色已停用或不符合报价");
            check(size != null && !size.getDisabledFlag() && (row.size() == null || row.size().equals(size.getName())),
                    "目标尺码已停用或不符合报价");
            check(item.getSplitBrandFlag() == (sku.getItemBrandId() != null) && StringUtils.isNotBlank(sku.getBarcode()),
                    "目标规格品牌或条码不符合当前要求");
            boolean existing = priced(sku);
            StpAdminUtil.checkPermission(existing ? "product:price:update" : "product:price:add");
            fields.requireEdit(existing ? PRICE : "productPriceCreate", "outPrice");
            check(!sameAmount(sku.getOutPrice(), row.price()), "存在与原出货价相同的规格，请取消勾选后重试");
            check(sku.getOutPrice() == null || row.replace(), "规格已有出货价，请确认后替换");
            // 报价转入只改本次指定的出货价，原价留在同一规格下。
            retainPrice(sku);
            saveSku(sku, Wrappers.lambdaUpdate(ProductSkuEntity.class).set(ProductSkuEntity::getOutPrice, row.price()));
            changed = true;
        }
        if (changed) {
            touch(item);
        }
    }

    /**
     * 执行流程：检查价格存在性和日期顺序 -> 比较授权列 -> 仅有差异时推进规格和主档版本。
     *
     * @param item 已锁定的所属款
     * @param old 当前规格
     * @param row 首次提交或合并后的价格
     */
    private void persistPrice(ProductItemEntity item, ProductSkuEntity old, ProductSkuEntity row) {
        // 明确清空一项允许保留其他价格，不允许清空全部金额导致价格从正式列表消失。
        check(priced(row), "请至少填写一项价格");
        check(row.getEffectiveFrom() == null || row.getEffectiveTo() == null
                || !row.getEffectiveFrom().isAfter(row.getEffectiveTo()), "生效日期不能晚于截止日期");
        // 数值等价时不更新，显式清空同步写入数据库空值。
        var update = Wrappers.lambdaUpdate(ProductSkuEntity.class);
        boolean changed = assign(update, ProductSkuEntity::getTagPrice, old, row);
        changed |= assign(update, ProductSkuEntity::getOutPrice, old, row);
        changed |= assign(update, ProductSkuEntity::getCostPrice, old, row);
        changed |= assign(update, ProductSkuEntity::getEffectiveFrom, old, row);
        changed |= assign(update, ProductSkuEntity::getEffectiveTo, old, row);
        if (changed) {
            // 原状态和版本作为并发条件，刷新聚合根可使旧款号草稿失效。
            retainPrice(old);
            saveSku(old, update);
            touch(item);
        }
    }

    /**
     * 区分首次定价 -> 保存同一已锁定规格的旧版本 -> 若随后更新冲突则一同回滚。
     * @param old 调整前的规格和价格
     */
    private void retainPrice(ProductSkuEntity old) {
        // 未定价没有可用旧值，不能补写成零元。
        if (!priced(old)) return;
        // 不复制规格主键至历史记录主键，历史 ID 与时间均由框架分配。
        var previous = new ProductPriceHistoryEntity();
        previous.setSkuId(old.getId());
        previous.setSourceVersion(old.getVersion());
        previous.setTagPrice(old.getTagPrice());
        previous.setOutPrice(old.getOutPrice());
        previous.setCostPrice(old.getCostPrice());
        previous.setEffectiveFrom(old.getEffectiveFrom());
        previous.setEffectiveTo(old.getEffectiveTo());
        // 来源及版本唯一键防止同一旧版被重复归档。
        matched(priceHistory.insert(previous) == 1);
    }

    /**
     * 执行流程：按原品牌有效范围核实规格，存在子款时还须能识别真实子款号。
     *
     * @param sku 已确认归属及版本的规格
     * @param brands 在规格之前锁定的本款可用品牌
     */
    private void requirePriceIdentity(ProductSkuEntity sku, List<Long> brands) {
        // 价格编辑不重新指定颜色或尺码，但不能使用已停用或超出本人范围的品牌。
        check(brands.contains(sku.getItemBrandId()), "原规格品牌已停用或超出授权范围");
        requireVariantSource(sku, PRICE);
    }

    /**
     * 执行流程：原款沿用原来的授权，子款必须同时有当前入口及来源条码的查询和子款号查看权。
     *
     * @param sku 目标规格
     * @param resource 独立价格或条码权限资源
     */
    private void requireVariantSource(ProductSkuEntity sku, String resource) {
        // 同款色码可能有多个子款，无法查看子款号时禁止仅凭主键修改。
        if (StringUtils.isNotEmpty(sku.getSubItemCode())) {
            check(StpAdminUtil.hasPermission("product:barcode:query") && fields.canView(BARCODE, "subItemCode")
                    && fields.canView(resource, "subItemCode"), "无权识别目标规格的子款号");
        }
    }

    /**
     * 执行流程：复核可选款色码 -> 仅对未定价且未审核规格首次填价 -> 推进版本。
     *
     * @param input 首次定价
     * @return 原规格主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "新增规格价格")
    public String createPrice(ProductPriceAddDTO input) {
        // 不能将已有价格当作首次填写，绕过修改权。
        log.info("价格管理 - 首次定价, id: {}", input.getId());
        var item = skuOwner(input.getItemId(), PRICE);
        var brands = skuBrands(item, PRICE);
        var old = currentSku(item, input.getId(), input.getVersion());
        requirePriceIdentity(old, brands);
        validateIdentity(item, old, brands);
        check(!old.getPriceApprovedFlag() && !priced(old), "已有价格或价格已审核，不能重复新增");
        // 首次填写同时要求页面可见，有权清空与未提交分开处理。
        for (String key : List.of("tagPrice", "outPrice", "costPrice", "effectiveFrom", "effectiveTo")) {
            if (fields.submitted(input, key)) {
                requireView(PRICE, key);
                fields.requireEdit("productPriceCreate", key);
            }
        }
        persistPrice(item, old, BeanUtil.copy(input, ProductSkuEntity.class));
        return old.getId().toString();
    }

    /**
     * 执行流程：校验未审和已定价 -> 按实际提交合并 -> 校验生效区间并保存。
     *
     * @param input 修改的价格字段
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "修改规格价格")
    public void updatePrice(ProductPriceUpdateDTO input) {
        // 目标必须是已定价的本款规格，禁止通过编辑接口代替首次填写。
        log.info("价格管理 - 修改价格, id: {}", input.getId());
        var item = skuOwner(input.getItemId(), PRICE);
        var brands = skuBrands(item, PRICE);
        var old = currentSku(item, input.getId(), input.getVersion());
        requirePriceIdentity(old, brands);
        check(!old.getPriceApprovedFlag() && priced(old), "仅可修改未审核的已有价格");
        // 通过字段登记的提交集合区分未提交、零值及主动清空。
        var merged = fields.merge(BeanUtil.copy(old, ProductPriceUpdateDTO.class), input);
        persistPrice(item, old, BeanUtil.copy(merged, ProductSkuEntity.class));
    }

    /**
     * 校验操作与目标字段 -> 锁同款全部规格并检查每条版本 -> 仅写实质差异 -> 一次刷新款号并审计。
     * @param input 选定规格和统一替换的非空金额
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "批量调整规格价格")
    public void updateBatchPrices(ProductPriceUpdateDTO.Batch input) {
        // 批改不继承普通编辑权限，反向亦然。
        StpAdminUtil.checkPermission("product:price:query");
        StpAdminUtil.checkPermission("product:price:update");
        StpAdminUtil.checkPermission("product:price:batchUpdate");
        requireView(PRICE, "priceApprovedFlag", "itemColorId", "itemSizeId");
        check(input.getTagPrice() != null || input.getOutPrice() != null || input.getCostPrice() != null, "请至少填写一项价格");
        // 每个目标金额独立核验，不能悄悄略过无权列。
        if (input.getTagPrice() != null) fields.requireEdit(PRICE, "tagPrice");
        if (input.getOutPrice() != null) fields.requireEdit(PRICE, "outPrice");
        if (input.getCostPrice() != null) fields.requireEdit(PRICE, "costPrice");
        // 与普通调价保持锁序，先锁款再锁规格，避免多行重复读全款。
        var item = skuOwner(input.getItemId(), PRICE);
        var brands = skuBrands(item, PRICE);
        var locked = index(super.baseMapper.lockSkus(List.of(item.getId()), scope()), ProductSkuEntity::getId);
        // 同一规格在本次操作中只能出现一次。
        Set<Long> selected = new LinkedHashSet<>();
        for (var target : input.getTargets()) {
            // 版本、归属、品牌和子款身份全部校验后才开始写。
            check(item.getId().equals(target.getItemId()) && selected.add(target.getId()), "只能调整同款不重复的规格");
            var sku = locked.get(target.getId());
            check(sku != null && item.getId().equals(sku.getItemId()), "规格不存在或不属于当前款号");
            matched(target.getVersion().equals(sku.getVersion()));
            requirePriceIdentity(sku, brands);
            check(Boolean.FALSE.equals(sku.getPriceApprovedFlag()) && priced(sku), "仅可批量调整未审核的已有价格");
        }
        // 只写指定金额，明细日期、其他价格及历史销售单保持不变。
        boolean changed = false;
        for (Long id : selected) {
            // 金额等价不写入、版本不递增。
            var old = locked.get(id);
            var next = BeanUtil.copy(old, ProductSkuEntity.class);
            if (input.getTagPrice() != null) next.setTagPrice(input.getTagPrice());
            if (input.getOutPrice() != null) next.setOutPrice(input.getOutPrice());
            if (input.getCostPrice() != null) next.setCostPrice(input.getCostPrice());
            // 条件更新带上原版本及审核状态，失败回滚整批。
            var update = Wrappers.lambdaUpdate(ProductSkuEntity.class);
            boolean different = assign(update, ProductSkuEntity::getTagPrice, old, next);
            different |= assign(update, ProductSkuEntity::getOutPrice, old, next);
            different |= assign(update, ProductSkuEntity::getCostPrice, old, next);
            if (different) {
                // 与所有选定行处于同一事务，避免只保存部分历史。
                retainPrice(old);
                saveSku(old, update);
                changed = true;
            }
        }
        // 同款只更新一次，所有价格相同则维持原版。
        if (changed) touch(item);
    }

    /**
     * 执行流程：保留文字及前导零，统一空子款索引值，校验子款名与子款号。
     *
     * @param row 已合并本次提交值的规格
     * @param submitted 允许标准化的字段，编辑时只处理本次实际提交的属性
     */
    private static void normalizeVariant(ProductSkuEntity row, Collection<String> submitted) {
        // 历史子款可脱离当前套装组成存在，不能按子款名称反查或自动改绑。
        if (submitted.contains("subItemCode")) row.setSubItemCode(StringUtils.stripToEmpty(row.getSubItemCode()));
        if (submitted.contains("subItemName")) row.setSubItemName(trim(row.getSubItemName()));
        if (submitted.contains("brandItemCode")) row.setBrandItemCode(trim(row.getBrandItemCode()));
        if (submitted.contains("oldBarcode")) row.setOldBarcode(trim(row.getOldBarcode()));
        if (submitted.contains("externalBarcode")) row.setExternalBarcode(trim(row.getExternalBarcode()));
        if (submitted.contains("subItemCode") || submitted.contains("subItemName")) {
            check(StringUtils.isBlank(row.getSubItemName()) || StringUtils.isNotBlank(row.getSubItemCode()),
                    "填写子款名时须同时提供子款号");
        }
    }

    /**
     * 执行流程：确认审码权限，锁住来源和规格，按当前版本更新审码信息与款号版本。
     *
     * @param input 目标规格、所属款号及规格版本
     * @param approved 独立路由确定审核或撤审
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "变更规格条码审核")
    public void reviewBarcode(ProductBarcodeUpdateDTO.Review input, boolean approved) {
        reviewBarcode(input, approved, RequestUtil.getRequestUserId(), DateUtil.now());
    }

    /** 来源审核人按后台对照解析，执行账号仍由会话及审计记录。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "接收条码审核")
    public void reviewSourceBarcode(ProductBarcodeUpdateDTO.Review input, Long reviewer, java.time.LocalDateTime time) {
        reviewBarcode(input, true, reviewer, time);
    }

    private void reviewBarcode(ProductBarcodeUpdateDTO.Review input, boolean approved, Long reviewer, java.time.LocalDateTime time) {
        // 独立动作不授予改码权，也不代替价格审核。
        log.info("条码管理 - 变更审核状态, id: {}", input.getId());
        requireView(BARCODE, "barcode", "barcodeApprovedFlag");
        fields.requireEdit(BARCODE, "barcodeApprovedFlag");
        var item = skuOwner(input.getItemId(), BARCODE);
        var brands = skuBrands(item, BARCODE);
        var old = currentSku(item, input.getId(), input.getVersion());
        check(brands.contains(old.getItemBrandId()), "原规格品牌已停用或超出授权范围");
        check(Boolean.TRUE.equals(old.getBarcodeApprovedFlag()) != approved, "当前条码审核状态已变更");
        if (approved) validateIdentity(item, old, brands);
        // 一个已填写的属性不可见时，不能在看不全条码信息的情况下作出审核决定。
        var supplied = new BeanWrapperImpl(old);
        for (String key : VARIANT_TEXT) {
            if (StringUtils.isNotEmpty((String) supplied.getPropertyValue(key))) requireView(BARCODE, key);
        }
        saveSku(old, Wrappers.lambdaUpdate(ProductSkuEntity.class)
                .set(ProductSkuEntity::getBarcodeApprovedFlag, approved)
                .set(ProductSkuEntity::getBarcodeApproverId, approved ? reviewer : null)
                .set(ProductSkuEntity::getBarcodeApproveTime, approved ? time : null));
        touch(item);
    }

    /**
     * 执行流程：核对审价字段权限 -> 锁定核实版本、金额与原状态 -> 条件更新，任一不满足即回滚。
     *
     * @param input 目标规格
     * @param approved 审核为真，撤销为假，由独立授权的路由决定
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].itemId", operation = "变更规格价格审核")
    public void reviewPrice(ProductPriceUpdateDTO.Approval input, boolean approved) {
        // 审核和反审均需能读完整的三价和生效区间。
        log.info("价格管理 - 变更审核状态, id: {}", input.getId());
        requireView(PRICE, "tagPrice", "outPrice", "costPrice", "effectiveFrom", "effectiveTo");
        fields.requireEdit(PRICE, "priceApprovedFlag");
        var item = skuOwner(input.getItemId(), PRICE);
        var brands = skuBrands(item, PRICE);
        var old = currentSku(item, input.getId(), input.getVersion());
        requirePriceIdentity(old, brands);
        check(!approved || priced(old), "未填写价格的规格不能审核");
        check(old.getPriceApprovedFlag() != approved, "当前价格审核状态已变更");
        // 保留单一规格的数据和版本；重复或并发操作不覆盖已审核内容。
        saveSku(old, Wrappers.lambdaUpdate(ProductSkuEntity.class).set(ProductSkuEntity::getPriceApprovedFlag, approved));
        touch(item);
    }

    /**
     * 停用状态允许分步设定规格对照，启用时再校验全量关系。
     *
     * 执行流程：锁定套装和子款 -> 逐行核对并复用关系主键 -> 保存对照差异。
     *
     * @param input 已经绑定并校验的请求
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "维护套装规格对照")
    public void updateMappings(ProductItemActionDTO input) {
        log.info("款号档案 - 设置套装规格对照, itemId: {}", input.getId());
        fields.requireEdit(ITEM, "mappings");
        requireView(ITEM, "parts", "skus");
        check(input.getOwnerSetId() == null, "内建款不能维护套装规格对照");
        check(input.getMappings() != null, "请提供套装规格对照");
        // 先检查全部锁定结果，避免只处理可见子集。
        Map<Long, ProductItemEntity> items = lock(input.getId(), input.getVersion(), null, List.of());
        // 来自已校验的款号或本次合法创建输入。
        ProductItemEntity item = items.get(input.getId());
        check(item.getSetFlag(), "仅套装可维护拆件对照");
        // 锁定实际规格，避免并发改配或启停。
        List<ProductSkuEntity> skus = super.baseMapper.lockSkus(items.keySet(), scope());
        // 由款号与规格双重定位，禁止跨款操作。
        ProductSkuEntity sku = ownedSku(skus, item.getId(), input.getSkuId());
        check(sku.getDisabledFlag(), "请先停用当前套装规格");
        // 以库内有效组成确定允许映射的完整集合。
        Map<Long, ProductSetPartEntity> parts = index(super.baseMapper.readParts(item.getId(), false, scope()), ProductSetPartEntity::getId);
        // 已有映射由组成与当前规格确定。旧客户端可仅提交组成，附带动态列时必须同时核对行版本。
        Map<Long, ProductSetSkuEntity> previous = index(super.baseMapper.readMappings(sku.getId(), false, scope()), ProductSetSkuEntity::getPartId);
        for (ProductSetSkuUpdateDTO link : input.getMappings()) {
            verifyLink(item, parts.get(link.getPartId()), items, skus, link.getChildSkuId());
            ProductSetSkuEntity original = previous.get(link.getPartId());
            if (original != null) {
                check(link.getId() == null || original.getId().equals(link.getId()), "套装对照与当前组成不匹配");
                if (link.getRowExtensions() != null) {
                    matched(original.getId().equals(link.getId()) && original.getVersion().equals(link.getVersion()));
                }
                link.setId(original.getId());
            } else {
                check(link.getId() == null && link.getVersion() == null, "新增对照不能指定历史主键或版本");
            }
        }
        RequestUtil.verifyCurrentSession();
        if (syncMappings(sku, input.getMappings())) {
            touch(item);
        }
    }

    /**
     * 锁定套装及全部子款，按组成行将来源颜色、尺码交叉定位到实际规格。
     * 只改一维时沿用原对照的另一维；缺原对照、子款色码不唯一或来源前值冲突均撤回整笔。
     * @param itemId 当前可操作的套装
     * @param rows 已换成本地键的同次变更
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "同步套装规格对照")
    public void syncSetMappings(Long itemId, List<Change> rows) {
        fields.requireEdit(ITEM, "mappings");
        requireView(ITEM, "parts", "skus", "colors", "sizes");
        requireView("productItemColor", "code", "name");
        requireView("productItemSize", "code", "name");
        // 同时锁定主款、子款和规格，按当前可见版本核实全部归属。
        var current = target(visible(List.of(itemId)), itemId, null);
        var items = lock(itemId, current.getVersion(), null, List.of());
        var item = items.get(itemId);
        check(item.getSetFlag(), "仅套装可以维护规格对照");
        var skus = super.baseMapper.lockSkus(items.keySet(), scope());
        var parts = index(super.baseMapper.readParts(itemId, false, scope()), ProductSetPartEntity::getId);
        // 同一组成的颜色、尺码分别以主款的款色、款码为键，不能按名称猜测。
        Map<Long, Map<Long, Change>> colors = new LinkedHashMap<>(), sizes = new LinkedHashMap<>();
        Set<Long> affected = new LinkedHashSet<>();
        for (Change row : rows) {
            boolean color = "ba_item_suit_color".equals(row.getKind());
            String key = color ? "item_color_id" : "item_size_id";
            var image = row.getAfter().isEmpty() ? row.getBefore() : row.getAfter();
            check(image.containsKey("suit_id") && image.containsKey(key) && image.containsKey("item_id")
                    && image.get("item_id").asLong() == itemId, "套装色码归属不完整");
            if ("UPDATE".equals(row.getOperation())) {
                for (String field : List.of("item_id", "suit_id", key)) {
                    check(image.get(field).equals(row.getBefore().get(field)), "不能改挂套装色码");
                }
            }
            Long part = image.get("suit_id").asLong();
            check(parts.containsKey(part), "套装组成不属于当前款号");
            affected.add(part);
            check((color ? colors : sizes).computeIfAbsent(part, ignored -> new LinkedHashMap<>())
                    .put(image.get(key).asLong(), row) == null, "套装色码对应不唯一");
        }
        // 未变化的对照也要随整组保存，不能让单个组成的更新移除其他组成。
        Map<Long, Map<Long, ProductSetSkuUpdateDTO>> changes = new LinkedHashMap<>();
        Set<Long> changedSkus = new HashSet<>();
        Set<Change> consumed = new HashSet<>();
        for (Long partId : affected) {
            var part = parts.get(partId);
            var childColors = index(super.baseMapper.readColors(part.getChildItemId(), false, scope()), ProductItemColorEntity::getId);
            var childSizes = index(super.baseMapper.readSizes(part.getChildItemId(), false, scope()), ProductItemSizeEntity::getId);
            for (var sku : skus) {
                if (!itemId.equals(sku.getItemId()) || StringUtils.isNotEmpty(sku.getSubItemCode())) continue;
                var color = colors.getOrDefault(partId, Map.of()).get(sku.getItemColorId());
                var size = sizes.getOrDefault(partId, Map.of()).get(sku.getItemSizeId());
                if (color == null && size == null) continue;
                var links = changes.computeIfAbsent(sku.getId(), id -> index(BeanUtil.copyList(
                        super.baseMapper.readMappings(id, false, scope()), ProductSetSkuUpdateDTO.class),
                        ProductSetSkuUpdateDTO::getPartId));
                var link = links.get(partId);
                var old = link == null ? null : ownedSku(skus, part.getChildItemId(), link.getChildSkuId());
                boolean verify = old != null && (color == null || "SNAPSHOT".equals(color.getOperation()))
                        && (size == null || "SNAPSHOT".equals(size.getOperation()));
                check(verify || sku.getDisabledFlag(), "请先停用当前套装规格");
                if (!verify) changedSkus.add(sku.getId());
                // 前值必须与当前实际子规格吻合；新增一对映射时必须同时知道色和码。
                if (color != null) consumed.add(color);
                if (size != null) consumed.add(size);
                Long colorId = mappedDimension(color, old == null ? null : old.getItemColorId(), "color",
                        childColors, ProductItemColorEntity::getCode, ProductItemColorEntity::getName);
                Long sizeId = mappedDimension(size, old == null ? null : old.getItemSizeId(), "size",
                        childSizes, ProductItemSizeEntity::getCode, ProductItemSizeEntity::getName);
                if (colorId == null || sizeId == null) {
                    check(old != null, "缺少套装颜色或尺码对照");
                    links.remove(partId);
                    continue;
                }
                // 来源没有品牌维度。多品牌或子款号产生歧义时不能任取一条。
                var candidates = skus.stream().filter(s -> part.getChildItemId().equals(s.getItemId())
                        && colorId.equals(s.getItemColorId()) && sizeId.equals(s.getItemSizeId())).toList();
                check(candidates.size() == 1, "套装色码未对应唯一子规格");
                Long childId = candidates.get(0).getId();
                if (verify) {
                    check(old.getId().equals(childId), "套装存量子规格不符");
                    continue;
                }
                verifyLink(item, part, items, skus, childId);
                if (link == null) {
                    link = new ProductSetSkuUpdateDTO();
                    link.setPartId(partId);
                    links.put(partId, link);
                }
                link.setChildSkuId(childId);
            }
        }
        check(consumed.size() == rows.size(), "套装色码缺少对应的主款规格");
        RequestUtil.verifyCurrentSession();
        // 复用页面的唯一键恢复、版本和动态列维护，一笔变更只推进一次主档版本。
        boolean changed = false;
        for (var entry : changes.entrySet()) {
            if (!changedSkus.contains(entry.getKey())) continue;
            changed |= syncMappings(ownedSku(skus, itemId, entry.getKey()), List.copyOf(entry.getValue().values()));
        }
        if (changed) touch(item);
    }

    /** 按子款内唯一编码及名称核对原值和目标；移除一维表示移除该维度覆盖的规格关系。 */
    private static <T> Long mappedDimension(Change row, Long original, String field, Map<Long, T> details,
                                             Function<T, String> code, Function<T, String> name) {
        if (row == null) return original;
        boolean verify = "SNAPSHOT".equals(row.getOperation()) && original != null;
        check(verify || row.getBefore().isEmpty() == (original == null), "套装色码原对应已变化");
        // 修改前、后均须落在当前组成的同一个子款内。
        Long result = null;
        for (Map<String, JsonNode> image : List.of(row.getBefore(), row.getAfter())) {
            if (image.isEmpty()) continue;
            var key = image.get(field + "_code");
            var label = image.get(field + "_name");
            check(key != null && key.isTextual() && !key.asText().isBlank(), "套装子款色码缺少编码");
            var matches = details.entrySet().stream().filter(e -> key.asText().equals(code.apply(e.getValue()))
                    && (label == null || label.isNull() || label.asText().equals(name.apply(e.getValue())))).toList();
            check(matches.size() == 1, "套装子款色码无法唯一确定");
            result = matches.get(0).getKey();
            if (verify || image == row.getBefore()) check(result.equals(original), "套装子款原色码已变化");
        }
        return row.getAfter().isEmpty() ? null : result;
    }

    /** 执行流程：按字段过滤允许读取的分类 -> 只返回键、名称、主键和停用标志。 */
    @Override
    public List<ProductOptionVO> options() {
        Map<String, String> visible = new HashMap<>();
        DICTIONARIES.forEach((field, code) -> {
            if (fields.canView(ITEM, field)) {
                visible.put(code, field);
            }
        });
        if (visible.isEmpty()) {
            return List.of();
        }
        return super.baseMapper.optionRows(visible.keySet()).stream()
                .map(row -> new ProductOptionVO(visible.get(row.getDictCode()), row.getId().toString(),
                        row.getDataValue(), row.getDataLabel(),
                        !Boolean.FALSE.equals(row.getDictDisabledFlag()) || !Boolean.FALSE.equals(row.getDisabledFlag())))
                .toList();
    }

    /** 执行流程：校验草稿操作、行与字段 -> 锁定有效分类 -> 复用字典服务写入并返回本次新增项。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ProductOptionVO addOption(ProductOptionAddDTO input) {
        requireAction("option:add");
        String code = DICTIONARIES.get(input.getField());
        check(code != null, "不支持的款号字典分类");
        fields.requireEdit(ITEM, input.getField());
        Long id = input.getItemId();
        Long owner = input.getOwnerSetId();
        if (id == null) {
            requireAction("add");
            check(owner == null, "新建草稿不接受所属套装");
        } else {
            requireAction("query");
            requireAction("update");
            target(visible(owner == null ? List.of(id) : List.of(id, owner)), id, owner);
        }
        // 分类由服务端固定映射，调用方不能传入其他字典主键或管理字段。
        DictEntity dict = dictService.lambdaQuery().eq(DictEntity::getDictCode, code)
                .eq(DictEntity::getDisabledFlag, false).eq(DictEntity::getDeleted, 0).last("FOR UPDATE").one();
        check(dict != null, "该字典不存在或已停用，请联系字典管理员");
        DictDataAddDTO option = new DictDataAddDTO();
        option.setDictId(dict.getId());
        option.setDataValue(input.getDataValue().strip());
        option.setDataLabel(input.getDataLabel().strip());
        option.setSortOrder(0);
        try {
            String optionId = dictService.addDictData(option);
            return new ProductOptionVO(input.getField(), optionId, option.getDataValue(), option.getDataLabel(), false);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "该分类已有相同的键，请刷新选项后选择");
        }
    }

    /** 执行流程：整批事务复核会话和引用，复用建档持久化步骤。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveImported(java.util.List<ProductItemAddDTO> rows) {
        for (var input : rows) {
            auditedItems.getObject().create(input);
        }
    }
    /** 回拷同款已审样单的用料，和普通新增共用分码、损耗上限和自动确认规则。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "回拷样单用料")
    public void copySampleMaterials(ProductSampleMaterialDTO input) {
        StpAdminUtil.checkPermission("product:item:importSample");
        StpAdminUtil.checkPermission("product:item:update");
        StpAdminUtil.checkPermission("product:item:query");
        StpAdminUtil.checkPermission("sample:order:query");
        requireView(ITEM, "materials");
        fields.requireEdit(ITEM, "materials");
        boolean convert = Boolean.TRUE.equals(input.getDesignToItem());
        check(convert || !Boolean.TRUE.equals(input.getGenerateSkus()), "回拷时只有勾选转正式款才能同时补规格");
        if (convert) {
            // 回拷和转正分别授权，不能以用料修改权代替转款或规格操作权。
            requireAction("formalize");
            RequestUtil.requireOpenRoute("PUT /openapi/product/item/formalizations");
            requireView(ITEM, "approvedFlag");
            if (Boolean.TRUE.equals(input.getGenerateSkus())) requireAction("generate");
        }
        // 与样单编辑、转产保持同一顺序。来源或目标已变更时不修改任何资料。
        materials.lockSampleSource(input);
        var item = lock(input.getId(), input.getVersion(), null, null).get(input.getId());
        ProductItemService.requireFormalEdit(item.getDesignFlag());
        check(!item.getDisabledFlag(), "已停用款号不可回拷用料");
        verifyMaterialChanges(item);
        if (convert) requireStageChange(item, false);
        var defaults = new ArrayList<ProductItemMaterialEntity>();
        boolean changed = materials.copySample(input, defaults);
        if (changed) {
            materials.verifyVariants(item.getId());
            if (!defaults.isEmpty()) itemTech.defaultConsumption(item.getId(), defaults);
        }
        if (convert) {
            // 只从锁定的同一款生成内部请求，拒绝代传新款号。转正负责统一更新版本，失败回滚整笔回拷。
            var row = new ProductBatchDTO.Row();
            row.setId(item.getId());
            row.setVersion(item.getVersion());
            var request = new ProductFormalizeDTO();
            request.setRows(List.of(row));
            request.setGenerateSkus(input.getGenerateSkus());
            applyFlowRow(row, request, ProductItemFlowEnum.FORMALIZE, false);
        } else if (changed) {
            touch(item);
        }
    }

    /**
     * 内建款每件用料受所属套装的生产占用及审核约束。
     * 执行流程：检查父子是否启用 -> 复核审核与送审锁 -> 复核套装生产占用。
     *
     * @param child 已核实组成归属的子款
     * @param owner 本次锁定的所属套装
     */
    private void verifyChildMaterials(ProductItemEntity child, ProductItemEntity owner) {
        // 父档在流转或已受生产冻结时不得借内建款入口改用量。
        check(!child.getDisabledFlag() && !owner.getDisabledFlag(), "请先启用套装和内建子款");
        verifyMaterialChanges(child);
        verifyMaterialChanges(owner);
        itemPolicy.checkMutable(owner.getId());
    }

    /**
     * 执行流程：按归属锁定、校验原版 -> 内建款核验父子状态，独立档案按原用料规则办理。
     *
     * @param input 款号、归属及前端版本
     * @return 通过范围和状态检查的款号
     */
    private ProductItemEntity lockMaterialTarget(ProductMaterialActionDTO input) {
        // 同时验证套装、子款的数据权限和组成关系，不能凭子款主键单独操作。
        var locked = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), null);
        // 用料行归属实际子款，不能使用套装主档的行号。
        var item = locked.get(input.getId());
        if (item.getOwnerSetId() != null) {
            verifyChildMaterials(item, locked.get(item.getOwnerSetId()));
        }
        return item;
    }

    /** 用料逐行独立审核，重复提交相同结果不推进主档版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id", operation = "变更款号用料行审核状态")
    public void reviewMaterial(ProductMaterialActionDTO input, boolean approve) {
        // 复核用料所属款号及可选的套装归属。
        var item = lockMaterialTarget(input);
        check(!item.getDisabledFlag(), "已停用款号不可变更用料审核状态");
        if (materials.review(input.getId(), input.getLineIds(), approve)) touch(item);
    }

    /** 同步用料状态同样复核版本、启停、行归属和锁定范围。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "接收用料状态")
    public void syncMaterialState(ProductMaterialActionDTO input, boolean review,
                                  ProductItemMaterialEntity before, ProductItemMaterialEntity after) {
        var item = lockMaterialTarget(input);
        check(!item.getDisabledFlag(), "已停用款号不可变更用料状态");
        materials.syncState(item.getId(), input.getLineIds().getFirst(), review, before, after);
        touch(item);
    }

    /**
     * 按技术附件正文的文件顺序关联版本，拒绝正文和有效绑定不一致的写入。
     *
     * @param id 已锁定的款号
     * @param tech 当前技术资料，旧空组可为空
     * @return 按 JSON 原顺序排列的有效绑定
     */
    private List<ProductItemAttachmentVO> attachmentRows(Long id, ProductItemTechEntity tech) {
        var bindings = index(super.baseMapper.readAttachments(id, scope()), row -> row.getFileId().toString());
        List<String> files = tech == null || tech.getAttachments() == null ? List.of() : tech.getAttachments();
        var ordered = new ArrayList<ProductItemAttachmentVO>();
        for (var file : files) {
            var row = bindings.remove(file);
            matched(row != null);
            ordered.add(row);
        }
        matched(bindings.isEmpty());
        return ordered;
    }

    /**
     * 单独行操作按原始关系验权。整组操作沿用原组权限，同步覆盖该组所有有效行。
     *
     * @param item 已锁定的主档
     * @param images 款图为真，技术附件为假
     * @param approve 是否审核
     * @param whole 是否来自整组操作
     * @param selected 行操作中显式选择的原关系及版本
     */
    private void changeFileReviews(ProductItemEntity item, boolean images, boolean approve, boolean whole,
                                   List<ProductItemFileReviewDTO.FileReviewRow> selected) {
        // 同一文件可用于图片和附件。只读取当前款号的目标组，不跨组回退查找。
        var stored = new ArrayList<ProductItemFileReviewDTO.FileReviewRow>();
        var approved = new HashSet<Long>();
        var id = item.getId();
        if (images) {
            for (var image : super.baseMapper.readImages(id, false, scope())) {
                stored.add(new ProductItemFileReviewDTO.FileReviewRow(image.getId(), image.getFileId(), image.getVersion()));
                if (Boolean.TRUE.equals(image.getApprovedFlag())) approved.add(image.getFileId());
            }
        } else {
            for (var link : attachmentRows(id, techDao.selectById(id))) {
                stored.add(new ProductItemFileReviewDTO.FileReviewRow(null, link.getFileId(), link.getVersion()));
                if (Boolean.TRUE.equals(link.getApprovedFlag())) approved.add(link.getFileId());
            }
        }
        // 兼容整组已审核但正文已空的历史记录，不能把空的行选择解释为整组操作。
        if (whole && stored.isEmpty()) {
            check(!approve, images ? "请先上传款图" : "请先上传技术附件");
            return;
        }
        var targets = whole ? stored : selected;
        var remaining = index(stored, ProductItemFileReviewDTO.FileReviewRow::getFileId);
        var fileIds = new HashSet<Long>();
        for (var target : targets) {
            var prior = remaining.remove(target.getFileId());
            check(prior != null && Objects.equals(prior.getImageId(), target.getImageId()),
                    "文件行重复或不属于当前款号和资料组");
            matched(Objects.equals(prior.getVersion(), target.getVersion())
                    && (whole || approved.contains(target.getFileId()) != approve));
            fileIds.add(target.getFileId());
        }
        // 撤审不依赖原件仍可下载，以便解除失效文件上的锁。
        if (approve) verifyFiles(fileIds);
        RequestUtil.verifyCurrentSession();
        Long actor = RequestUtil.getRequestUserId();
        check(actor != null && actor > 0L, "请核对当前操作人员");
        matched(super.baseMapper.changeFileReviews(item, images, targets, approve, whole, actor, DateUtil.now(), scope())
                == targets.size());
    }

    /** 资料行审核与普通编辑、主档强改、整组审核分别授权，同一批次共享一个主档版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id",
            operation = "变更款图或技术附件行审核状态")
    public void reviewFileRows(ProductItemFileReviewDTO input, String group, boolean approve) {
        boolean images = "images".equals(group);
        check(images || "attachments".equals(group), "不支持的款号文件组");
        StpAdminUtil.checkPermission("product:item:query");
        StpAdminUtil.checkPermission("product:item:" + group + (approve ? "RowApprove" : "RowRevoke"));
        requireView(ITEM, group, group + "ApprovedFlag");
        requireView(images ? "productItemImage" : "productItemAttachment", "approvedFlag");
        // 内建款必须有权查看所属套装和有效组成，独立款不可伪造套装归属。
        var item = lock(input.getId(), input.getVersion(), input.getOwnerSetId(), null).get(input.getId());
        check(!item.getDisabledFlag(), "已停用款号不可变更资料审核状态");
        check(Boolean.FALSE.equals(images ? item.getImagesApprovedFlag() : item.getAttachmentsApprovedFlag()),
                "整组已审核，请先撤审整组");
        changeFileReviews(item, images, approve, false, input.getRows());
        touch(item);
    }

    /** 按组复核来源与操作，不把独立子款作为套装附属资料写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id", operation = "变更款号资料审核状态")
    public void reviewGroup(ProductItemActionDTO input, String group, boolean approve) {
        boolean technical = "measurements".equals(group) || "crafts".equals(group);
        check(technical || Set.of("parts", "images", "attachments").contains(group), "不支持的款号资料组");
        StpAdminUtil.checkPermission("product:item:query");
        StpAdminUtil.checkPermission("product:item:" + group + (approve ? "Approve" : "Revoke"));
        requireView(ITEM, group, group + "ApprovedFlag");
        if (technical) {
            // 技术组审批人只需查看正文及状态。共用动作 DTO 不接受规格、价格或明细变更。
            var submitted = RequestUtil.getSubmittedProperties(input);
            check((submitted == null || Set.of("id", "version", "ownerSetId").containsAll(submitted))
                    && input.getSkuId() == null && input.getDisabledFlag() == null && input.getPriceApprovedFlag() == null
                    && input.getRowExtensions() == null && input.getBarcodes() == null && input.getItemBrandIds() == null
                    && input.getSkuCombinations() == null && input.getPriceTargets() == null && input.getMappings() == null,
                    "审核操作只接受款号、版本和内建款所属套装");
        } else {
            fields.requireEdit(ITEM, group);
        }
        // 套装与其现有子款统一按主键加锁，避免逐个追加锁时倒序，也防止子款在审核期间转到不可见阶段。
        var locked = lock(input.getId(), input.getVersion(), input.getOwnerSetId(),
                "parts".equals(group) ? List.of() : null);
        RequestUtil.verifyCurrentSession();
        var item = locked.get(input.getId());
        check(!item.getDisabledFlag(), "已停用款号不可变更资料审核状态");
        var patch = new ProductItemEntity();
        var id = item.getId();
        switch (group) {
            case "measurements", "crafts" -> {
                // 使用锁定的主档版本。撤审时即使历史正文缺失，也允许解除旧锁。
                boolean measurements = "measurements".equals(group);
                var state = measurements ? item.getMeasurementsApprovedFlag() : item.getCraftsApprovedFlag();
                check(Boolean.valueOf(!approve).equals(state), "审核状态已变化，请刷新后重试");
                if (approve) {
                    var tech = techDao.selectById(id);
                    var rows = tech == null ? null : measurements ? tech.getMeasurements() : tech.getCrafts();
                    check(rows != null && !rows.isEmpty(), measurements ? "请先保存尺寸表" : "请先保存工艺说明");
                }
                if (measurements) patch.setMeasurementsApprovedFlag(approve);
                else patch.setCraftsApprovedFlag(approve);
            }
            case "parts" -> {
                if (Objects.equals(item.getPartsApprovedFlag(), approve)) return;
                var parts = super.baseMapper.readParts(id, false, scope());
                // 旧数据可能已无有效明细。撤审仍检查套装身份及尚存的每个子款。
                check(Boolean.TRUE.equals(item.getSetFlag()) && (!approve || !parts.isEmpty()), "请先维护套装组成");
                for (var part : parts) {
                    var child = locked.get(part.getChildItemId());
                    check(child != null && !child.getSetFlag() && (!approve || !child.getDisabledFlag())
                            && (child.getOwnerSetId() == null || id.equals(child.getOwnerSetId())), "子款不可用或无权访问");
                }
                patch.setPartsApprovedFlag(approve);
            }
            case "images" -> {
                if (Objects.equals(item.getImagesApprovedFlag(), approve)) return;
                changeFileReviews(item, true, approve, true, List.of());
                patch.setImagesApprovedFlag(approve);
            }
            case "attachments" -> {
                if (Objects.equals(item.getAttachmentsApprovedFlag(), approve)) return;
                changeFileReviews(item, false, approve, true, List.of());
                patch.setAttachmentsApprovedFlag(approve);
            }
        }
        persist(item, patch, Wrappers.lambdaUpdate(ProductItemEntity.class));
    }

    /** 主档乐观锁与变更日志覆盖整批面辅料确认。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id", operation = "确认款号用料")
    public void confirmMaterial(ProductMaterialActionDTO input) {
        changeConfirmation(input, true);
    }

    /** 反确认单独授权和记录，不能从普通编辑入口撤销。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].ownerSetId ?: #args[0].id", operation = "反确认款号用料")
    public void unconfirmMaterial(ProductMaterialActionDTO input) {
        changeConfirmation(input, false);
    }

    /** 执行流程：锁定用料实际所属款 -> 核对启用状态 -> 变更确认标识，有变化才推进款号版本。 */
    private void changeConfirmation(ProductMaterialActionDTO input, boolean confirm) {
        // 复核用料所属款号及可选的套装归属。
        var item = lockMaterialTarget(input);
        check(!item.getDisabledFlag(), "已停用款号不可变更用料确认");
        if (materials.confirm(item.getId(), input.getLineIds(), confirm)) touch(item);
    }

    /** 使用原款号版本、状态和审计链，在档案合并事务中切换可变用料行。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "物料合并重定向款号用料")
    public void redirectMaterial(Long id, Integer version, Long previous, Long target, Integer targetVersion) {
        // 不能绕过款号的独立维护权限或把套装内部子款当成可独立维护的档案。
        fields.requireEdit(ITEM, "materials");
        var style = lock(id, version, null, null).get(id);
        ProductItemService.requireFormalEdit(style.getDesignFlag());
        check(!style.getDisabledFlag() && style.getOwnerSetId() == null, "不能重定向停用款号或内建子款的用料");
        verifyMaterialChanges(style);
        materials.redirectRows(id, previous, target, targetVersion);
        touch(style);
    }

    /** 在已授权的同步批次内按单款记录变更。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "更新款号面辅料快照")
    public void syncMaterial(Long id, Integer version, Long materialId, Integer sourceVersion, ProductMaterialVO.Snapshot snapshot) {
        fields.requireEdit(ITEM, "materials");
        var style = lock(id, version, null, null).get(id);
        ProductItemService.requireFormalEdit(style.getDesignFlag());
        check(!style.getDisabledFlag(), "已停用款号不可同步");
        verifyMaterialChanges(style);
        materials.refresh(id, materialId, sourceVersion, snapshot);
        touch(style);
    }

    /**
     * 普通资料变更必须先解除下单许可。
     * 执行流程：检查锁定行的许可 -> 依据查看权返回操作建议或通用提示。
     *
     * @param item 已按当前写范围锁定的款号
     */
    private void checkOrderEditable(ProductItemEntity item) {
        if (Boolean.TRUE.equals(item.getOrderAllowedFlag())) {
            // 无权查看下单许可的用户不能从错误文案读取具体状态。
            throw failure(UserErrorCode.PARAM_ERROR, fields.canView(ITEM, "orderAllowedFlag")
                    ? "款号已允许下单，请先取消下单" : "款号当前不可编辑");
        }
    }

    /** 来源同步、物料合并和样单回拷不能绕过款号的下单、送审和审核锁。 */
    private void verifyMaterialChanges(ProductItemEntity style) {
        checkOrderEditable(style);
        check(style.getQuoteCustomerId() == null, "请先撤回送审报价");
        check(!Boolean.TRUE.equals(style.getApprovedFlag()), "款号已审核，请先撤审");
    }
    /** 独立授权的子表只替换本次提交的分组。 */
    private <T extends ProductTechDTO.TechLine> boolean techValues(
            Long id, String group, List<T> input, List<T> existing) {
        if (input == null) return false;
        var keys = existing == null ? new java.util.HashSet<Long>() : existing.stream()
                .map(T::getId).collect(java.util.stream.Collectors.toSet());
        var prior = input.stream().map(T::getId).toList();
        for (var line : input) {
            if (line.getId() == null) line.setId(techIds.nextLongId());
            else check(keys.remove(line.getId()),"技术明细重复或不属于本款号");
        }
        boolean changed = pageDesign.saveRows(ITEM,id,group,input,prior,input.stream().map(T::getId).toList(),false);
        // 技术正文只留行键，动态值不得经 JSON 快照绕过字段权限。
        input.forEach(line -> line.setRowExtensions(null));
        return changed;
    }

    /** 表格按行键和顺序对应，浏览器省略小数末尾的零不算修改。 */
    private static boolean sameMeasurements(List<ProductTechDTO.Measurement> before, List<ProductTechDTO.Measurement> after) {
        if (before == null) return after.isEmpty();
        if (before.size() != after.size()) return false;
        Comparator<BigDecimal> numeric = Comparator.nullsFirst(BigDecimal::compareTo);
        for (int i = 0; i < before.size(); i++) {
            var old = before.get(i);
            var row = after.get(i);
            if (!Objects.equals(old.getId(), row.getId()) || !Objects.equals(old.getPosition(), row.getPosition())
                    || !Objects.equals(old.getSizeCode(), row.getSizeCode()) || !Objects.equals(old.getRemark(), row.getRemark())
                    || numeric.compare(old.getLength(), row.getLength()) != 0
                    || numeric.compare(old.getTolerance(), row.getTolerance()) != 0) return false;
        }
        return true;
    }

    /** 主档与强改共用同一把子组锁。旧组状态不可见时只允许省略或原样回传。 */
    private void checkTechnicalEdit(ProductItemEntity previous, String group) {
        if (previous == null) return;
        requireView(ITEM, group, group + "ApprovedFlag");
        boolean measurements = "measurements".equals(group);
        var state = measurements ? previous.getMeasurementsApprovedFlag() : previous.getCraftsApprovedFlag();
        check(Boolean.FALSE.equals(state), measurements ? "尺寸表已审核，请先撤审" : "工艺说明已审核，请先撤审");
    }

    /** 仅合并本次提交的技术组，动态列变更和固定列变更均须通过所属组审核校验。 */
    private boolean syncTech(Long id, ProductItemUpdateDTO form, ProductItemEntity previous) {
        if (form.getMeasurements() == null && form.getCrafts() == null && form.getOperations() == null
                && form.getAttachments() == null && form.getSizes() == null) return false;
        var old = techDao.selectById(id);
        var next = old == null ? new ProductItemTechEntity() : BeanUtil.copy(old, ProductItemTechEntity.class);
        next.setId(id);
        // 实际写入的动态值由当前事务托管，任一分组不允许修改时随主档整体回滚。
        boolean measurementValues = techValues(id, "measurements", form.getMeasurements(), next.getMeasurements());
        boolean craftValues = techValues(id, "crafts", form.getCrafts(), next.getCrafts());
        boolean measurements = form.getMeasurements() != null && !sameMeasurements(next.getMeasurements(), form.getMeasurements());
        boolean crafts = form.getCrafts() != null && !(next.getCrafts() == null && form.getCrafts().isEmpty())
                && !Objects.equals(form.getCrafts(), next.getCrafts());
        if (measurementValues || measurements) checkTechnicalEdit(previous, "measurements");
        if (craftValues || crafts) checkTechnicalEdit(previous, "crafts");
        boolean changed = measurementValues || craftValues;
        changed |= techValues(id,"operations",form.getOperations(),next.getOperations());
        if (measurements) {
            fields.requireEdit(ITEM, "measurements");
            // 已有部位移除或更名之前，核对本款所有客户尺寸引用。
            if (old != null && old.getMeasurements() != null && !old.getMeasurements().isEmpty()) {
                // 新增款号和首次建立尺寸表时没有旧部位，无需反查。
                itemTech.checkCustomerPositions(id, form.getMeasurements());
            }
            next.setMeasurements(form.getMeasurements());
            changed = true;
        }
        if (crafts) {
            fields.requireEdit(ITEM, "crafts");
            next.setCrafts(form.getCrafts());
            changed = true;
        }
        if (form.getOperations() != null && !Objects.equals(form.getOperations(), next.getOperations())) {
            fields.requireEdit(ITEM, "operations");
            next.setOperations(form.getOperations());
            changed = true;
        }
        boolean changedFiles = form.getAttachments() != null && !Objects.equals(form.getAttachments(), next.getAttachments());
        if (changedFiles) {
            check(previous == null || !Boolean.TRUE.equals(previous.getAttachmentsApprovedFlag()), "技术附件已审核，请先撤审");
            fields.requireEdit(ITEM, "attachments");
            requireView(ITEM, "attachments");
            next.setAttachments(form.getAttachments());
            changed = true;
        }
        if (next.getMeasurements() != null && !next.getMeasurements().isEmpty()) {
            var sizes = super.baseMapper.readSizes(id, false, scope()).stream().map(v -> v.getCode()).toList();
            var seen = new java.util.HashSet<String>();
            for (var row : next.getMeasurements()) {
                check(StringUtils.isBlank(row.getSizeCode()) || sizes.contains(row.getSizeCode()), "尺寸表引用了不存在的款码");
                check(seen.add(row.getPosition().strip() + "/" + StringUtils.defaultString(row.getSizeCode())), "同一部位与款码的尺寸重复");
            }
        }
        if (!changed) return false;
        if (changedFiles) {
            var ids = new LinkedHashSet<Long>();
            for (var file : form.getAttachments()) {
                check(file.matches("[1-9][0-9]{0,18}"), "技术附件编号无效");
                try { check(ids.add(Long.valueOf(file)), "技术附件重复"); }
                catch (NumberFormatException e) { throw failure(UserErrorCode.PARAM_ERROR, "技术附件编号无效"); }
            }
            // 只变更新增和移除的关系，已审附件不能被整体软删后重新绑定成未审。
            var links = attachmentRows(id, old);
            var before = links.stream().map(ProductItemAttachmentVO::getFileId).toList();
            var locked = links.stream().filter(row -> Boolean.TRUE.equals(row.getApprovedFlag()))
                    .map(ProductItemAttachmentVO::getFileId).collect(Collectors.toSet());
            verifyFileOrder(before, List.copyOf(ids), locked);
            var additions = ids.stream().filter(file -> !before.contains(file)).toList();
            var removed = before.stream().filter(file -> !ids.contains(file)).toList();
            verifyNewFiles(additions, false);
            if (!removed.isEmpty()) matched(super.baseMapper.retireAttachments(id, removed, scope()) == removed.size());
            if (!additions.isEmpty()) matched(super.baseMapper.bindAttachments(id, additions) >= additions.size());
        }
        check((old == null ? techDao.insert(next) : techDao.updateById(next)) == 1, "技术资料保存失败");
        return true;
    }
    /** 按主键有序执行普通编辑，保留逐款版本检查、变更审计和整批回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateVolumes(ProductVolumeDTO input) {
        requireView(ITEM, "volume");
        fields.requireEdit(ITEM, "volume");
        var rows = index(input.getRows(), ProductVolumeDTO.Row::getId);
        for (var row : new java.util.TreeMap<>(rows).values()) {
            var patch = new ProductItemUpdateDTO();
            patch.setId(row.getId());
            patch.setVersion(row.getVersion());
            patch.setVolume(row.getVolume());
            RequestUtil.recordSubmittedProperties(patch, Set.of("volume"));
            auditedItems.getObject().update(patch);
        }
    }

    /** 按主键有序处理，任一版本过期整批回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void batch(ProductBatchDTO input, boolean pictures) {
        if (!pictures) {
            fields.requireEdit(ITEM, "categoryId");
            check(input.getCategoryId() != null, "请选择目标分类");
        }
        var groups = input.getRows().stream().collect(java.util.stream.Collectors.groupingBy(
                ProductBatchDTO.Row::getId, java.util.TreeMap::new, java.util.stream.Collectors.toList()));
        groups.forEach((id, rows) -> {
            var patch = new ProductItemUpdateDTO();
            patch.setId(id);
            patch.setVersion(rows.get(0).getVersion());
            var keys = new java.util.HashSet<String>();
            if (!pictures) {
                check(rows.size() == 1, "不允许选择重复款号");
                patch.setCategoryId(input.getCategoryId());
                keys.add("categoryId");
            } else {
                var detail = queryDetail(id, null);
                var seen = new java.util.HashSet<String>();
                var ids = rows.stream().filter(r -> !Integer.valueOf(5).equals(r.getImageType()))
                        .map(ProductBatchDTO.Row::getFileId).filter(Objects::nonNull).distinct().toList();
                if (!ids.isEmpty()) StpAdminUtil.checkPermission("product:item:pictures");
                // 批量与普通上传共用 syncImages / syncColors 按新增引用校验权限和文件格式。
                for (var row : rows) {
                    check(row.getVersion().equals(detail.getVersion()) && row.getFileId() != null, "款号版本或图片无效");
                    if (Integer.valueOf(5).equals(row.getImageType())) {
                        StpAdminUtil.checkPermission("product:item:importAttachments");
                        requireView(ITEM, "attachments");
                        fields.requireEdit(ITEM, "attachments");
                        check(StringUtils.isBlank(row.getColorCode()), "技术附件不可指定款色");
                        if (keys.add("attachments")) patch.setAttachments(new ArrayList<>(
                                detail.getAttachments() == null ? List.of() : detail.getAttachments()));
                        check(patch.getAttachments().size() < 20, "每款最多上传 20 个技术附件");
                        patch.getAttachments().add(row.getFileId().toString());
                        continue;
                    }
                    check(!Integer.valueOf(4).equals(row.getImageType()), "请指定有效的图片用途");
                    if (StringUtils.isNotBlank(row.getColorCode())) {
                        fields.requireEdit(ITEM, "colors");
                        check(detail.getColors() != null && seen.add("color/" + row.getColorCode()), "款色重复或无法查看");
                        if (keys.add("colors")) patch.setColors(BeanUtil.copyList(detail.getColors(), ProductItemColorUpdateDTO.class));
                        var color = patch.getColors().stream().filter(c -> c.getCode().equals(row.getColorCode())).findFirst()
                                .orElseThrow(() -> failure(UserErrorCode.PARAM_ERROR, "选择的款色不存在"));
                        color.setImageFileId(row.getFileId());
                    } else {
                        fields.requireEdit(ITEM, "images");
                        check(detail.getImages() != null && row.getImageType() != null, "无法查看图片或用途未指定");
                        if (keys.add("images")) patch.setImages(new java.util.ArrayList<>(BeanUtil.copyList(detail.getImages(), ProductItemImageUpdateDTO.class)));
                        if (row.getImageType() != 3) {
                            check(seen.add("image/" + row.getImageType()), "同一款正背面各限一张");
                            patch.getImages().removeIf(img -> row.getImageType().equals(img.getImageType()));
                        }
                        var img = new ProductItemImageUpdateDTO();
                        img.setImageType(row.getImageType());
                        img.setFileId(row.getFileId());
                        img.setSortOrder(patch.getImages().size() + 1);
                        patch.getImages().add(img);
                    }
                }
            }
            RequestUtil.recordSubmittedProperties(patch, keys);
            auditedItems.getObject().update(patch);
        });
    }

    /** 全部结果与当前列表共用筛选及数据范围，明细按授权加载。 */
    @Override
    @Transactional(readOnly = true)
    public List<ProductItemVO> exportDetails(ProductItemQueryDTO query) {
        checkOrderFilters(query);
        if (query.getHasVolume() != null) requireView(ITEM, "volume");
        // 与分页保持相同的精确条码筛选权限。
        if (StringUtils.isNotEmpty(query.getBarcode())) {
            requireView(ITEM, "skus");
            requireView(BARCODE, "barcode");
            check(StpAdminUtil.hasPermission("product:barcode:query"), "缺少条码查询权限");
        }
        if (query.getFactoryId() != null && !canReadFactories()) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 导出按客户筛选与列表共用同一客户查询门禁
        if (query.getCustomerId() != null && !canReadCustomers()) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少客户档案查询或款号客户查看权限");
        }
        query.setSortItemList(null);
        // 导出直接构造分页对象，须显式执行与列表相同的表头校验。
        PageUtil.validateHeaders(query);
        var result = new java.util.ArrayList<ProductItemVO>();
        var page = new Page<ProductItemVO>(1, 200, false);
        while (true) {
            var batch = super.baseMapper.queryPage(page, query, resolver.read(DataScopeTypeEnum.PRODUCT_ITEM), pageDesign.filters(ITEM,query.getExtensionFilter()));
            for (var row : batch) result.add(queryDetail(row.getId(), null));
            if (batch.size() < page.getSize()) return result;
            page.setCurrent(page.getCurrent() + 1);
        }
    }

    /** 步骤一 -> 列表和无权回显的详情不传人员关联主键，避免空标签展示主键。 */
    private void clearStaffIds(ProductItemVO row) {
        row.setTechnologistId(null);
        row.setMarkerMakerId(null);
        row.setPatternMakerId(null);
        row.setDraftsmanId(null);
    }

    /** 步骤一 -> 收集可读关联 -> 步骤二 -> 按员工范围取姓名 -> 步骤三 -> 仅允许回填的控件保留内部值。 */
    private void fillStaff(ProductItemVO row) {
        // 收集本次详情引用的可见人员，不从候选列表推断或补全。
        Set<Long> ids = new LinkedHashSet<>();
        if (fields.canView(ITEM, "technologistId")) ids.add(row.getTechnologistId());
        if (fields.canView(ITEM, "markerMakerId")) ids.add(row.getMarkerMakerId());
        if (fields.canView(ITEM, "patternMakerId")) ids.add(row.getPatternMakerId());
        if (fields.canView(ITEM, "draftsmanId")) ids.add(row.getDraftsmanId());
        ids.remove(null);
        if (ids.isEmpty()) {
            clearStaffIds(row);
            return;
        }
        // 普通人员关系同时受姓名授权与员工数据范围约束。
        var names = auditUsers.visibleNames(ids);
        // 闭合详情的只读路径，编辑仅保留有权操作的关联。
        var actor = RequestUtil.getRequestUser();
        boolean admin = actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag());
        if (fields.canView(ITEM, "technologistId") && row.getTechnologistId() != null) {
            row.setTechnologistName(names.get(row.getTechnologistId()));
        }
        if (!admin && (row.getTechnologistName() == null || !fields.canEdit(ITEM, "technologistId"))) row.setTechnologistId(null);
        if (fields.canView(ITEM, "markerMakerId") && row.getMarkerMakerId() != null) {
            row.setMarkerMakerName(names.get(row.getMarkerMakerId()));
        }
        if (!admin && (row.getMarkerMakerName() == null || !fields.canEdit(ITEM, "markerMakerId"))) row.setMarkerMakerId(null);
        if (fields.canView(ITEM, "patternMakerId") && row.getPatternMakerId() != null) {
            row.setPatternMakerName(names.get(row.getPatternMakerId()));
        }
        if (!admin && (row.getPatternMakerName() == null || !fields.canEdit(ITEM, "patternMakerId"))) row.setPatternMakerId(null);
        if (fields.canView(ITEM, "draftsmanId") && row.getDraftsmanId() != null) {
            row.setDraftsmanName(names.get(row.getDraftsmanId()));
        }
        if (!admin && (row.getDraftsmanName() == null || !fields.canEdit(ITEM, "draftsmanId"))) row.setDraftsmanId(null);
    }

    /** 以加工厂为关系唯一键，整组替换。主档已按范围和版本加锁，未变更的停用工厂允许原样保留。 */
    private boolean syncFactories(Long itemId, List<ProductItemFactoryUpdateDTO> forms) {
        var previous = index(super.baseMapper.factoryHistory(itemId, scope()), ProductItemFactoryEntity::getFactoryId);
        var existingKeys = forms.stream().map(r -> previous.get(r.getFactoryId()))
                .map(r -> r == null || r.getDeleted() ? null : r.getFactoryId()).toList();
        boolean changed = false;
        var seen = new HashSet<Long>();
        for (var form : forms.stream().sorted(Comparator.comparing(ProductItemFactoryUpdateDTO::getFactoryId)).toList()) {
            Long id = form.getFactoryId();
            check(seen.add(id), "指定加工厂不能重复");
            var row = previous.remove(id);
            String code = StringUtils.stripToNull(form.getFactoryItemCode());
            if (row != null && !row.getDeleted() && Objects.equals(row.getFactoryItemCode(), code)) continue;
            partnerArchives.referenceName(PartnerArchiveEnum.FACTORY, id);
            if (row == null) {
                row = new ProductItemFactoryEntity();
                row.setItemId(itemId);
                row.setFactoryId(id);
                row.setFactoryItemCode(code);
                matched(factoryDao.insert(row) == 1);
            } else {
                row.setFactoryItemCode(code);
                changeFactory(row, false);
            }
            changed = true;
        }
        for (var row : previous.values()) {
            if (!row.getDeleted()) {
                changeFactory(row, true);
                changed = true;
            }
        }
        changed |= pageDesign.saveRows(ITEM,itemId,"factories",forms,existingKeys, forms.stream().map(r -> r.getFactoryId()).toList(),false);
        return changed;
    }

    /** 使用当前会话审计并检查关系版本。 */
    private void changeFactory(ProductItemFactoryEntity row, boolean deleted) {
        row.setDeleted(deleted);
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        matched(super.baseMapper.changeFactory(row, scope()) == 1);
    }

    /** 查询、列表、详情与导出使用同一组权限。 */
    private boolean canReadFactories() {
        return fields.canView(ITEM, "factories") && partnerArchives.canReference(PartnerArchiveEnum.FACTORY);
    }

    /**
     * 判断当前登录用户是否具备客户档案查询操作权限（超级管理员直接放行）。
     *
     * <p>执行流程：步骤一 -> 读取当前请求用户判断是否为超管 ->
     * 步骤二 -> 非超管时核对合并权限列表是否包含客户查询权限码。</p>
     *
     * @return 是否具备客户档案查询操作权
     */
    private boolean hasCustomerQueryPermission() {
        // 读取当前会话用户，超级管理员免检菜单操作权
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            return true;
        }
        // 非超管核对当前会话的合并权限列表是否含 customer:archive:query
        var permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(CustomerStatusEnum.PERM_QUERY);
    }

    /**
     * 统一判断款号客户关系的读取与筛选门禁（同时校验款号客户字段查看权与客户查询操作权）。
     *
     * <p>执行流程：步骤一 -> 校验款号主档 customers 字段查看权 ->
     * 步骤二 -> 校验客户档案查询操作权。</p>
     *
     * @return 是否允许读取或按客户筛选款号客户关系
     */
    private boolean canReadCustomers() {
        return fields.canView(ITEM, "customers") && hasCustomerQueryPermission();
    }

    /**
     * 将款号客户关系实体组装为展示视图，并按客户编码与名称查看权批量回填跨模块档案信息。
     *
     * <p>执行流程：步骤一 -> 拷贝基础关系实体为展示模型 ->
     * 步骤二 -> 当列表非空且具备客户编码或名称任一查看权时，批量反查客户最小基础列 ->
     * 步骤三 -> 仅按各自查看权回填可见编码与名称并返回。</p>
     *
     * @param rows 已校验归属与范围的有效款号客户关系列表
     * @return 按跨资源字段权组装完成的展示视图列表
     */
    private List<ProductItemCustomerVO> assembleCustomerViews(List<ProductItemCustomerEntity> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        // 复制关系主键、业务列与版本到受控展示模型
        List<ProductItemCustomerVO> views = BeanUtil.copyList(rows, ProductItemCustomerVO.class);
        // 核对客户编码与名称的跨资源查看权，均无权时跳过跨模块反查
        boolean canViewCode = fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        boolean canViewName = fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
        if (!canViewCode && !canViewName) {
            return views;
        }
        // 收集去重后的客户主键集合执行单次批量反查
        Set<Long> customerIds = views.stream()
                .map(ProductItemCustomerVO::getCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (customerIds.isEmpty()) {
            return views;
        }
        // 通过客户服务只读接口获取最小基础列映射
        Map<Long, CustomerArchiveEntity> customerMap = customerArchives.queryBasicMapByIds(customerIds);
        for (ProductItemCustomerVO view : views) {
            // 仅命中有效客户且具备对应查看权时才填充编码或名称
            CustomerArchiveEntity customer = customerMap.get(view.getCustomerId());
            if (customer != null) {
                if (canViewCode) {
                    view.setCustomerCode(customer.getCode());
                }
                if (canViewName) {
                    view.setCustomerName(customer.getName());
                }
            }
        }
        return views;
    }

    /**
     * 以所属款号主键、旧版本与删除状态为条件软删或恢复款号客户关系，并同步归零主选标记与内存版本。
     *
     * <p>执行流程：步骤一 -> 填充当前操作人与业务时间 ->
     * 步骤二 -> 调用条件更新并校验影响行数为一 -> 步骤三 -> 同步递增内存版本并更新删除与主选状态。</p>
     *
     * @param row 已核对归属与版本的款号客户实体
     * @param deleted 目标逻辑删除状态（true 软删，false 恢复）
     */
    private void setCustomersDeleted(ProductItemCustomerEntity row, boolean deleted) {
        // 写入当前操作人与统一业务时区时间
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        // 限定款号归属、当前行版本与反向删除态执行条件更新，防并发覆盖
        matched(super.baseMapper.changeCustomersDeleted(row, deleted, scope()) == 1);
        // 与数据库保持内存版本及状态一致，供后续步骤继续校验版本
        row.setVersion(row.getVersion() + 1);
        row.setDeleted(deleted);
        row.setPrimaryFlag(false);
    }

    /**
     * 按行归属与乐观锁版本条件更新款号客户关系的业务列与主客户标记，无变化时跳过写入。
     *
     * <p>执行流程：步骤一 -> 比较目标三列与锁定原值是否一致，一致则直接返回 false ->
     * 步骤二 -> 构造带原行版本与审计信息的更新对象调用 updateCustomerRow 并核验影响行数为一 ->
     * 步骤三 -> 同步更新内存实体三列值并递增行版本。</p>
     *
     * @param old 已锁定且内存版本与库内一致的原行实体
     * @param nextCode 合并后的目标客户款号（可空）
     * @param nextName 合并后的目标客户款名（可空）
     * @param nextPrimary 合并后的目标主客户标记
     * @return 是否实际执行了数据库更新
     */
    private boolean persistCustomerRow(ProductItemCustomerEntity old, String nextCode, String nextName, boolean nextPrimary) {
        // 核对三列是否存在真实差异，无差异时不推进乐观锁版本
        boolean same = Objects.equals(old.getCustomerItemCode(), nextCode)
                && Objects.equals(old.getCustomerItemName(), nextName)
                && Objects.equals(Boolean.TRUE.equals(old.getPrimaryFlag()), nextPrimary);
        if (same) {
            return false;
        }
        // 构造限定原行主键、款号归属与当前版本的条件更新载体
        ProductItemCustomerEntity patch = new ProductItemCustomerEntity();
        patch.setId(old.getId());
        patch.setItemId(old.getItemId());
        patch.setVersion(old.getVersion());
        patch.setCustomerItemCode(nextCode);
        patch.setCustomerItemName(nextName);
        patch.setPrimaryFlag(nextPrimary);
        patch.setUpdateBy(RequestUtil.getRequestUserId());
        patch.setUpdateTime(DateUtil.now());
        // 条件更新必须命中唯一原行，并发修改导致版本漂移时回滚
        matched(super.baseMapper.updateCustomerRow(patch, scope()) == 1);
        // 同步刷新内存中的列值与最新行版本，供后续步骤安全衔接
        old.setCustomerItemCode(nextCode);
        old.setCustomerItemName(nextName);
        old.setPrimaryFlag(nextPrimary);
        old.setVersion(old.getVersion() + 1);
        return true;
    }

    /**
     * 同步款号主客户与分客户款号关系：执行客户查询与逐列字段权合并，并按四步法零冲突写入 {@code uk_primary_item}。
     *
     * <p>执行流程：步骤一 -> 校验客户查询操作权与父字段 productItem.customers 修改权 ->
     * 步骤二 -> 读取已锁款号下的有效与历史软删客户关系 ->
     * 步骤三 -> 逐行校验行归属、行版本、禁止已有行原地改配 customerId 及 submittedFields 中各列修改权，基于锁定原值合并并校验客户唯一与唯一主客户 ->
     * 步骤四 -> 若目标客户非空则按升序锁定客户档案并校验新增绑定处于启用态（编辑保留已有停用客户放行） ->
     * 步骤五 -> 按四步法写入（降旧主 -> 软删移除行 -> 恢复历史行与以 primary_flag=0 插入新增行 -> 统一提升目标主行）并返回是否有变更。</p>
     *
     * @param item 已锁定的当前所属款号主档
     * @param forms 本次提交的款号客户关系整组请求（非空，空列表表示清空）
     * @return 是否存在实际数据库变更
     */
    private boolean syncCustomers(ProductItemEntity item, List<ProductItemCustomerUpdateDTO> forms) {
        // 任何新增、修改或清空客户关联均统一校验客户查询权与父字段修改权
        if (!hasCustomerQueryPermission()) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少客户档案查询权限");
        }
        fields.requireEdit(ITEM, "customers");
        // 以本次已锁定主档限定范围读取全部有效及历史软删客户关系
        Long owner = item.getId();
        ResolvedDataScope range = scope();
        List<ProductItemCustomerEntity> existing = super.baseMapper.readCustomers(owner, false, range);
        List<ProductItemCustomerEntity> deletedHistory = super.baseMapper.readCustomers(owner, true, range);
        // activeById 随已有行匹配逐条移出，余下集合即为待软删行
        Map<Long, ProductItemCustomerEntity> activeById = index(existing, ProductItemCustomerEntity::getId);
        // 保留初始有效行索引，用于定位原行与识别已有有效绑定客户
        Map<Long, ProductItemCustomerEntity> activeOriginById = index(existing, ProductItemCustomerEntity::getId);
        Map<Long, ProductItemCustomerEntity> activeByCustomerId = index(existing, ProductItemCustomerEntity::getCustomerId);
        Set<Long> existingActiveCustomerIds = Set.copyOf(activeByCustomerId.keySet());
        // 历史软删行仍占用 uk_item_customer 唯一键，重选时走恢复语义
        Map<Long, ProductItemCustomerEntity> historyByCustomerId = index(deletedHistory, ProductItemCustomerEntity::getCustomerId);
        // 预先解析子资源 productItemCustomer 四项受控列的修改权
        boolean canEditCustomerId = fields.canEdit(ITEM_CUSTOMER, "customerId");
        boolean canEditItemCode = fields.canEdit(ITEM_CUSTOMER, "customerItemCode");
        boolean canEditItemName = fields.canEdit(ITEM_CUSTOMER, "customerItemName");
        boolean canEditPrimary = fields.canEdit(ITEM_CUSTOMER, "primaryFlag");
        // 按锁定原值与行内 submittedFields 逐行合并，先完成全部校验再落库
        List<ProductItemCustomerEntity> requested = new ArrayList<>(forms.size());
        Map<Long, ProductItemCustomerEntity> requestedById = new LinkedHashMap<>();
        Set<Long> uniqueCustomerIds = new LinkedHashSet<>();
        for (ProductItemCustomerUpdateDTO form : forms) {
            Set<String> submitted = form.getSubmittedFields();
            ProductItemCustomerEntity row = new ProductItemCustomerEntity();
            row.setItemId(owner);
            if (form.getId() != null) {
                // 已有行须归属当前款号且不可重复提交，行版本缺失或过期均按版本冲突拒绝
                ProductItemCustomerEntity old = activeById.remove(form.getId());
                check(old != null, "款号客户行不属于当前档案或已重复提交");
                matched(form.getVersion() != null && form.getVersion().equals(old.getVersion()));
                // 已有关系行禁止原地改配 customerId，更换客户须按删除原行与新增或恢复目标行处理
                if (submitted.contains("customerId")) {
                    check(form.getCustomerId() != null && form.getCustomerId().equals(old.getCustomerId()),
                            "不能原地改配款号客户关系，请移除后重新添加");
                }
                row.setId(old.getId());
                row.setVersion(old.getVersion());
                row.setCustomerId(old.getCustomerId());
                // 未提交或无修改权的列保留锁定原值，显式 null 且有权时清空可空列
                row.setCustomerItemCode(submitted.contains("customerItemCode") && canEditItemCode
                        ? trim(form.getCustomerItemCode()) : old.getCustomerItemCode());
                row.setCustomerItemName(submitted.contains("customerItemName") && canEditItemName
                        ? trim(form.getCustomerItemName()) : old.getCustomerItemName());
                row.setPrimaryFlag(submitted.contains("primaryFlag") && canEditPrimary
                        ? Boolean.TRUE.equals(form.getPrimaryFlag()) : Boolean.TRUE.equals(old.getPrimaryFlag()));
                requestedById.put(row.getId(), row);
            } else {
                // 新增或重选历史行须具备 customerId 修改权并明确提供客户主键
                if (!canEditCustomerId) {
                    throw failure(UserErrorCode.NO_PERMISSION, "缺少款号客户关联字段修改权限");
                }
                check(submitted.contains("customerId") && form.getCustomerId() != null, "请选择关联客户");
                // 若命中历史软删行或待删同客户原行，以原行作为无权列的回退基线防止越权清空
                ProductItemCustomerEntity origin = historyByCustomerId.getOrDefault(
                        form.getCustomerId(), activeByCustomerId.get(form.getCustomerId()));
                row.setCustomerId(form.getCustomerId());
                row.setCustomerItemCode(submitted.contains("customerItemCode") && canEditItemCode
                        ? trim(form.getCustomerItemCode()) : (origin == null ? null : origin.getCustomerItemCode()));
                row.setCustomerItemName(submitted.contains("customerItemName") && canEditItemName
                        ? trim(form.getCustomerItemName()) : (origin == null ? null : origin.getCustomerItemName()));
                // 新增或重选行仅在提交且具备 primaryFlag 修改权时允许设为 true
                row.setPrimaryFlag(submitted.contains("primaryFlag") && canEditPrimary
                        && Boolean.TRUE.equals(form.getPrimaryFlag()));
            }
            check(uniqueCustomerIds.add(row.getCustomerId()), "同一款号下不能重复关联同一客户");
            requested.add(row);
        }
        // 非空集合必须且仅允许存在一条有效主客户记录
        long primaryCount = requested.stream().filter(r -> Boolean.TRUE.equals(r.getPrimaryFlag())).count();
        check(primaryCount == (requested.isEmpty() ? 0 : 1), "已选客户须指定且仅指定一个主客户");
        itemPolicy.validateCustomers(item.getId(), requested);
        // 按升序批量锁定目标客户，新增绑定或重选历史行须校验客户有效且处于启用态
        if (!uniqueCustomerIds.isEmpty()) {
            List<CustomerArchiveEntity> lockedCustomers = customerArchives.lockByIds(uniqueCustomerIds);
            Map<Long, CustomerArchiveEntity> customerMap = index(lockedCustomers, CustomerArchiveEntity::getId);
            for (Long customerId : uniqueCustomerIds) {
                if (!existingActiveCustomerIds.contains(customerId)) {
                    CustomerArchiveEntity targetCustomer = customerMap.get(customerId);
                    check(targetCustomer != null && Objects.equals(targetCustomer.getStatus(), CustomerStatusEnum.ENABLED.getValue()),
                            "新增关联的客户不存在或已停用");
                }
            }
        }
        // 四步法零冲突写入，确保 uk_primary_item 唯一索引在任意切换顺序下均不碰撞
        boolean changed = false;
        ProductItemCustomerEntity desiredPrimaryTarget = requested.stream()
                .filter(r -> Boolean.TRUE.equals(r.getPrimaryFlag()))
                .findFirst()
                .orElse(null);
        // 步骤一：先将被软删或由主降从的旧主行更新为 primary_flag = 0，释放唯一索引
        for (ProductItemCustomerEntity old : existing) {
            if (Boolean.TRUE.equals(old.getPrimaryFlag())) {
                ProductItemCustomerEntity kept = requestedById.get(old.getId());
                if (kept == null || !Boolean.TRUE.equals(kept.getPrimaryFlag())) {
                    changed |= persistCustomerRow(old, old.getCustomerItemCode(), old.getCustomerItemName(), false);
                }
            }
        }
        // 步骤二：软删全部本次移除的原有效行，并收入历史映射供同请求重选恢复
        for (ProductItemCustomerEntity removed : activeById.values()) {
            setCustomersDeleted(removed, true);
            historyByCustomerId.put(removed.getCustomerId(), removed);
            changed = true;
        }
        // 步骤三：更新保留行业务列、恢复重选历史软删行，并以 primary_flag = 0 插入全部新增行
        ProductItemCustomerEntity finalPrimaryEntity = null;
        for (ProductItemCustomerEntity target : requested) {
            if (target.getId() != null) {
                ProductItemCustomerEntity old = activeOriginById.get(target.getId());
                // 先同步客户款号与客户款名，保持当前库内主选标记，待步骤四统一升主
                changed |= persistCustomerRow(old, target.getCustomerItemCode(), target.getCustomerItemName(),
                        Boolean.TRUE.equals(old.getPrimaryFlag()));
                if (target == desiredPrimaryTarget) {
                    finalPrimaryEntity = old;
                }
                continue;
            }
            ProductItemCustomerEntity historic = historyByCustomerId.get(target.getCustomerId());
            if (historic != null) {
                // 恢复历史软删行为 deleted = 0 且 primary_flag = 0，再同步最新业务列
                target.setId(historic.getId());
                setCustomersDeleted(historic, false);
                changed = true;
                persistCustomerRow(historic, target.getCustomerItemCode(), target.getCustomerItemName(), false);
                if (target == desiredPrimaryTarget) {
                    finalPrimaryEntity = historic;
                }
                continue;
            }
            // 全部新增行（含首次新增的主客户行）先以 primary_flag = 0 插入，避免撞 uk_primary_item
            ProductItemCustomerEntity inserted = new ProductItemCustomerEntity();
            inserted.setItemId(owner);
            inserted.setCustomerId(target.getCustomerId());
            inserted.setCustomerItemCode(target.getCustomerItemCode());
            inserted.setCustomerItemName(target.getCustomerItemName());
            inserted.setPrimaryFlag(false);
            inserted.setVersion(0);
            inserted.setDeleted(false);
            matched(customerDao.insert(inserted) == 1);
            target.setId(inserted.getId());
            changed = true;
            if (target == desiredPrimaryTarget) {
                finalPrimaryEntity = inserted;
            }
        }
        // 步骤四：将最终目标主行（已有行、恢复行或刚插入的新行）统一提升为 primary_flag = 1
        if (finalPrimaryEntity != null && !Boolean.TRUE.equals(finalPrimaryEntity.getPrimaryFlag())) {
            changed |= persistCustomerRow(finalPrimaryEntity, finalPrimaryEntity.getCustomerItemCode(),
                    finalPrimaryEntity.getCustomerItemName(), true);
        }
        changed |= pageDesign.saveRows(ITEM,owner,"customers",forms,forms.stream().map(r -> r.getId()).toList(),
                requested.stream().map(r -> r.getId()).toList(),false);
        return changed;
    }

    /** 执行流程：校验已审核的独立款 -> 仍按普通更新限制字段、规格与来源 -> 记录强改。 */
    @Override
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0].id",operation="强制修改已审款号")
    public void forceUpdate(ProductItemUpdateDTO input) {
        // 强改需要原修改资格，不绕过字段授权和开单后的规格约束。
        requireAction("force");
        requireAction("update");
        updateExisting(input, true);
    }

    /**
     * 许可的授予和取消不能通过普通编辑或掌握另一动作的权限执行。
     * 执行流程：核对查询与对应操作 -> 核对下单许可查看权。
     *
     * @param flow 允许下单或取消下单
     */
    private void requireOrderAction(ProductItemFlowEnum flow) {
        requireAction("query");
        requireAction(flow == ProductItemFlowEnum.ALLOW_ORDER ? "allowOrder" : "cancelOrder");
        requireView(ITEM, "orderAllowedFlag");
    }

    /** 执行流程：按固定动作校验批次 -> 统一锁定来源和目标 -> 通过代理逐款审计。 */
    @Override
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void applyFlow(ProductBatchDTO input, ProductItemFlowEnum flow) {
        // 只接收显式选中的版本，不允许由服务器搜索替代用户选择目标。
        log.info("款号档案 - 批量流转, action: {}",flow);
        var ids=input.getRows().stream().map(ProductBatchDTO.Row::getId).collect(Collectors.toCollection(TreeSet::new));
        check(ids.size()==input.getRows().size(),"批次中存在重复款号");
        if (flow == ProductItemFlowEnum.ALLOW_ORDER || flow == ProductItemFlowEnum.CANCEL_ORDER) {
            requireOrderAction(flow);
            check(onlyFlowTargets(input), "下单许可操作只接受款号和版本");
        }
        if (input instanceof ProductFormalizeDTO) {
            check(flow == ProductItemFlowEnum.FORMALIZE && onlyFlowTargets(input), "转正只接受款号、版本及改号和补规格选项");
        }
        if (flow==ProductItemFlowEnum.SYNC) {
            // 同类同步必须另选来源，保证来源版本参与同一锁次序。
            check(input.getSource()!=null && ids.add(input.getSource().getId()),"请选择不在目标中的来源款");
            RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
            // 校验分类的独立查询资格，不允许通过同步结果探测隐藏的分类。
            check(StpAdminUtil.hasPermission("product:category:query") && fields.canView("productCategory","name"),
                    "缺少来源分类查看权");
            RequestUtil.requireOpenRoute("GET /openapi/product/category/list");
        }
        if (flow==ProductItemFlowEnum.COLORS) {
            // 限制本次新增明细规模，避免一次无界笛卡尔积。
            check(input.getColorIds()!=null && (long)input.getColorIds().size()*ids.size()<=500
                    && new HashSet<>(input.getColorIds()).size()==input.getColorIds().size(),"请选择不重复的颜色，款色组合最多500条");
            RequestUtil.requireOpenRoute("GET /openapi/product/color/{id}");
        }
        if (flow==ProductItemFlowEnum.QUOTE || flow==ProductItemFlowEnum.UNQUOTE) {
            // 送审与自动制单共用同一个客户，撤回不代替作废报价。
            check(input.getCustomerId()!=null && canReadCustomers(),"请指定可见的款号客户");
            requireView(ITEM_CUSTOMER,"customerId");
            requireView(CustomerStatusEnum.RESOURCE_CUSTOMER,"name");
            RequestUtil.requireOpenRoute("GET /openapi/customer/{id}");
        }
        // 拒绝越权或混入套装私有子款，整批锁定后再逐条执行业务变化。
        var locked=super.baseMapper.lockItems(ids,scope());
        check(locked.size()==ids.size() && locked.stream().noneMatch(row -> row.getOwnerSetId()!=null),
                "款号不存在、属于套装内部或不可操作");
        input.getRows().stream().sorted(Comparator.comparing(ProductBatchDTO.Row::getId))
                .forEach(row -> auditedItems.getObject().applyFlowRow(row,input,flow));
    }

    /** 同步只允许更新档案本身。先锁款号，再由原流程检查客户、授权及申请联动。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].rows[0].id", operation = "接收款号送审状态")
    public void syncQuote(ProductBatchDTO input, boolean submit) {
        var row = input.getRows().getFirst();
        check(input.getCustomerId() != null && canReadCustomers(), "请指定可见的款号客户");
        requireView(ITEM_CUSTOMER, "customerId");
        requireView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
        RequestUtil.requireOpenRoute("GET /openapi/customer/{id}");
        applyFlowRow(row, input, submit ? ProductItemFlowEnum.QUOTE : ProductItemFlowEnum.UNQUOTE, true);
    }

    /** 非资料类动作只提交本次选中的款号和版本，拒绝夹带同类同步、送审或图片参数。 */
    private static boolean onlyFlowTargets(ProductBatchDTO input) {
        return input.getCustomerId() == null && input.getSource() == null && input.getPeerFields() == null
                && input.getColorIds() == null && input.getCategoryId() == null
                && input.getRows().stream().allMatch(row -> row.getFileId() == null && row.getImageType() == null
                && row.getColorCode() == null);
    }

    /**
     * 改号保留当前记录身份和原有设计号。已被单据或规格使用的编号不能在转正时重发。
     *
     * 执行流程：核实权限和占用 -> 确定正式码 -> 必要时以原码补空设计号并查重。
     *
     * @param item 已锁定的设计款
     * @param input 当前批次的显式改号选项
     * @param patch 只接收已核准的变更
     * @return 按本次真实款号生成条码的来源
     */
    private ProductItemEntity formalCode(ProductItemEntity item, ProductFormalizeDTO input, ProductItemEntity patch) {
        boolean automatic = Boolean.TRUE.equals(input.getAutoGenerateItemCode());
        if (!automatic && input.getItemCode() == null) return item;
        // 禁止通过手填编码试探无权查看的原码。相同编码保留原有发号标记。
        requireView(ITEM, "code");
        String code = trim(input.getItemCode());
        check(input.getItemCode() == null || !automatic && input.getRows().size() == 1
                && code != null && code.length() <= 64, "请单选款号并填写有效新号，不能同时选择自动改号");
        if (!automatic && Objects.equals(code, item.getCode())) return item;
        // 改号属于正文变更，不能借转正绕过修改授权、下单锁或历史引用。
        requireAction("update");
        RequestUtil.requireOpenRoute("PUT /openapi/product/item");
        fields.requireEdit(ITEM, "code");
        requireView(ITEM, "designNo");
        checkOrderEditable(item);
        check(!super.baseMapper.usedByBusiness(item.getId())
                && super.baseMapper.lockSkus(List.of(item.getId()), scope()).isEmpty()
                && !skuDao.hasItemReferences(item.getId()), "款号已有业务引用或已生成规格，请保留原码转正");
        // 编码唯一键最终由数据库裁决，任何冲突均不得改写同码历史档案。
        ProductItemEntity target = BeanUtil.copy(item, ProductItemEntity.class);
        if (StringUtils.isBlank(item.getDesignNo())) {
            fields.requireEdit(ITEM, "designNo");
            target.setDesignNo(item.getCode());
            itemPolicy.validate(item, target);
            patch.setDesignNo(target.getDesignNo());
        }
        if (automatic) {
            code = numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_ITEM);
            check(!Objects.equals(item.getCode(), code), "生成的正式款号与原号相同，请核对编号规则");
        }
        patch.setCode(code);
        patch.setAutoCode(automatic);
        target.setCode(code);
        target.setAutoCode(automatic);
        return target;
    }

    /**
     * 转正落在原主键，原有调用只改变阶段并记录转正时间。
     *
     * 执行流程：核实可选生成操作 -> 确定正式码 -> 以新号补缺失原款规格 -> 由流转统一提交。
     *
     * @param item 已锁定的设计款
     * @param input 转正请求或原有同步批次
     * @param patch 本次流转的受控补丁
     */
    private void formalize(ProductItemEntity item, ProductBatchDTO input, ProductItemEntity patch) {
        patch.setFormalTime(DateUtil.now());
        if (!(input instanceof ProductFormalizeDTO options)) return;
        boolean generate = Boolean.TRUE.equals(options.getGenerateSkus());
        ProductItemActionDTO action = new ProductItemActionDTO();
        if (generate) {
            // 复用独立补发所需的权限和开放路由。转正不能代填外部条码或跳过必填动态列。
            requireAction("generate");
            RequestUtil.requireOpenRoute("POST /openapi/product/item/sku");
            action.setId(item.getId());
            action.setVersion(item.getVersion());
            requireSkuGeneration(action);
        }
        ProductItemEntity target = formalCode(item, options, patch);
        if (generate) supplementSkus(target, action);
    }

    /** 直接转款和样单回拷均按本次锁定的款类、审核状态和双阶段授权校验。 */
    private void requireStageChange(ProductItemEntity item, boolean design) {
        requireView(ITEM, "designFlag");
        if (scope().productStage() != ResolvedDataScope.ProductStage.BOTH) {
            throw failure(UserErrorCode.NO_PERMISSION, "转款需要同时具备两个款类的查看权限");
        }
        check(!item.getApprovedFlag() && item.getDesignFlag() != design, "请先撤审并检查当前款号类型");
    }

    /** 执行流程：重新读取目标版本 -> 按固定动作检查前置状态 -> 状态与版本一起保存。 */
    @Override
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType=DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action=DataChangeLogActionEnum.UPDATE,targetDataId="#args[0].id",operation="款号流转")
    public void applyFlowRow(ProductBatchDTO.Row row,ProductBatchDTO input,ProductItemFlowEnum flow) {
        applyFlowRow(row, input, flow, false);
    }

    private void applyFlowRow(ProductBatchDTO.Row row, ProductBatchDTO input, ProductItemFlowEnum flow, boolean archive) {
        // 下单许可与审核、设计状态互相独立，逐款审计入口仍须核对独立操作权。
        boolean orderAction = flow == ProductItemFlowEnum.ALLOW_ORDER || flow == ProductItemFlowEnum.CANCEL_ORDER;
        if (orderAction) requireOrderAction(flow);
        // 当前版本、启用且未送审是允许和取消的共同前置条件。
        var item = lock(row.getId(), row.getVersion(), null, null).get(row.getId());
        var patch = new ProductItemEntity();
        var update = Wrappers.lambdaUpdate(ProductItemEntity.class);
        if (orderAction) {
            // 不向只有下单操作权的用户透露被拒绝档案的启停或送审状态。
            check(Boolean.FALSE.equals(item.getDisabledFlag()) && item.getQuoteCustomerId() == null,
                    "所选款号当前不能变更下单许可");
        } else {
            check(!item.getDisabledFlag(), "停用款号不能流转");
            requireView(ITEM, "approvedFlag");
            update.eq(ProductItemEntity::getApprovedFlag, item.getApprovedFlag())
                    .eq(ProductItemEntity::getDesignFlag, item.getDesignFlag());
            if (flow != ProductItemFlowEnum.UNQUOTE) check(item.getQuoteCustomerId() == null, "请先撤回送审报价");
        }
        // 除撤回外，所有流转都要在更新条件中复核未送审。
        if (flow != ProductItemFlowEnum.UNQUOTE) update.isNull(ProductItemEntity::getQuoteCustomerId);
        switch (flow) {
            case ALLOW_ORDER, CANCEL_ORDER -> {
                // 只从相反状态切换，重复允许不能刷新时间，重复取消不能推进版本。
                boolean allow = flow == ProductItemFlowEnum.ALLOW_ORDER;
                check(Objects.equals(item.getOrderAllowedFlag(), !allow), "请只选择下单许可状态相符的款号");
                update.eq(ProductItemEntity::getOrderAllowedFlag, !allow);
                patch.setOrderAllowedFlag(allow);
                if (allow) {
                    patch.setOrderAllowedTime(DateUtil.now());
                } else {
                    // 普通实体补丁会跳过空值，取消时须显式清除时间。
                    update.set(ProductItemEntity::getOrderAllowedTime, null);
                }
            }
            case APPROVE, REVOKE -> {
                // 独立授权，不从规格审价或普通修改推导。
                boolean approve=flow==ProductItemFlowEnum.APPROVE;
                check(item.getApprovedFlag()!=approve,"请只选择审核状态相符的款号");
                patch.setApprovedFlag(approve);
            }
            case DESIGN, FORMALIZE -> {
                // 转款不新建档案。只有设计转正可显式申请新号，历史单据和规格按原键保留。
                boolean design=flow==ProductItemFlowEnum.DESIGN;
                requireStageChange(item, design);
                if (design) {
                    check(!partDao.exists(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                            .eq(ProductSetPartEntity::getChildItemId,item.getId()).or()
                            .eq(ProductSetPartEntity::getSetItemId,item.getId()))
                            && !processCategoryDao.existsByItemId(item.getId())
                            && !productItemRouteDao.existsByItemIdOrSubItemId(item.getId()),
                            "套装组成、工序分类或工艺路线已引用，不能转回设计款");
                    check(!super.baseMapper.usedByOrder(item.getId()), "已有业务引用或技术资料，不能转回设计款");
                    // 保持主档、规格的锁顺序。单纯发号不构成投产，已使用或有客户定价的规格仍须保留正式阶段。
                    super.baseMapper.lockSkus(List.of(item.getId()), scope());
                    check(!skuDao.hasItemReferences(item.getId()), "已有规格业务引用，不能转回设计款");
                } else {
                    formalize(item, input, patch);
                }
                patch.setDesignFlag(design);
            }
            case QUOTE, UNQUOTE -> {
                // 按选定客户验证客户档案范围和真实款号关系，停用客户只允许撤销既有送审。
                requireView(ITEM,"quoteSubmittedFlag","customers");
                boolean submit=flow==ProductItemFlowEnum.QUOTE;
                Long customer=input.getCustomerId();
                check(customer!=null && canReadCustomers(),"请选择关联客户");
                check(super.baseMapper.readCustomers(item.getId(),false,scope()).stream()
                        .anyMatch(link -> customer.equals(link.getCustomerId())),"请选择本款关联客户");
                check(customerArchives.lockByIds(List.of(customer)).stream()
                        .anyMatch(c -> customer.equals(c.getId()) && (!submit
                                || Objects.equals(c.getStatus(),CustomerStatusEnum.ENABLED.getValue()))),"客户不可选");
                if (submit) patch.setQuoteCustomerId(customer);
                else {
                    // 禁止用其他客户撤回已提交记录。
                    check(customer.equals(item.getQuoteCustomerId()),"请核对原送审客户");
                    update.eq(ProductItemEntity::getQuoteCustomerId,customer).set(ProductItemEntity::getQuoteCustomerId,null);
                }
            }
            case SYNC -> {
                // 同一分类内只复制明确勾选的资料，来源值始终从已锁定的档案读取。
                ProductItemService.requireFormalEdit(item.getDesignFlag());
                checkOrderEditable(item);
                check(!item.getApprovedFlag(),"请先撤审目标款");
                requireView(ITEM,"categoryId");
                var source=input.getSource();
                var origin=lock(source.getId(),source.getVersion(),null,null).get(source.getId());
                check(!origin.getDisabledFlag() && origin.getCategoryId()!=null
                        && origin.getCategoryId().equals(item.getCategoryId()),"来源和目标须在同一款号分类");
                check(super.baseMapper.lockCategory(origin.getCategoryId(),resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY))
                        !=null,"分类不可用");
                // 此动作不改变审核、规格及价格，内容一致时保留原版本。
                if (!copyPeerFields(origin, item, input.getPeerFields(), patch)) return;
            }
            case COLORS -> {
                // 通过原款色校验和动态明细保存，跳过已存在的同来源行。
                ProductItemService.requireFormalEdit(item.getDesignFlag());
                checkOrderEditable(item);
                check(!item.getApprovedFlag(),"请先撤审目标款");
                if (!generateColors(item,input.getColorIds())) return;
            }
            default -> throw failure(UserErrorCode.PARAM_ERROR,"此操作不属于批量流转");
        }
        // 任意目标的旧状态、版本或编号冲突均回滚整个批次，包含同批新增的规格。
        try {
            persist(item, patch, update);
        } catch (DuplicateKeyException duplicate) {
            if (patch.getCode() == null) throw duplicate;
            throw failure(UserErrorCode.PARAM_ERROR, "正式款号已占用，请核对后重试");
        }
        // 只按已锁定的目标检查反向关联。关闭开关后仍不得绕过已生成报价的撤回限制。
        boolean submit = flow == ProductItemFlowEnum.QUOTE;
        if (flow == ProductItemFlowEnum.UNQUOTE || submit && barcodeAutomation.get(ProductItemPolicies.QUOTATION)) {
            // 只取唯一引用键，原申请记录与报价操作范围由申请服务独立复核。
            var application = applicationDao.selectOne(Wrappers.lambdaQuery(ProductApplicationEntity.class)
                    .select(ProductApplicationEntity::getId).eq(ProductApplicationEntity::getItemId, item.getId())
                    .isNotNull(!submit, ProductApplicationEntity::getQuoteId));
            if (application != null) {
                check(!archive, "送审联动本地报价申请，需先核对关联");
                // 应用写权限与账号操作权分别校验，任一失败回滚原送审。
                applications.getObject().linkQuotation(application.getId(), item.getId(), input.getCustomerId(), submit);
            }
        }
    }

    /**
     * 从已锁定的同分类档案复制授权文字，未勾选的列保留原值。
     * 执行流程：兼容旧请求 -> 校验选项与读写权限 -> 比对非空来源 -> 有变化时校验整档再返回。
     *
     * @param origin 在当前业务范围内的来源款
     * @param item 目标款原值
     * @param requested 勾选的字段名，省略表示设计说明
     * @param patch 本次待提交的变化列
     * @return 所选字段中至少有一个值发生变化
     */
    private boolean copyPeerFields(ProductItemEntity origin, ProductItemEntity item,
                                   List<String> requested, ProductItemEntity patch) {
        // 历史客户端缺省只复制设计说明，显式传空不扩大同步范围。
        var keys = requested == null ? List.of(PeerField.DESIGN_DESCRIPTION.getValue()) : requested;
        // 按白名单顺序处理，未知、重复及空选择均不能写入。
        var selected = Arrays.stream(PeerField.values()).filter(field -> keys.contains(field.getValue())).toList();
        check(!selected.isEmpty() && selected.size() == keys.size(), "请只选择支持同步且不重复的资料");
        for (var field : selected) {
            // 先完整授权，再读取原值或提示来源缺值。
            requireView(ITEM, field.getValue());
            fields.requireEdit(ITEM, field.getValue());
        }
        // 公司规则使用与持久化补丁完全相同的变更校验。
        var next = BeanUtil.copy(item, ProductItemEntity.class);
        // 相同值不改动版本及更新时间。
        boolean changed = false;
        for (var field : selected) {
            // 不用来源空值清除目标已填资料。
            String value = field.getRead().apply(origin);
            check(StringUtils.isNotBlank(value), "来源款的" + field.getDesc() + "为空，请取消勾选此项");
            if (!Objects.equals(value, field.getRead().apply(item))) {
                // 保持完整校验副本和最小提交列一致。
                field.getWrite().accept(next, value);
                field.getWrite().accept(patch, value);
                changed = true;
            }
        }
        // 无变化时没有写入，不要求旧档补齐无关字段。
        if (changed) pageDesign.validateRequired(ITEM, next, item);
        return changed;
    }

    /** 执行流程：读取原有完整款色 -> 锁定并带入标准色 -> 复用原整组保存和行扩展校验。 */
    private boolean generateColors(ProductItemEntity item,List<Long> ids) {
        // 颜色及款号权限均要求当前有效。
        requireView(ITEM,"colors");
        fields.requireEdit(ITEM,"colors");
        requireView("productColor","code","name");
        var originals=super.baseMapper.readColors(item.getId(),false,scope());
        var forms=new ArrayList<ProductItemColorUpdateDTO>(BeanUtil.copyList(originals,ProductItemColorUpdateDTO.class));
        var codes=originals.stream().map(ProductItemColorEntity::getCode).collect(Collectors.toSet());
        for (Long id : new TreeSet<>(ids)) {
            // 按既有写范围复核来源，防止只读关联查看被用作改写资格。
            check(super.baseMapper.lockColor(id,resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR))!=null,
                    "所选颜色未审、停用或不适用");
            if (originals.stream().anyMatch(color -> id.equals(color.getColorId()))) continue;
            // 不覆盖历史同码手工色。
            var color=standardColors.queryDetail(id);
            check(codes.add(color.getCode()),"色号已被其他款色使用");
            var form=new ProductItemColorUpdateDTO();
            form.setColorId(id);
            form.setCode(color.getCode());
            form.setName(color.getName());
            form.setSortOrder(forms.size()+1);
            forms.add(form);
        }
        // 无新增时不触动版本和既有明细。
        return forms.size()!=originals.size() && syncColors(item,forms,super.baseMapper.lockSkus(List.of(item.getId()),scope()));
    }

    /** 执行流程：按详情范围重读 -> 核对字段、目标和版本 -> 只记模拟操作，不发送数据。 */
    @Override
    public int previewTransfer(ProductDispatchDTO input,boolean dispatch) {
        // 沿用原档案查询，拒绝只凭主键或隐藏名称发起预览。
        var row=queryDetail(input.getId(),null);
        if (!fields.canView("productItem","name") || !input.getVersion().equals(row.getVersion())
                || (dispatch && (input.getTarget()==null || input.getTarget().isBlank()))) {
            // 日志不含用户填写的目标或业务内容。
            log.error("产品档案 - 模拟校验失败, id: {}",input.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对档案版本、名称权限和模拟接收方");
        }
        log.info("产品档案 - 模拟校验通过, id: {}",input.getId());
        return 1;
    }
}
