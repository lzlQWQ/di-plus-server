package com.diluxue.diplus.boot.module.business.partner.category.service.impl;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.dao.PartnerCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 往来单位分类树核心服务实现。
 *
 * <p>集中处理加工厂分类与供应商分类的树查询、新增、受控编辑、子树移动、同级调序、引用检查逻辑删除
 * 以及供应商导入三级分类路径解析/补建；两棵树全程按可信身份隔离，不信任请求参数提供的身份。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerCategoryServiceImpl extends ServiceImpl<PartnerCategoryDao, PartnerCategoryEntity>
        implements PartnerCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 分类编码允许的最大字符长度，与数据库 {@code varchar(64)} 保持一致。 */
    private static final int CODE_MAX_LENGTH = 64;

    /** 分类名称允许的最大字符长度，与数据库 {@code varchar(160)} 保持一致。 */
    private static final int NAME_MAX_LENGTH = 160;

    /** 导入分类路径固定层级数量（一级、二级、三级）。 */
    private static final int IMPORT_PATH_DEPTH = 3;

    /** 加工厂分类新建操作权限码，供路径解析补建节点验权使用。 */
    private static final String PERM_FACTORY_CREATE = "partner:factoryCategory:create";

    /** 供应商分类新建操作权限码，供路径解析补建节点验权使用。 */
    private static final String PERM_SUPPLIER_CREATE = "partner:supplierCategory:create";

    /** 加工厂分类上移操作权限码。 */
    private static final String PERM_FACTORY_UP = "partner:factoryCategory:up";

    /** 加工厂分类下移操作权限码。 */
    private static final String PERM_FACTORY_DOWN = "partner:factoryCategory:down";

    /** 供应商分类上移操作权限码。 */
    private static final String PERM_SUPPLIER_UP = "partner:supplierCategory:up";

    /** 供应商分类下移操作权限码。 */
    private static final String PERM_SUPPLIER_DOWN = "partner:supplierCategory:down";

    /** 普通编辑端点允许提交的属性名白名单。 */
    private static final Set<String> UPDATE_ALLOWED_FIELDS = Set.of(
            "id", "version", "extensions", "code", "name", "nameTw", "nameEn", "nameVi", "nameJa", "erpMappingId", "customized", "industryCode", "remark", "sortOrder"
    );

    /** 移动上级端点允许提交的属性名白名单。 */
    private static final Set<String> MOVE_ALLOWED_FIELDS = Set.of("id", "version", "parentId");

    /** 同级调序端点允许提交的属性名白名单。 */
    private static final Set<String> ORDER_ALLOWED_FIELDS = Set.of(
            "id", "version", "adjacentId", "adjacentVersion", "direction"
    );

    /** 删除端点允许提交的属性名白名单。 */
    private static final Set<String> DELETE_ALLOWED_FIELDS = Set.of("id", "version");

    /** 字段权限标识：上级分类。 */
    private static final String FIELD_PARENT_ID = "parentId";

    /** 字段权限标识：分类编码。 */
    private static final String FIELD_CODE = "code";

    /** 字段权限标识：分类名称。 */
    private static final String FIELD_NAME = "name";

    /** 字段权限标识：同级排序号。 */
    private static final String FIELD_SORT_ORDER = "sortOrder";

    private final PartnerArchiveService partnerArchiveService;
    private final FieldAccess fieldAccess;
    private final BizNoUtil numbers;

    /**
     * 按可信分类身份查询整棵有效分类树平铺节点列表。
     *
     * <p>执行流程：步骤一 -> 校验可信身份非空并选择对应静态注册视图子类 ->
     * 步骤二 -> 委托泛型查询方法按统一排序返回视图列表。</p>
     *
     * @param type 可信往来单位身份枚举
     * @return 按展示顺序排列的有效分类视图列表
     */
    @Override
    public List<PartnerCategoryVO> queryTree(PartnerArchiveEnum type) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类身份不能为空", "queryTree", "null");
        }
        // 为不同分类身份实例化各自静态注册的 VO 子类，确保序列化按对应字段资源裁剪
        Class<? extends PartnerCategoryVO> voType = type == PartnerArchiveEnum.FACTORY
                ? PartnerFactoryCategoryVO.class
                : PartnerSupplierCategoryVO.class;
        return new ArrayList<>(queryTree(type, voType));
    }

    /**
     * 按可信分类身份与静态视图类型查询整棵有效分类树平铺节点列表。
     *
     * <p>执行流程：步骤一 -> 校验身份与视图类型匹配防止跨树串权 ->
     * 步骤二 -> 按同级排序号升序、创建时间与主键降序查询本身份有效节点 ->
     * 步骤三 -> 批量转换为指定静态注册 VO 子类列表并返回。</p>
     *
     * @param type   可信往来单位身份枚举
     * @param voType 与身份匹配的静态注册视图子类
     * @param <T>    静态注册视图子类泛型
     * @return 按展示顺序排列的有效分类视图列表
     */
    @Override
    public <T extends PartnerCategoryVO> List<T> queryTree(PartnerArchiveEnum type, Class<T> voType) {
        if (type == null || voType == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类查询参数不能为空", "queryTree", "null");
        }
        // 校验静态 VO 类型与可信身份严格配对，杜绝跨树错误注册
        Class<? extends PartnerCategoryVO> expectedType = type == PartnerArchiveEnum.FACTORY
                ? PartnerFactoryCategoryVO.class
                : PartnerSupplierCategoryVO.class;
        if (expectedType != voType) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类视图类型与身份不匹配", "queryTree", type.name());
        }
        log.info("往来单位分类 - 查询分类树, categoryType: {}", type.name());
        // 按 idx_type_parent_sort 排序读取本身份全部有效分类节点，由前端拼树与筛选
        List<PartnerCategoryEntity> rows = super.lambdaQuery()
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                .orderByAsc(PartnerCategoryEntity::getSortOrder)
                .orderByDesc(PartnerCategoryEntity::getCreateTime, PartnerCategoryEntity::getId)
                .list();
        // 转换为对应静态注册 VO 子类列表，交由 Jackson 按各自字段资源裁剪
        var views = BeanUtil.copyList(rows, voType);
        auditUsers.fillAuditNames(views, type.getCategoryFieldResourceCode(), false);
        return views;
    }

    /**
     * 在指定分类身份树下新增分类节点。
     *
     * <p>执行流程：步骤一 -> 校验身份与入参并规范化文本与排序默认值 ->
     * 步骤二 -> 若企业未启用多语言则拦截非空译名输入 ->
     * 步骤三 -> 若指定上级则按主键升序锁定上级核对同身份有效性 ->
     * 步骤四 -> 缺码时自动发号，校验整树编码唯一性、复核会话并插入新行，返回生成主键。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建分类雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerArchiveEnum type, PartnerCategoryAddDTO input) {
        if (type == null || input == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类新增参数不能为空", "create", "null");
        }
        log.info("往来单位分类 - 新增分类, categoryType: {}", type.name());

        // 规范化编码、名称及选填文本，剔除首尾空白并将空选填归一为 null
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类名称不能为空", "create", type.name());
        }
        String nameTw = StringUtils.stripToNull(input.getNameTw());
        String nameEn = StringUtils.stripToNull(input.getNameEn());
        String nameVi = StringUtils.stripToNull(input.getNameVi());
        String nameJa = StringUtils.stripToNull(input.getNameJa());
        String erpMappingId = StringUtils.stripToNull(input.getErpMappingId());
        Integer sortOrder = input.getSortOrder() == null ? 0 : input.getSortOrder();

        // 按企业生效配置核对多语言写入资格，关闭多语言时拒绝提交译名
        if (!isUseIntlEnabled(type) && hasAnyTranslation(nameTw, nameEn, nameVi, nameJa)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言，禁止维护分类译名", "create", type.name());
        }

        // 指定上级时锁定整条同身份路径，防止将新分类挂到历史断链或循环节点下。
        Long parentId = input.getParentId();
        if (parentId != null) {
            // 直接上级与后续祖先使用同一份锁定索引。
            var lockedParents = lockNodesAsMap(type, List.of(parentId));
            if (lockedParents.isEmpty()) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "上级分类不存在或不属于当前分类树", "create", String.valueOf(parentId));
            }
            // 新建无待移动主键，仅检查已有祖先间的重复引用。
            verifyAndLockAncestorChain(type, null, lockedParents.get(parentId), lockedParents);
        }

        // 校验同一分类身份整树有效编码唯一性（已逻辑删除节点的编码可重用）
        String code = codeForCreate(type, StringUtils.stripToNull(input.getCode()));
        boolean codeExists = super.lambdaQuery()
                .select(PartnerCategoryEntity::getId)
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                .eq(PartnerCategoryEntity::getCode, code)
                .exists();
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "分类编码已存在", "create", type.name());
        }

        // 组装待持久化分类实体并固定可信分类身份与初始版本
        PartnerCategoryEntity entity = new PartnerCategoryEntity();
        entity.setCategoryType(type.getValue());
        entity.setParentId(parentId);
        entity.setCode(code);
        entity.setName(name);
        entity.setNameTw(nameTw);
        entity.setNameEn(nameEn);
        entity.setNameVi(nameVi);
        entity.setNameJa(nameJa);
        entity.setErpMappingId(erpMappingId);
        entity.setCustomized(input.getCustomized());
        entity.setIndustryCode(StringUtils.stripToNull(input.getIndustryCode()));
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setSortOrder(sortOrder);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 写库前复核当前会话有效性，防止等锁期间账号授权失效
        RequestUtil.verifyCurrentSession();
        try {
            // 调用父类保存触发 ASSIGN_ID 与审计自动填充
            super.save(entity);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("往来单位分类 - 新增分类触发唯一键冲突, categoryType: {}", type.name(), duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "分类编码已存在");
        }
        log.info("往来单位分类 - 新增分类成功, categoryId: {}", entity.getId());
        var createdId = entity.getId();
        pageFields.save(type == PartnerArchiveEnum.FACTORY ? "partnerFactoryCategory" : "partnerSupplierCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑当前分类身份下的既有节点属性，编码变更保持原主键及上级。
     *
     * <p>执行流程：步骤一 -> 校验身份、动作允许字段（拒绝夹带上级或调序参数） ->
     * 步骤二 -> 按可信身份锁定目标节点并校验版本号与开放应用来源限制 ->
     * 步骤三 -> 构造同运行时类型的原值 DTO 并调用 FieldAccess.merge 合并校验 ->
     * 步骤四 -> 规范化变更字段并核对同树编码唯一性和多语言开关，无变化返回，有变化带旧版本更新。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input) {
        validateIdentityAndActionFields(type, input, UPDATE_ALLOWED_FIELDS, "update");
        // 直接 Java 调用（未走请求过滤）时同样拒绝通过普通编辑接口传入上级或调序定位参数
        if (input.getParentId() != null || input.getAdjacentId() != null
                || input.getAdjacentVersion() != null || input.getDirection() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "普通编辑不支持修改上级分类或传入排序定位参数",
                    "update", String.valueOf(input.getId()));
        }
        log.info("往来单位分类 - 编辑分类, categoryId: {}", input.getId());

        // 锁定同身份有效分类行并核对版本号，本地按原有权限编辑，开放应用不得接管下发分类。
        PartnerCategoryEntity current = lockSingleNode(type, input.getId(), input.getVersion(), "update");
        checkOpenWrite(current, "update");

        // 构造与入参同运行时类型的原值更新对象，交由 FieldAccess.merge 按各自字段资源合并与校验
        PartnerCategoryUpdateDTO original = buildOriginalUpdateDto(type, input, current);
        PartnerCategoryUpdateDTO merged = fieldAccess.merge(original, input);

        // 仅规范化相对原值发生变化的文本属性，保留未改字段原状
        String nextCode = normalizeChanged(current.getCode(), merged.getCode());
        String nextName = normalizeChanged(current.getName(), merged.getName());
        String nextNameTw = normalizeChanged(current.getNameTw(), merged.getNameTw());
        String nextNameEn = normalizeChanged(current.getNameEn(), merged.getNameEn());
        String nextNameVi = normalizeChanged(current.getNameVi(), merged.getNameVi());
        String nextNameJa = normalizeChanged(current.getNameJa(), merged.getNameJa());
        String nextIndustryCode = normalizeChanged(current.getIndustryCode(), merged.getIndustryCode());
        String nextRemark = normalizeChanged(current.getRemark(), merged.getRemark());
        String nextErpMappingId = normalizeChanged(current.getErpMappingId(), merged.getErpMappingId());
        Integer nextSortOrder = merged.getSortOrder();

        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类名称不能为空", "update", String.valueOf(current.getId()));
        }
        if (nextSortOrder == null || nextSortOrder < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "排序号不能为空且不能小于 0", "update", String.valueOf(current.getId()));
        }

        // 未启用多语言时禁止任何译名字段发生变更
        boolean translationChanged = !Objects.equals(current.getNameTw(), nextNameTw)
                || !Objects.equals(current.getNameEn(), nextNameEn)
                || !Objects.equals(current.getNameVi(), nextNameVi)
                || !Objects.equals(current.getNameJa(), nextNameJa);
        if (translationChanged && !isUseIntlEnabled(type)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言，禁止维护分类译名",
                    "update", String.valueOf(current.getId()));
        }

        // 仅收集发生真实变化的列，可空字段显式置 NULL，无变化直接返回
        LambdaUpdateWrapper<PartnerCategoryEntity> wrapper = Wrappers.lambdaUpdate(PartnerCategoryEntity.class)
                .eq(PartnerCategoryEntity::getId, current.getId())
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue());
        boolean changed = false;
        // 保留历史编码格式和原主键，仅在确实改码时按本身份核对唯一性。
        if (!Objects.equals(current.getCode(), nextCode)) {
            // 普通编辑只接受持有当前树编码修改权的请求。
            fieldAccess.requireEdit(type.getCategoryFieldResourceCode(), FIELD_CODE);
            // 使用与分类导入相同的整树查重口径，排除当前记录本身。
            PartnerCategoryEntity occupied = findActiveByCode(type, nextCode);
            if (occupied != null && !Objects.equals(occupied.getId(), current.getId())) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "分类编码已存在", "update", type.name());
            }
            // 只改编码列，档案关联及下级分类继续引用原主键。
            wrapper.set(PartnerCategoryEntity::getCode, nextCode);
            changed = true;
        }
        if (!Objects.equals(current.getName(), nextName)) {
            wrapper.set(PartnerCategoryEntity::getName, nextName);
            changed = true;
        }
        if (!Objects.equals(current.getNameTw(), nextNameTw)) {
            wrapper.set(PartnerCategoryEntity::getNameTw, nextNameTw);
            changed = true;
        }
        if (!Objects.equals(current.getNameEn(), nextNameEn)) {
            wrapper.set(PartnerCategoryEntity::getNameEn, nextNameEn);
            changed = true;
        }
        if (!Objects.equals(current.getNameVi(), nextNameVi)) {
            wrapper.set(PartnerCategoryEntity::getNameVi, nextNameVi);
            changed = true;
        }
        if (!Objects.equals(current.getNameJa(), nextNameJa)) {
            wrapper.set(PartnerCategoryEntity::getNameJa, nextNameJa);
            changed = true;
        }
        if (!Objects.equals(current.getCustomized(), merged.getCustomized())) {
            wrapper.set(PartnerCategoryEntity::getCustomized, merged.getCustomized());
            changed = true;
        }
        if (!Objects.equals(current.getIndustryCode(), nextIndustryCode)) {
            wrapper.set(PartnerCategoryEntity::getIndustryCode, nextIndustryCode);
            changed = true;
        }
        if (!Objects.equals(current.getRemark(), nextRemark)) {
            wrapper.set(PartnerCategoryEntity::getRemark, nextRemark);
            changed = true;
        }
        if (!Objects.equals(current.getErpMappingId(), nextErpMappingId)) {
            wrapper.set(PartnerCategoryEntity::getErpMappingId, nextErpMappingId);
            changed = true;
        }
        if (!Objects.equals(current.getSortOrder(), nextSortOrder)) {
            wrapper.set(PartnerCategoryEntity::getSortOrder, nextSortOrder);
            changed = true;
        }
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save(type == PartnerArchiveEnum.FACTORY ? "partnerFactoryCategory" : "partnerSupplierCategory", input.getId(), input.getExtensions(), false);
        if (!changed && !extensionsChanged) {
            return;
        }

        // 复核当前会话后以带旧版本号的实体执行乐观锁更新
        try {
            // 旧版本冲突由统一更新入口拒绝。
            persistWithOptimisticLock(current, wrapper, "update");
        } catch (DuplicateKeyException duplicate) {
            // 预检后仍可能并发占用同一编码，由整树唯一索引裁决并回滚本次变更。
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "分类编码已存在");
        }
        log.info("往来单位分类 - 编辑分类成功, categoryId: {}", current.getId());
    }

    /**
     * 移动当前分类及其整棵子树到新上级下，移至一级时将 {@code parentId} 置空。
     *
     * <p>执行流程：步骤一 -> 校验动作允许字段与 parentId 字段修改权 ->
     * 步骤二 -> 按主键升序锁定当前节点与目标上级并核验版本、身份与来源保护 ->
     * 步骤三 -> 未变更父级直接返回；目标上级非空时校验防环并逐级锁定完整祖先链 ->
     * 步骤四 -> 锁定目标同级集合计算末尾排序号，复核会话后带旧版本更新。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param input 仅包含 {@code id}、{@code version}、{@code parentId} 的移动参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input) {
        validateIdentityAndActionFields(type, input, MOVE_ALLOWED_FIELDS, "move");
        rejectUnexpectedBusinessFieldsForMove(input);
        log.info("往来单位分类 - 移动分类, categoryId: {}", input.getId());

        // 移动是修改上级分类的专用动作，必须强制核验 parentId 字段修改权限
        fieldAccess.requireEdit(type.getCategoryFieldResourceCode(), FIELD_PARENT_ID);

        // 经 HTTP 绑定时必须显式传入 parentId 键（移至一级传 null），防止缺参误移根
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted != null && !submitted.contains(FIELD_PARENT_ID)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请指定目标上级分类，移至一级请传 null",
                    "move", String.valueOf(input.getId()));
        }

        Long targetParentId = input.getParentId();
        if (targetParentId != null && targetParentId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标上级分类 ID 必须为正数，移至一级请留空",
                    "move", String.valueOf(input.getId()));
        }
        if (Objects.equals(input.getId(), targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身或其下级分类",
                    "move", String.valueOf(input.getId()));
        }

        // 先按主键升序一次性锁定当前节点与目标上级，统一锁序防死锁
        List<Long> initialLockIds = collectSortedUniqueIds(input.getId(), targetParentId);
        Map<Long, PartnerCategoryEntity> lockedMap = lockNodesAsMap(type, initialLockIds);

        PartnerCategoryEntity current = lockedMap.get(input.getId());
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "分类不存在或不属于当前分类树",
                    "move", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "分类已变更，请刷新后重试",
                    "move", String.valueOf(input.getId()));
        }
        // 本地移动保留原来源，开放应用不能改写下发分类的父级。
        checkOpenWrite(current, "move");

        // 目标上级与当前上级一致时无需写库或推进版本
        if (Objects.equals(current.getParentId(), targetParentId)) {
            return;
        }

        if (targetParentId != null) {
            PartnerCategoryEntity targetParent = lockedMap.get(targetParentId);
            if (targetParent == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标上级分类不存在或不属于当前分类树",
                        "move", String.valueOf(targetParentId));
            }
            // 先查当前节点全部有效后代，快速拦截移入自身子树
            List<Long> descendants = super.baseMapper.selectDescendantIds(type.getValue(), current.getId());
            if (descendants != null && descendants.contains(targetParentId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身或其下级分类",
                        "move", String.valueOf(current.getId()));
            }
            // 沿目标上级逐级锁定祖先链直至根节点，阻止并发互移成环或祖先被并发删除
            verifyAndLockAncestorChain(type, current.getId(), targetParent, lockedMap);
        }

        // 锁定目标上级下的同级集合并计算新末尾排序号
        List<PartnerCategoryEntity> targetSiblings = super.baseMapper.lockSiblings(type.getValue(), targetParentId);
        int nextSortOrder = computeAppendSortOrder(targetSiblings, current.getSortOrder());

        // 显式写入新上级（一级为 null）与新排序号，子女节点保持原 parentId 随之整体移动
        LambdaUpdateWrapper<PartnerCategoryEntity> wrapper = Wrappers.lambdaUpdate(PartnerCategoryEntity.class)
                .eq(PartnerCategoryEntity::getId, current.getId())
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                .set(PartnerCategoryEntity::getParentId, targetParentId)
                .set(PartnerCategoryEntity::getSortOrder, nextSortOrder);
        persistWithOptimisticLock(current, wrapper, "move");
        log.info("往来单位分类 - 移动分类成功, categoryId: {}", current.getId());
    }

    /**
     * 在同身份、同上级下与指定相邻分类交换顺序；存在并列同序号时先按当前显示顺序排开再交换相邻项。
     *
     * <p>执行流程：步骤一 -> 校验动作允许字段、方向、精准方向操作权及 sortOrder 字段修改权 ->
     * 步骤二 -> 按主键升序锁定当前项与相邻项，校验存在、版本、同父级及开放应用来源限制 ->
     * 步骤三 -> 锁定同级全部有效节点并核实相邻位置与边界条件 ->
     * 步骤四 -> 无并列直接交换两项序号，有并列时局部排开冲突区间再交换相邻项 ->
     * 步骤五 -> 复核会话并逐个按旧版本持久化发生变化的节点。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param input 调序定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOrder(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input) {
        validateIdentityAndActionFields(type, input, ORDER_ALLOWED_FIELDS, "changeOrder");
        rejectUnexpectedBusinessFieldsForOrder(input);
        log.info("往来单位分类 - 调整同级顺序, categoryId: {}", input.getId());

        // 校验调序必填定位与方向，拒绝与自身交换
        String direction = input.getDirection();
        if (!DIRECTION_UP.equals(direction) && !DIRECTION_DOWN.equals(direction)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "调序方向仅支持 up 或 down",
                    "changeOrder", String.valueOf(input.getId()));
        }
        if (input.getAdjacentId() == null || input.getAdjacentId() <= 0 || input.getAdjacentVersion() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "相邻分类定位与版本号不能为空",
                    "changeOrder", String.valueOf(input.getId()));
        }
        if (Objects.equals(input.getId(), input.getAdjacentId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "相邻分类不能为当前分类自身",
                    "changeOrder", String.valueOf(input.getId()));
        }

        // 按具体方向精准复核操作权（上移与下移分权），并校验 sortOrder 字段修改权
        requireDirectionPermission(type, direction);
        fieldAccess.requireEdit(type.getCategoryFieldResourceCode(), FIELD_SORT_ORDER);

        // 按主键升序一次锁定当前节点与相邻节点，防止并发互换产生死锁
        List<Long> pairIds = collectSortedUniqueIds(input.getId(), input.getAdjacentId());
        Map<Long, PartnerCategoryEntity> lockedPair = lockNodesAsMap(type, pairIds);
        PartnerCategoryEntity current = lockedPair.get(input.getId());
        PartnerCategoryEntity adjacent = lockedPair.get(input.getAdjacentId());
        if (current == null || adjacent == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "分类不存在或不属于当前分类树",
                    "changeOrder", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())
                || !Objects.equals(adjacent.getVersion(), input.getAdjacentVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "分类已变更，请刷新后重试",
                    "changeOrder", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getParentId(), adjacent.getParentId())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "两项不属于同一上级分类，请刷新后重试",
                    "changeOrder", String.valueOf(input.getId()));
        }
        // 开放应用不得通过与本地节点交换顺序间接改写其他来源的分类。
        checkOpenWrite(current, "changeOrder");
        checkOpenWrite(adjacent, "changeOrder");

        // 按当前真实展示顺序锁定同级全部有效分类
        List<PartnerCategoryEntity> siblings = super.baseMapper.lockSiblings(type.getValue(), current.getParentId());
        int currentIndex = indexOfCategory(siblings, current.getId());
        if (currentIndex < 0) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "分类不存在或已被移除",
                    "changeOrder", String.valueOf(current.getId()));
        }
        // 核对移动边界与客户端传入相邻项的真实相邻性
        boolean movingUp = DIRECTION_UP.equals(direction);
        if (movingUp && currentIndex == 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已在同级最前，无法继续上移",
                    "changeOrder", String.valueOf(current.getId()));
        }
        if (!movingUp && currentIndex == siblings.size() - 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已在同级最后，无法继续下移",
                    "changeOrder", String.valueOf(current.getId()));
        }
        int expectedAdjacentIndex = movingUp ? currentIndex - 1 : currentIndex + 1;
        if (!Objects.equals(siblings.get(expectedAdjacentIndex).getId(), adjacent.getId())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "同级顺序已变化，请刷新后重试",
                    "changeOrder", String.valueOf(current.getId()));
        }

        // 确定参与交换的前后下标：first 靠前，second 紧随其后
        int first = Math.min(currentIndex, expectedAdjacentIndex);
        int second = first + 1;
        Map<Long, Integer> targetSortOrders = computeSwappedSortOrders(siblings, first, second, current.getId());

        // 同序号排开时可能影响第三项，在首次写入前逐项复核开放应用来源限制。
        for (PartnerCategoryEntity sibling : siblings) {
            Integer nextOrder = targetSortOrders.get(sibling.getId());
            if (nextOrder != null && !Objects.equals(sibling.getSortOrder(), nextOrder)) {
                checkOpenWrite(sibling, "changeOrder");
            }
        }

        // 逐个按旧版本号持久化实际改变排序号的节点，任一行版本冲突整事务回滚
        for (PartnerCategoryEntity sibling : siblings) {
            Integer nextOrder = targetSortOrders.get(sibling.getId());
            if (nextOrder == null || Objects.equals(sibling.getSortOrder(), nextOrder)) {
                continue;
            }
            LambdaUpdateWrapper<PartnerCategoryEntity> wrapper = Wrappers.lambdaUpdate(PartnerCategoryEntity.class)
                    .eq(PartnerCategoryEntity::getId, sibling.getId())
                    .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                    .set(PartnerCategoryEntity::getSortOrder, nextOrder);
            persistWithOptimisticLock(sibling, wrapper, "changeOrder");
        }
        log.info("往来单位分类 - 调整同级顺序成功, categoryId: {}", current.getId());
    }

    /**
     * 逻辑删除当前分类身份下的叶子无引用节点，删后释放有效编码。
     *
     * <p>执行流程：步骤一 -> 校验动作允许字段（仅 id 与 version） ->
     * 步骤二 -> 按可信身份锁定目标节点并校验版本与来源保护 ->
     * 步骤三 -> 加锁检查是否存在下级分类或有效档案引用（含停用与多选非首位） ->
     * 步骤四 -> 复核会话并按旧版本号执行条件逻辑删除，核对影响行数。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param input 仅包含 {@code id} 与 {@code version} 的删除参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input) {
        validateIdentityAndActionFields(type, input, DELETE_ALLOWED_FIELDS, "delete");
        rejectUnexpectedBusinessFieldsForDelete(input);
        log.info("往来单位分类 - 删除分类, categoryId: {}", input.getId());

        // 锁定同身份有效节点并与挂靠分类/新建下级并发串行
        PartnerCategoryEntity current = lockSingleNode(type, input.getId(), input.getVersion(), "delete");
        // 本地仍须核验下级和引用，开放应用不得删除下发分类。
        checkOpenWrite(current, "delete");

        // 存在任一有效下级分类时拒绝删除，禁止级联删子树
        if (super.baseMapper.hasChildren(type.getValue(), current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该分类存在下级分类，无法删除",
                    "delete", String.valueOf(current.getId()));
        }
        // 存在任一有效档案引用（含停用档案与多选非首位）时拒绝删除
        if (super.baseMapper.hasReferences(current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该分类已被往来单位档案引用，无法删除",
                    "delete", String.valueOf(current.getId()));
        }

        // 写库前复核当前会话，按可信身份与旧版本号条件逻辑删除并递增版本
        RequestUtil.verifyCurrentSession();
        int affected = super.baseMapper.softDelete(
                type.getValue(), current.getId(), current.getVersion(),
                RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "分类状态已变更，请刷新后重试",
                    "delete", String.valueOf(current.getId()));
        }
        log.info("往来单位分类 - 删除分类成功, categoryId: {}", current.getId());
    }

    /**
     * 解析或逐级补建一/二/三级分类路径并返回末级分类主键，供供应商普通导入在同事务复用。
     *
     * <p>执行流程：步骤一 -> 校验身份非空并提取规整化后的三级名称与编码；任一级名称为空直接返回 null ->
     * 步骤二 -> 从一级根（parentId = null）开始逐级锁定同级有效节点按名称精确匹配 ->
     * 步骤三 -> 同级多条同名抛歧义异常；唯一命中时核对未撞他项编码并保留原编码复用 ->
     * 步骤四 -> 未命中时校验新建操作权、字段修改权、编码长度及整树唯一性后插入新节点 ->
     * 步骤五 -> 三级全部解析或补建完成后返回第三级主键。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param names 一/二/三级分类名称列表
     * @param codes 一/二/三级分类编码列表，可为空或部分为空
     * @return 解析或新建得到的第三级分类主键；路径不完整时返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long resolveOrCreatePath(PartnerArchiveEnum type, List<String> names, List<String> codes) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类身份不能为空", "resolveOrCreatePath", "null");
        }
        if (names == null || names.size() < IMPORT_PATH_DEPTH) {
            return null;
        }
        // 提取并规整化三级名称与可选三级编码；仅三级名称均非空时才解析或补建
        String[] normalizedNames = new String[IMPORT_PATH_DEPTH];
        String[] normalizedCodes = new String[IMPORT_PATH_DEPTH];
        for (int level = 0; level < IMPORT_PATH_DEPTH; level++) {
            normalizedNames[level] = StringUtils.stripToNull(names.get(level));
            if (normalizedNames[level] == null) {
                return null;
            }
            if (codes != null && level < codes.size()) {
                normalizedCodes[level] = StringUtils.stripToNull(codes.get(level));
            }
        }
        log.info("往来单位分类 - 解析导入三级路径, categoryType: {}", type.name());

        // 逐级从一级分类（parentId = null）向下解析复用或补建节点
        Long parentId = null;
        for (int level = 0; level < IMPORT_PATH_DEPTH; level++) {
            String levelName = normalizedNames[level];
            String levelCode = normalizedCodes[level];
            List<PartnerCategoryEntity> siblings = super.baseMapper.lockSiblings(type.getValue(), parentId);
            List<PartnerCategoryEntity> matched = new ArrayList<>();
            for (PartnerCategoryEntity sibling : siblings) {
                if (levelName.equals(sibling.getName())) {
                    matched.add(sibling);
                }
            }
            if (matched.size() > 1) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "第" + (level + 1) + "级分类存在同名节点，无法唯一匹配", "resolveOrCreatePath", type.name());
            }
            if (matched.size() == 1) {
                PartnerCategoryEntity existing = matched.get(0);
                // 唯一命中复用已有节点并保留原编码不改；若导入指定了编码则核对不与整树其他节点同码异项
                if (levelCode != null && !levelCode.equals(existing.getCode())) {
                    PartnerCategoryEntity conflict = findActiveByCode(type, levelCode);
                    if (conflict != null && !Objects.equals(conflict.getId(), existing.getId())) {
                        throw businessError(UserErrorCode.ALREADY_EXIST,
                                "第" + (level + 1) + "级分类编码已被其他分类占用", "resolveOrCreatePath", type.name());
                    }
                }
                parentId = existing.getId();
                continue;
            }

            // 未命中既有节点时执行补建：先验分类新建操作权与所需字段修改权
            requireCategoryCreatePermission(type);
            String resourceCode = type.getCategoryFieldResourceCode();
            fieldAccess.requireEdit(resourceCode, FIELD_NAME);
            if (parentId != null) {
                fieldAccess.requireEdit(resourceCode, FIELD_PARENT_ID);
            }

            // 保留同名复用的原编码，仅在确需补建节点时分配新编码。
            if (levelName.length() > NAME_MAX_LENGTH) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "第" + (level + 1) + "级分类名称最多 " + NAME_MAX_LENGTH + " 个字符",
                        "resolveOrCreatePath", type.name());
            }
            if (levelCode != null && levelCode.length() > CODE_MAX_LENGTH) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "第" + (level + 1) + "级分类编码最多 " + CODE_MAX_LENGTH + " 个字符",
                        "resolveOrCreatePath", type.name());
            }
            // 同码异项拦截：整树内已有其他节点占用该编码则立即报错
            String actualCode = codeForCreate(type, levelCode);
            if (findActiveByCode(type, actualCode) != null) {
                throw businessError(UserErrorCode.ALREADY_EXIST,
                        "第" + (level + 1) + "级分类编码已被其他分类占用", "resolveOrCreatePath", type.name());
            }

            // 构造新分类节点并追加到当前同级末尾
            PartnerCategoryEntity created = new PartnerCategoryEntity();
            created.setCategoryType(type.getValue());
            created.setParentId(parentId);
            created.setCode(actualCode);
            created.setName(levelName);
            created.setSortOrder(computeAppendSortOrder(siblings, 0));
            created.setVersion(0);
            created.setDeleted(DeletedEnum.NOT_DELETED.getValue());

            // 写库前复核会话并持久化，唯一键并发冲突转为业务异常
            RequestUtil.verifyCurrentSession();
            try {
                super.save(created);
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("往来单位分类 - 导入路径补建触发编码冲突, categoryType: {}", type.name(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "分类编码已被其他分类占用");
            }
            parentId = created.getId();
        }
        return parentId;
    }

    /**
     * 取得新节点编码。手填旧码先核对当前树的字段修改权，缺码时按可信身份走通用单号。
     *
     * @param type 由业务入口确定的分类身份
     * @param code 已去除首尾空白的手填编码，未填写时为 null
     * @return 用于整树查重及保存的分类编码
     */
    private String codeForCreate(PartnerArchiveEnum type, String code) {
        if (code != null) {
            fieldAccess.requireEdit(type.getCategoryFieldResourceCode(), FIELD_CODE);
            return code;
        }
        return numbers.generateOrderNo(type == PartnerArchiveEnum.FACTORY
                ? BizOrderTypeEnum.PARTNER_FACTORY_CATEGORY : BizOrderTypeEnum.PARTNER_SUPPLIER_CATEGORY);
    }

    /**
     * 查询指定分类节点及其全部有效后代主键列表（含自身）。
     *
     * <p>执行流程：步骤一 -> 校验身份与主键非空 ->
     * 步骤二 -> 核实根节点属于当前分类身份且有效，不存在返回空列表 ->
     * 步骤三 -> 合并自身主键与递归后代主键列表返回。</p>
     *
     * @param type   可信往来单位身份枚举
     * @param rootId 起始分类主键标识
     * @return 含自身在内的有效分类主键列表
     */
    @Override
    public List<Long> querySubtreeIds(PartnerArchiveEnum type, Long rootId) {
        if (type == null || rootId == null) {
            return List.of();
        }
        // 校验起始节点存在且归属当前可信分类身份，防止跨树探测
        boolean exists = super.lambdaQuery()
                .select(PartnerCategoryEntity::getId)
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                .eq(PartnerCategoryEntity::getId, rootId)
                .exists();
        if (!exists) {
            return List.of();
        }
        // 组合自身与递归有效后代主键，供档案列表按父类筛选含下级使用
        List<Long> descendants = super.baseMapper.selectDescendantIds(type.getValue(), rootId);
        List<Long> result = new ArrayList<>(1 + (descendants == null ? 0 : descendants.size()));
        result.add(rootId);
        if (descendants != null) {
            result.addAll(descendants);
        }
        return result;
    }

    /**
     * 校验分类身份、入参定位及请求体仅包含本动作允许的字段白名单。
     *
     * <p>执行流程：步骤一 -> 校验身份、入参、主键与版本号非空 ->
     * 步骤二 -> 若存在请求体提交属性追踪集合，逐个核验均落在动作允许白名单内，越界抛 30001。</p>
     *
     * @param type          可信分类身份
     * @param input         更新类请求参数
     * @param allowedFields 当前动作允许提交的属性白名单
     * @param action        动作标识
     */
    private void validateIdentityAndActionFields(PartnerArchiveEnum type,
                                                 PartnerCategoryUpdateDTO input,
                                                 Set<String> allowedFields,
                                                 String action) {
        if (type == null || input == null || input.getId() == null || input.getVersion() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类定位与版本号不能为空", action, "null");
        }
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted != null) {
            for (String property : submitted) {
                if (!allowedFields.contains(property)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "当前操作不支持提交字段：" + property,
                            action, String.valueOf(input.getId()));
                }
            }
        }
    }

    /**
     * 拒绝直接构造对象调用移动接口时夹带的非移动业务或调序字段。
     *
     * <p>执行流程：步骤一 -> 检查名称、译名、ERP 映射、排序号及调序定位参数均为空，否则抛参数异常。</p>
     *
     * @param input 移动请求参数
     */
    private void rejectUnexpectedBusinessFieldsForMove(PartnerCategoryUpdateDTO input) {
        if (input.getCode() != null || input.getName() != null || input.getNameTw() != null || input.getNameEn() != null
                || input.getNameVi() != null || input.getNameJa() != null || input.getErpMappingId() != null
                || input.getCustomized() != null || input.getIndustryCode() != null || input.getRemark() != null
                || input.getSortOrder() != null || input.getAdjacentId() != null
                || input.getAdjacentVersion() != null || input.getDirection() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动分类仅允许传入分类 ID、版本号和目标上级分类",
                    "move", String.valueOf(input.getId()));
        }
    }

    /**
     * 拒绝直接构造对象调用调序接口时夹带的非调序业务字段。
     *
     * <p>执行流程：步骤一 -> 检查上级与普通编辑字段均为空，否则抛参数异常。</p>
     *
     * @param input 调序请求参数
     */
    private void rejectUnexpectedBusinessFieldsForOrder(PartnerCategoryUpdateDTO input) {
        if (input.getParentId() != null || input.getCode() != null || input.getName() != null || input.getNameTw() != null
                || input.getNameEn() != null || input.getNameVi() != null || input.getNameJa() != null
                || input.getErpMappingId() != null
                || input.getCustomized() != null || input.getIndustryCode() != null || input.getRemark() != null || input.getSortOrder() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "调整顺序仅允许传入当前项、相邻项定位与方向",
                    "changeOrder", String.valueOf(input.getId()));
        }
    }

    /**
     * 拒绝直接构造对象调用删除接口时夹带的任何业务或调序字段。
     *
     * <p>执行流程：步骤一 -> 检查除 id 与 version 外的所有属性均为空，否则抛参数异常。</p>
     *
     * @param input 删除请求参数
     */
    private void rejectUnexpectedBusinessFieldsForDelete(PartnerCategoryUpdateDTO input) {
        if (input.getParentId() != null || input.getCode() != null || input.getName() != null || input.getNameTw() != null
                || input.getNameEn() != null || input.getNameVi() != null || input.getNameJa() != null
                || input.getErpMappingId() != null
                || input.getCustomized() != null || input.getIndustryCode() != null || input.getRemark() != null || input.getSortOrder() != null
                || input.getAdjacentId() != null || input.getAdjacentVersion() != null || input.getDirection() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "删除分类仅允许传入分类 ID 和版本号",
                    "delete", String.valueOf(input.getId()));
        }
    }

    /**
     * 按可信身份锁定单个有效分类并校验期望乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 调用 lockNodes 锁行，未命中抛出 DATA_NOT_EXIST ->
     * 步骤二 -> 比对版本号，不一致抛出 AUTHORIZATION_CONFLICT 后返回实体。</p>
     *
     * @param type            可信分类身份
     * @param id              目标分类主键
     * @param expectedVersion 期望版本号
     * @param action          操作标识
     * @return 已锁定的有效分类实体
     */
    private PartnerCategoryEntity lockSingleNode(PartnerArchiveEnum type, Long id, Integer expectedVersion, String action) {
        List<PartnerCategoryEntity> locked = super.baseMapper.lockNodes(type.getValue(), List.of(id));
        if (locked.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "分类不存在或不属于当前分类树", action, String.valueOf(id));
        }
        PartnerCategoryEntity entity = locked.get(0);
        if (!Objects.equals(entity.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "分类已变更，请刷新后重试", action, String.valueOf(id));
        }
        return entity;
    }

    /**
     * 按主键升序批量锁定同身份有效分类并构建主键索引映射。
     *
     * <p>执行流程：步骤一 -> 调用 DAO lockNodes 加锁 -> 步骤二 -> 装入主键映射表返回。</p>
     *
     * @param type 可信分类身份
     * @param ids  已升序去重的主键列表
     * @return 主键到已锁定实体的映射
     */
    private Map<Long, PartnerCategoryEntity> lockNodesAsMap(PartnerArchiveEnum type, List<Long> ids) {
        List<PartnerCategoryEntity> rows = super.baseMapper.lockNodes(type.getValue(), ids);
        Map<Long, PartnerCategoryEntity> result = new HashMap<>(rows.size() * 2);
        for (PartnerCategoryEntity row : rows) {
            result.put(row.getId(), row);
        }
        return result;
    }

    /**
     * 沿目标上级节点逐级向上锁定整条祖先链直至根层，阻止并发删除祖先或并发互移形成环。
     *
     * <p>执行流程：步骤一 -> 初始化访问集合包含待移动节点自身与目标上级 ->
     * 步骤二 -> 顺着 parentId 向上逐级锁定未锁祖先节点，命中自身或重复节点报环错，缺失报上级不存在。</p>
     *
     * @param type          可信分类身份
     * @param movingId      待移动分类主键，新建时为空
     * @param targetParent  已锁定的目标上级节点
     * @param lockedMap     当前事务内已锁定的节点映射
     */
    private void verifyAndLockAncestorChain(PartnerArchiveEnum type,
                                            Long movingId,
                                            PartnerCategoryEntity targetParent,
                                            Map<Long, PartnerCategoryEntity> lockedMap) {
        // 访问集合预先纳入待移动节点自身与目标上级，统一拦截任意深度环路
        Set<Long> visited = new HashSet<>();
        if (movingId != null) visited.add(movingId);
        visited.add(targetParent.getId());

        // 区分新增与移动，定位异常时不泄露上级分类名称。
        String action = movingId == null ? "create" : "move";
        // 已经锁定目标上级，从其上一级继续检查。
        Long cursor = targetParent.getParentId();
        while (cursor != null) {
            // 已访问的祖先意味着回到了本分类或已有路径中的其他节点。
            if (!visited.add(cursor)) {
                throw businessError(UserErrorCode.PARAM_ERROR, movingId == null ? "上级分类路径存在循环" : "不能将分类移动到自身或其下级分类",
                        action, String.valueOf(cursor));
            }
            PartnerCategoryEntity ancestor = lockedMap.get(cursor);
            if (ancestor == null) {
                List<PartnerCategoryEntity> newlyLocked = super.baseMapper.lockNodes(type.getValue(), List.of(cursor));
                if (newlyLocked.isEmpty()) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标上级分类路径已失效，请刷新后重试",
                            action, String.valueOf(cursor));
                }
                ancestor = newlyLocked.get(0);
                lockedMap.put(ancestor.getId(), ancestor);
            }
            cursor = ancestor.getParentId();
        }
    }

    /**
     * 计算交换同级相邻两项（{@code first} 与 {@code second}）后受影响节点的目标排序号映射。
     *
     * <p>执行流程：步骤一 -> 若两项序号严格递增且与各自前后邻居无并列，则仅直接交换这两项排序号 ->
     * 步骤二 -> 存在并列同序号时，从并列起始位置按显示顺序顺延排开冲突区间，随后交换两项的目标序号并返回映射。</p>
     *
     * @param siblings 按当前显示顺序排列的同级有效节点集合
     * @param first    交换对中靠前节点下标
     * @param second   交换对中靠后节点下标（等于 {@code first + 1}）
     * @param targetId 当前操作节点主键，用于错误日志定位
     * @return 节点主键到目标排序号的映射
     */
    private Map<Long, Integer> computeSwappedSortOrders(List<PartnerCategoryEntity> siblings,
                                                        int first,
                                                        int second,
                                                        Long targetId) {
        PartnerCategoryEntity firstNode = siblings.get(first);
        PartnerCategoryEntity secondNode = siblings.get(second);
        int firstOrder = firstNode.getSortOrder();
        int secondOrder = secondNode.getSortOrder();

        // 判断交换对是否与周围节点完全无并列：无并列时仅交换两项原序号，不波及其他节点
        boolean noLeftTie = first == 0 || siblings.get(first - 1).getSortOrder() < firstOrder;
        boolean noRightTie = second == siblings.size() - 1 || secondOrder < siblings.get(second + 1).getSortOrder();
        if (firstOrder < secondOrder && noLeftTie && noRightTie) {
            Map<Long, Integer> swapped = new HashMap<>(4);
            swapped.put(firstNode.getId(), secondOrder);
            swapped.put(secondNode.getId(), firstOrder);
            return swapped;
        }

        // 存在同序号并列时，向前追溯同值并列起点并按当前显示顺序计算严格递增的局部基序号
        int start = first;
        while (start > 0 && Objects.equals(siblings.get(start - 1).getSortOrder(), firstOrder)) {
            start--;
        }

        List<Long> normalized = new ArrayList<>();
        int stop = start;
        long previous = -1L;
        for (int index = start; index < siblings.size(); index++) {
            long currentOrder = siblings.get(index).getSortOrder();
            if (index > second && currentOrder > previous) {
                break;
            }
            long nextOrder = index == start ? currentOrder : Math.max(currentOrder, previous + 1L);
            if (nextOrder > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同级排序号已达上限，请先调低排序号",
                        "changeOrder", String.valueOf(targetId));
            }
            normalized.add(nextOrder);
            previous = nextOrder;
            stop = index;
        }

        // 在严格递增的局部基序号中仅交换 first 与 second 两项的目标序号
        Map<Long, Integer> targetOrders = new HashMap<>((stop - start + 1) * 2);
        for (int index = start; index <= stop; index++) {
            int offset = index - start;
            int assigned = normalized.get(offset).intValue();
            if (index == first) {
                assigned = normalized.get(second - start).intValue();
            } else if (index == second) {
                assigned = normalized.get(first - start).intValue();
            }
            targetOrders.put(siblings.get(index).getId(), assigned);
        }
        return targetOrders;
    }

    /**
     * 构造与入参更新对象运行时类型一致的原值更新 DTO，供 {@link FieldAccess#merge} 执行字段级合并校验。
     *
     * <p>执行流程：步骤一 -> 依据身份与入参类型实例化具体静态注册子类（加工厂或供应商） ->
     * 步骤二 -> 拷贝数据库最新原值中的定位与可编辑属性并返回。</p>
     *
     * @param type    可信分类身份
     * @param input   本次提交的更新对象
     * @param current 已锁定的最新数据库实体
     * @return 与 {@code input} 同运行时类型的原值 DTO
     */
    private PartnerCategoryUpdateDTO buildOriginalUpdateDto(PartnerArchiveEnum type,
                                                            PartnerCategoryUpdateDTO input,
                                                            PartnerCategoryEntity current) {
        PartnerCategoryUpdateDTO original;
        if (input instanceof PartnerFactoryCategoryUpdateDTO) {
            original = new PartnerFactoryCategoryUpdateDTO();
        } else if (input instanceof PartnerSupplierCategoryUpdateDTO) {
            original = new PartnerSupplierCategoryUpdateDTO();
        } else {
            original = type == PartnerArchiveEnum.FACTORY
                    ? new PartnerFactoryCategoryUpdateDTO()
                    : new PartnerSupplierCategoryUpdateDTO();
        }
        original.setId(current.getId());
        original.setVersion(current.getVersion());
        original.setParentId(current.getParentId());
        // 未传编码时沿用原值，避免仅变更名称时误清编码。
        original.setCode(current.getCode());
        original.setName(current.getName());
        original.setNameTw(current.getNameTw());
        original.setNameEn(current.getNameEn());
        original.setNameVi(current.getNameVi());
        original.setNameJa(current.getNameJa());
        original.setErpMappingId(current.getErpMappingId());
        original.setCustomized(current.getCustomized());
        original.setIndustryCode(current.getIndustryCode());
        original.setRemark(current.getRemark());
        original.setSortOrder(current.getSortOrder());
        return original;
    }

    /**
     * 使用带旧版本号的实体配合更新条件持久化分类改动，并复核当前会话与影响行数。
     *
     * <p>执行流程：步骤一 -> 构造仅含旧 version 的空主键补丁实体 ->
     * 步骤二 -> 复核当前会话并调用父类 update 触发 @Version 乐观锁与自动填充 ->
     * 步骤三 -> 更新返回 false 时抛出 AUTHORIZATION_CONFLICT。</p>
     *
     * @param current 已锁定的原分类实体
     * @param wrapper 包含定位条件与变更列的更新包装器
     * @param action  操作标识
     */
    private void persistWithOptimisticLock(PartnerCategoryEntity current,
                                           LambdaUpdateWrapper<PartnerCategoryEntity> wrapper,
                                           String action) {
        PartnerCategoryEntity patch = new PartnerCategoryEntity();
        patch.setVersion(current.getVersion());
        // 写库前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        if (!super.update(patch, wrapper)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "分类已变更，请刷新后重试",
                    action, String.valueOf(current.getId()));
        }
    }

    /**
     * 控制开放应用对下发分类的写入，管理端沿用分类操作、字段及版本校验。
     *
     * <p>执行流程：读取锁定行的来源 -> 开放应用改写下发分类时拒绝，其他情况继续原动作。</p>
     *
     * @param entity 目标分类实体
     * @param action 操作标识
     * @throws BusinessException 开放应用试图改写下发分类时拒绝
     */
    private void checkOpenWrite(PartnerCategoryEntity entity, String action) {
        // 即使下发记录仅保留一个来源标识，也按往来单位统一规则核验调用身份。
        if (PartnerArchiveService.blocksOpenWrite(entity.getSourceTenantId(), entity.getSourceId())) {
            // 拒绝时仅以分类主键定位，不输出来源值。
            throw businessError(UserErrorCode.NO_PERMISSION, "开放应用不能修改外部下发的分类",
                    action, String.valueOf(entity.getId()));
        }
    }

    /**
     * 按方向精准核验同级上移或下移操作权限（超级管理员豁免）。
     *
     * <p>执行流程：步骤一 -> 按身份与方向解析精准操作权限码 ->
     * 步骤二 -> 委托统一权限检查，缺失则抛出 NO_PERMISSION。</p>
     *
     * @param type      可信分类身份
     * @param direction 调序方向（up 或 down）
     */
    private void requireDirectionPermission(PartnerArchiveEnum type, String direction) {
        String permission;
        if (type == PartnerArchiveEnum.FACTORY) {
            permission = DIRECTION_UP.equals(direction) ? PERM_FACTORY_UP : PERM_FACTORY_DOWN;
        } else {
            permission = DIRECTION_UP.equals(direction) ? PERM_SUPPLIER_UP : PERM_SUPPLIER_DOWN;
        }
        requireOperationPermission(permission, "changeOrder");
    }

    /**
     * 校验当前请求具备对应身份的分类新建操作权限（超级管理员豁免）。
     *
     * <p>执行流程：步骤一 -> 解析本身份新建操作权限码 -> 步骤二 -> 委托统一操作权限校验。</p>
     *
     * @param type 可信分类身份
     */
    private void requireCategoryCreatePermission(PartnerArchiveEnum type) {
        String permission = type == PartnerArchiveEnum.FACTORY ? PERM_FACTORY_CREATE : PERM_SUPPLIER_CREATE;
        requireOperationPermission(permission, "resolveOrCreatePath");
    }

    /**
     * 核验当前请求用户具备指定操作权限码（超级管理员沿用系统规则豁免）。
     *
     * <p>执行流程：步骤一 -> 超级管理员直接放行 ->
     * 步骤二 -> 读取当前请求权限列表，未命中目标权限码时抛出 NO_PERMISSION。</p>
     *
     * @param permissionCode 目标操作权限码
     * @param action         当前业务动作标识
     */
    private void requireOperationPermission(String permissionCode, String action) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getPermissionList() == null
                || !permission.getPermissionList().contains(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少执行此操作的权限", action, permissionCode);
        }
    }

    /**
     * 通过共用档案配置服务读取当前企业是否启用多语言配置。
     *
     * <p>执行流程：步骤一 -> 调用 partnerArchiveService.queryConfiguration(type, true) ->
     * 步骤二 -> 返回生效的 useIntl 布尔值（未启用默认 false）。</p>
     *
     * @param type 可信分类身份
     * @return 已启用多语言返回 {@code true}
     */
    private boolean isUseIntlEnabled(PartnerArchiveEnum type) {
        PartnerConfigurationVO configuration = partnerArchiveService.queryConfiguration(type, true);
        return configuration != null && Boolean.TRUE.equals(configuration.getUseIntl());
    }

    /**
     * 判断四个多语言字段是否存在任意非空值。
     *
     * <p>执行流程：步骤一 -> 依次判断四语文本是否任一非空并返回布尔结果。</p>
     *
     * @param nameTw 繁体中文名
     * @param nameEn 英文名
     * @param nameVi 越南语名
     * @param nameJa 日文名
     * @return 任一译名非空返回 {@code true}
     */
    private boolean hasAnyTranslation(String nameTw, String nameEn, String nameVi, String nameJa) {
        return nameTw != null || nameEn != null || nameVi != null || nameJa != null;
    }

    /**
     * 按可信分类身份和精确编码查询有效分类记录。
     *
     * <p>执行流程：步骤一 -> 按分类身份与编码查询有效记录并返回单条实体或 null。</p>
     *
     * @param type 可信分类身份
     * @param code 规范化后的分类编码
     * @return 命中的有效分类实体；未命中返回 {@code null}
     */
    private PartnerCategoryEntity findActiveByCode(PartnerArchiveEnum type, String code) {
        return super.lambdaQuery()
                .select(PartnerCategoryEntity::getId, PartnerCategoryEntity::getCode)
                .eq(PartnerCategoryEntity::getCategoryType, type.getValue())
                .eq(PartnerCategoryEntity::getCode, code)
                .one();
    }

    /**
     * 仅对相对原值发生变化的文本属性执行首尾去空白与空串转 null 归一化。
     *
     * <p>执行流程：步骤一 -> 若候选值与原值相等则原样返回 ->
     * 步骤二 -> 否则执行 stripToNull 并返回。</p>
     *
     * @param original  数据库原值
     * @param candidate 合并后候选值
     * @return 归一化后的目标值
     */
    private String normalizeChanged(String original, String candidate) {
        if (Objects.equals(original, candidate)) {
            return original;
        }
        return StringUtils.stripToNull(candidate);
    }

    /**
     * 计算移动或补建节点追加到目标同级末尾时的排序号。
     *
     * <p>执行流程：步骤一 -> 目标同级为空时返回 fallbackSortOrder ->
     * 步骤二 -> 否则取同级最大排序号加 1（触及整型上限时回退为最大排序号）。</p>
     *
     * @param siblings          目标同级有效节点列表
     * @param fallbackSortOrder 目标同级为空时的默认排序号
     * @return 分配给目标节点的非负排序号
     */
    private int computeAppendSortOrder(List<PartnerCategoryEntity> siblings, Integer fallbackSortOrder) {
        if (siblings == null || siblings.isEmpty()) {
            return fallbackSortOrder == null || fallbackSortOrder < 0 ? 0 : fallbackSortOrder;
        }
        int maxSortOrder = 0;
        for (PartnerCategoryEntity sibling : siblings) {
            if (sibling.getSortOrder() != null && sibling.getSortOrder() > maxSortOrder) {
                maxSortOrder = sibling.getSortOrder();
            }
        }
        return maxSortOrder == Integer.MAX_VALUE ? Integer.MAX_VALUE : maxSortOrder + 1;
    }

    /**
     * 收集非空主键并按升序去重，用于统一多行加锁顺序防死锁。
     *
     * <p>执行流程：步骤一 -> 过滤空主键并去重 -> 步骤二 -> 按主键自然升序排序后返回。</p>
     *
     * @param first  第一个主键
     * @param second 第二个主键，可为空
     * @return 升序去重后的主键列表
     */
    private List<Long> collectSortedUniqueIds(Long first, Long second) {
        Set<Long> set = new LinkedHashSet<>();
        if (first != null) {
            set.add(first);
        }
        if (second != null) {
            set.add(second);
        }
        List<Long> sorted = new ArrayList<>(set);
        sorted.sort(Comparator.naturalOrder());
        return sorted;
    }

    /**
     * 在同级列表中查找指定主键的索引位置。
     *
     * <p>执行流程：步骤一 -> 线性遍历同级节点比对主键，命中返回下标，未命中返回 -1。</p>
     *
     * @param siblings 同级节点列表
     * @param id       目标主键
     * @return 节点下标；未找到返回 {@code -1}
     */
    private int indexOfCategory(List<PartnerCategoryEntity> siblings, Long id) {
        for (int index = 0; index < siblings.size(); index++) {
            if (Objects.equals(siblings.get(index).getId(), id)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * 统一按日志规范记录错误日志并构造业务异常，确保日志不输出敏感业务原值。
     *
     * <p>执行流程：步骤一 -> 构造 BusinessException ->
     * 步骤二 -> 按统一格式打印 error 日志后返回异常供调用点抛出。</p>
     *
     * @param errorCode 错误码
     * @param message   面向用户的公开提示
     * @param action    当前操作名
     * @param keyValue  单个定位关键参数值
     * @return 构造完成的业务异常
     */
    private BusinessException businessError(UserErrorCode errorCode, String message, String action, String keyValue) {
        BusinessException exception = new BusinessException(errorCode, message);
        log.error("往来单位分类 - {}, target: {}", action, keyValue, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}
