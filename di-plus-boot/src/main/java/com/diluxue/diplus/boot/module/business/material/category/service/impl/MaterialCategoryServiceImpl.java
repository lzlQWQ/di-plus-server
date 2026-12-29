package com.diluxue.diplus.boot.module.business.material.category.service.impl;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.query.MaterialCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 物料分类服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialCategoryServiceImpl extends ServiceImpl<MaterialCategoryDao, MaterialCategoryEntity> implements MaterialCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;

    @Resource
    private ApsNodeDao apsNodeDao;


    private final FieldAccess fields;
    private final DictDataDao dictionaries;
    private final BizNoUtil numbers;
    private final MaterialOverageControlDao materialOverageControlDao;

    /** 同级移动总是按完整同级列表定位。重号时按交换后的稳定顺序整理同级序号。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "同级移动物料分类")
    public void updatePosition(MaterialCategoryUpdateDTO.Position input) {
        // 不允许通过排序变相查看隐藏的父级关系或排序值。
        fields.requireEdit("materialCategory", "sortOrder");
        check(fields.canView("materialCategory", "parentId"), "缺少上级分类查看权");
        // 使用当前读锁定选定行，再按与分类树一致的顺序锁定同级。
        var row = lock(input.getId(), input.getVersion());
        var parent = row.getParentId();
        var siblings = super.lambdaQuery()
                .eq(parent != null, MaterialCategoryEntity::getParentId, parent)
                .isNull(parent == null, MaterialCategoryEntity::getParentId)
                .orderByAsc(MaterialCategoryEntity::getSortOrder)
                .orderByDesc(MaterialCategoryEntity::getCreateTime, MaterialCategoryEntity::getId)
                .last("FOR UPDATE").list();
        // 先核对版本和边界，防止选择被并发移动的节点。
        int current = siblings.stream().map(MaterialCategoryEntity::getId).toList().indexOf(input.getId());
        check(current >= 0 && input.getVersion().equals(siblings.get(current).getVersion()), "分类已变化，请刷新");
        int next = current + ("UP".equals(input.getDirection()) ? -1 : 1);
        check(next >= 0 && next < siblings.size(), "已经位于同级边界");
        // 排序值全不重复时仅对调两条。存在重号则必须消除同值排序的创建时间干扰。
        boolean tied = siblings.stream().map(MaterialCategoryEntity::getSortOrder).distinct().count() != siblings.size();
        var positions = siblings.stream().map(MaterialCategoryEntity::getSortOrder).toList();
        java.util.Collections.swap(siblings, current, next);
        for (int index = 0; index < siblings.size(); index++) {
            // 仅对有变更的同级节点递增版本。子树的父级关系和内部排序不变。
            var node = siblings.get(index);
            int order = tied ? index + 1 : positions.get(index);
            if (node.getSortOrder() != order) {
                persist(node, new MaterialCategoryEntity(), Wrappers.lambdaUpdate(MaterialCategoryEntity.class)
                        .eq(MaterialCategoryEntity::getId, node.getId()).set(MaterialCategoryEntity::getSortOrder, order));
            }
        }
    }
    /**
     * 分页查询物料分类。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<MaterialCategoryVO> queryPage(MaterialCategoryQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("物料分类 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<MaterialCategoryEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "materialCategory", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 按条件查询物料分类。
     *
     * 执行流程：步骤一 -> 构造过滤及范围 -> 步骤二 -> 按档案顺序返回受控视图。
     *
     * @param query 业务筛选条件
     * @return 筛选后的有序列表
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public List<MaterialCategoryVO> queryList(MaterialCategoryQueryDTO query) {
        // 只记录调用者，避免记录业务搜索词。
        log.info("物料分类 - 条件列表, userId: {}", RequestUtil.getRequestUserId());
        // 完整列表用于树形导航或多行选取，不允许越过当前范围。
        return views(super.list(pageFields.restrict(query.toWrapper(), "materialCategory", query.getExtensionFilter())), false);
    }

    /**
     * 查询物料分类详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public MaterialCategoryVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("物料分类 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        MaterialCategoryEntity row = super.lambdaQuery().eq(MaterialCategoryEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换物料分类视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<MaterialCategoryVO> views(List<MaterialCategoryEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<MaterialCategoryVO> result = BeanUtil.copyList(rows, MaterialCategoryVO.class);
        auditUsers.fillAuditNames(result, "materialCategory", detail);
        return result;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private MaterialCategoryEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(MaterialCategoryEntity row) {
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setNameTw(StringUtils.stripToNull(row.getNameTw()));
        row.setNameVi(StringUtils.stripToNull(row.getNameVi()));
        row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        // 统一分类编码的空白语义。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        // 统一分类名称的空白语义。
        row.setName(StringUtils.stripToNull(row.getName()));
        // 未指定排序号时采用新建默认值。
        if (row.getSortOrder() == null) row.setSortOrder(0);
        // 未指定免检时采用新建默认值。
        if (row.getInspectionFree() == null) row.setInspectionFree(false);
        // 统一备注的空白语义。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(MaterialCategoryAddDTO input) {
        var createdId = insertArchive(input);
        pageFields.save("materialCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：复用单笔建档的锁、归属和审计写入。 */
    private String insertArchive(MaterialCategoryAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("物料分类 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, MaterialCategoryEntity.class);
        // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
        row.setAutoCode(StringUtils.isBlank(row.getCode()));
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_CATEGORY));
        else row.setCode(row.getCode().strip());
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "分类编码或同级名称重复", null);
        }
        return row.getId().toString();
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(MaterialCategoryUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("物料分类 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, MaterialCategoryUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), MaterialCategoryEntity.class);
        // 自动编码只读，来源以锁定的数据库记录为准。
        if (Boolean.TRUE.equals(old.getAutoCode()) && !Objects.equals(old.getCode(), row.getCode())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "自动生成的编码不能修改");
        }
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(MaterialCategoryEntity.class).eq(MaterialCategoryEntity::getId, old.getId());
        var patch = new MaterialCategoryEntity();
        // 分类编码按合并结果比较。
        update.set(!Objects.equals(old.getCode(), row.getCode()), MaterialCategoryEntity::getCode, row.getCode());
        // 分类名称按合并结果比较。
        update.set(!Objects.equals(old.getName(), row.getName()), MaterialCategoryEntity::getName, row.getName());
        update.set(!Objects.equals(old.getNameEn(), row.getNameEn()), MaterialCategoryEntity::getNameEn, row.getNameEn());
        update.set(!Objects.equals(old.getNameTw(), row.getNameTw()), MaterialCategoryEntity::getNameTw, row.getNameTw());
        update.set(!Objects.equals(old.getNameVi(), row.getNameVi()), MaterialCategoryEntity::getNameVi, row.getNameVi());
        update.set(!Objects.equals(old.getNameJa(), row.getNameJa()), MaterialCategoryEntity::getNameJa, row.getNameJa());
        update.set(!Objects.equals(old.getQualifiedLine(), row.getQualifiedLine()), MaterialCategoryEntity::getQualifiedLine, row.getQualifiedLine());
        update.set(!Objects.equals(old.getWeaveType(), row.getWeaveType()), MaterialCategoryEntity::getWeaveType, row.getWeaveType());
        update.set(!Objects.equals(old.getInspectionMinutes(), row.getInspectionMinutes()), MaterialCategoryEntity::getInspectionMinutes, row.getInspectionMinutes());
        update.set(!Objects.equals(old.getReadyMaterials(), row.getReadyMaterials()), MaterialCategoryEntity::getReadyMaterials, row.getReadyMaterials());
        update.set(!Objects.equals(old.getSeasonal(), row.getSeasonal()), MaterialCategoryEntity::getSeasonal, row.getSeasonal());
        update.set(!Objects.equals(old.getFancyShape(), row.getFancyShape()), MaterialCategoryEntity::getFancyShape, row.getFancyShape());
        update.set(!Objects.equals(old.getSizeRuleType(), row.getSizeRuleType()), MaterialCategoryEntity::getSizeRuleType, row.getSizeRuleType());
        // 上级分类按合并结果比较。
        update.set(!Objects.equals(old.getParentId(), row.getParentId()), MaterialCategoryEntity::getParentId, row.getParentId());
        // 物料类型按合并结果比较。
        update.set(!Objects.equals(old.getKindId(), row.getKindId()), MaterialCategoryEntity::getKindId, row.getKindId());
        // 排序号按合并结果比较。
        update.set(!Objects.equals(old.getSortOrder(), row.getSortOrder()), MaterialCategoryEntity::getSortOrder, row.getSortOrder());
        // 免检按合并结果比较。
        update.set(!Objects.equals(old.getInspectionFree(), row.getInspectionFree()), MaterialCategoryEntity::getInspectionFree, row.getInspectionFree());
        // 保质期（天）按合并结果比较。
        update.set(!Objects.equals(old.getShelfLife(), row.getShelfLife()), MaterialCategoryEntity::getShelfLife, row.getShelfLife());
        // 备注按合并结果比较。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), MaterialCategoryEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("materialCategory", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 检查引用或生效条件 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(MaterialCategoryUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("物料分类 - 启停, id: {}", input.getId());
        fields.requireEdit("materialCategory", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 停用前检查引用，启用前重新校验依赖。
        if (input.getDisabledFlag()) {
            requireUnused(row);
        } else {
            validate(row, row);
        }
        persist(row, new MaterialCategoryEntity(), Wrappers.lambdaUpdate(MaterialCategoryEntity.class).eq(MaterialCategoryEntity::getId, row.getId())
                .eq(MaterialCategoryEntity::getDisabledFlag, row.getDisabledFlag()).set(MaterialCategoryEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定可见记录 -> 排除引用（含生产节点面辅料分类引用） -> 在范围内按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(MaterialCategoryUpdateDTO input) {
        // 删除与停用复用基础引用校验，生产节点引用仅拦截删除与改类，不阻断停用保留历史关联。
        log.info("物料分类 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        requireUnused(row);
        check(apsNodeDao == null || !apsNodeDao.existsByMaterialCategoryId(row.getId()),
                "该物料分类已被生产节点引用，请先解除引用后再删除");
        persist(row, new MaterialCategoryEntity(), Wrappers.lambdaUpdate(MaterialCategoryEntity.class).eq(MaterialCategoryEntity::getId, row.getId())
                .set(MaterialCategoryEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(MaterialCategoryEntity current, MaterialCategoryEntity patch, LambdaUpdateWrapper<MaterialCategoryEntity> update) {
        // 乐观锁、审计字段与 JSON 类型处理器由带实体更新触发。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "分类编码或同级名称重复", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /** 校验层级并锁定父链。执行流程：核对字典 -> 沿父链向上检查循环和类型 -> 检查已引用分类。 */
    private void validate(MaterialCategoryEntity row, MaterialCategoryEntity old) {
        // 分类只可引用有效物料类型。
        check(dictionaries.lockActiveLabel("material_kind", row.getKindId()) != null, "请选择有效的物料类型");
        // 分类编辑、导入和物料写入共用同一条父链检查。
        validatePath(row);
        // 变更类型会使已关联的下级、档案及生产节点失去原有面辅料语义。
        if (old != null && !old.getKindId().equals(row.getKindId())) {
            requireUnused(old);
            check(apsNodeDao == null || !apsNodeDao.existsByMaterialCategoryId(old.getId()),
                    "该物料分类已被生产节点引用，不能变更物料类型");
        }
    }

    /**
     * 检查拟保存分类或物料引用的整条路径。
     * 执行流程：登记起点 -> 沿父链锁定有效节点并核对类型 -> 到根结束，重复、断链、停用或跨类型立即拒绝。
     * @param row 分类编辑时使用合并后的新父级，关联录入时使用已锁定的分类
     * @throws BusinessException 路径不完整、成环或类型不一致
     */
    private void validatePath(MaterialCategoryEntity row) {
        // 已经过的节点，含当前分类，用以区分正常父子引用和闭环。
        Set<Long> visited = new HashSet<>();
        // 编辑时第一步就能拒绝将自身设为上级。
        visited.add(row.getId());
        // 根分类没有上级，逐层锁定防止并发移动。
        Long parent = row.getParentId();
        while (parent != null) {
            // 历史环可能出现在起点之外，不能只与当前分类比较。
            check(visited.add(parent), "分类父链存在循环，不能选择自身或下级");
            // 每次只锁定一层，避免深层分类递归调用或重复扫描。
            var ancestor = lockActive(parent);
            // 上下级业务类型必须一致。
            check(ancestor.getKindId().equals(row.getKindId()), "上下级物料类型必须一致");
            // 父级为空即已到达根节点。
            parent = ancestor.getParentId();
        }
    }

    /**
     * 物料建档、变更、批量移动及整档导入共用此入口。
     * 执行流程：锁定所选分类 -> 校验完整父链 -> 返回所选分类，任一节点无效即拒绝整个写入。
     * @param id 所选分类主键
     * @return 已核实路径的分类
     * @throws BusinessException 当前分类或上级不可用
     */
    @Override
    public MaterialCategoryEntity active(Long id) {
        // 物料不能通过引用已有下级绕过分类维护时的路径约束。
        var category = lockActive(id);
        // 停用、缺失、跨类型及成环祖先均阻断引用。
        validatePath(category);
        return category;
    }

    /**
     * 锁定单个分类节点。执行流程：当前读 -> 节点有效则返回，否则拒绝写入。
     * @param id 待核对节点
     * @return 当前有效分类
     * @throws BusinessException 分类不存在或已停用
     */
    private MaterialCategoryEntity lockActive(Long id) {
        // 事务内的当前读同时避免引用已经停用或刚删除的分类。
        var category = super.lambdaQuery().eq(MaterialCategoryEntity::getId, id).last("FOR UPDATE").one();
        // 不暴露失效上级的业务信息。
        check(category != null && !category.getDisabledFlag(), "分类不存在或已停用");
        return category;
    }

    /** 执行流程：检查下级、规则及档案 -> 存在引用时拒绝破坏关联。 */
    private void requireUnused(MaterialCategoryEntity row) {
        // 供货目录绑定属于实时引用，解除关联之前不可停用、删除或改变类型。
        check(!super.baseMapper.referenced(row.getId()), "该分类仍有下级或被物料、供货分类、质检方案、默认仓库规则引用");
        // 锁内反向拦截：存在未删除的物料超数控制规则引用时禁止删除或停用物料分类
        check(!materialOverageControlDao.existsByCategoryId(row.getId()),
                "该物料分类已被物料超数控制规则引用，请先解除引用后再操作");
    }
    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("物料分类 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 执行流程：按字典编码分流 -> 保护内置分类 -> 拒绝变更已引用的选项。 */
    @Override
    public void checkRemoval(String code, Long optionId) {
        // 字典服务持有原选项写锁，业务建档通过共享锁与之互斥。
        if (!"material_kind".equals(code)) return;
        check(optionId != null, "物料类型是物料基础字典，不能停用、删除或更换编码");
        check(!super.baseMapper.usesOption(optionId), "该物料类型已被引用，请先解除引用");
    }

    /** 执行流程：整批事务复核会话和引用，复用建档持久化步骤。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(java.util.List<MaterialCategoryAddDTO> rows) {
        for (var input : rows) {
            insertArchive(input);
        }
    }
}
