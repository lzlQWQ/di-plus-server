package com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.impl;

import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.entity.BasicDeliveryCategoryEntity;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
import java.util.Set;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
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
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.dao.BasicDeliveryCategoryDao;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.query.BasicDeliveryCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.entity.BasicDeliveryCategoryEntity;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 送货公司分类服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicDeliveryCategoryServiceImpl extends ServiceImpl<BasicDeliveryCategoryDao, BasicDeliveryCategoryEntity> implements BasicDeliveryCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;
    private final BizNoUtil numbers;

    /**
     * 分页查询送货公司分类。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicDeliveryCategoryVO> queryPage(BasicDeliveryCategoryQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("送货公司分类 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicDeliveryCategoryEntity> page = super.page(PageUtil.convert2PageQuery(query), scope(query));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询送货公司分类详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicDeliveryCategoryVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("送货公司分类 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicDeliveryCategoryEntity row = super.lambdaQuery().eq(BasicDeliveryCategoryEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换送货公司分类视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicDeliveryCategoryVO> views(List<BasicDeliveryCategoryEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicDeliveryCategoryVO> result = BeanUtil.copyList(rows, BasicDeliveryCategoryVO.class);
        fillReferences(result, detail);
        auditUsers.fillAuditNames(result, "basicDeliveryCategory", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicDeliveryCategoryEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicDeliveryCategoryEntity row) {
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增送货公司分类")
    public String create(BasicDeliveryCategoryAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("送货公司分类 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicDeliveryCategoryEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "编码或名称已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicDeliveryCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改送货公司分类")
    public void update(BasicDeliveryCategoryUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("送货公司分类 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicDeliveryCategoryUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicDeliveryCategoryEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicDeliveryCategoryEntity.class).eq(BasicDeliveryCategoryEntity::getId, old.getId());
        var patch = new BasicDeliveryCategoryEntity();
        if (fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode())) {
            update.set(BasicDeliveryCategoryEntity::getCode, row.getCode()).set(BasicDeliveryCategoryEntity::getAutoCode, false);
        }
        update.set(!Objects.equals(old.getName(), row.getName()), BasicDeliveryCategoryEntity::getName, row.getName());
        update.set(!Objects.equals(old.getParentId(), row.getParentId()), BasicDeliveryCategoryEntity::getParentId, row.getParentId());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicDeliveryCategory", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停送货公司分类")
    public void updateStatus(BasicDeliveryCategoryUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("送货公司分类 - 启停, id: {}", input.getId());
        fields.requireEdit("basicDeliveryCategory", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicDeliveryCategoryEntity(), Wrappers.lambdaUpdate(BasicDeliveryCategoryEntity.class).eq(BasicDeliveryCategoryEntity::getId, row.getId())
                .eq(BasicDeliveryCategoryEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicDeliveryCategoryEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定送货公司分类记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除送货公司分类")
    public void delete(BasicDeliveryCategoryUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("送货公司分类 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!baseMapper.referenced(row.getId()), "已有下级分类或送货公司引用，不能删除");
        persist(row, new BasicDeliveryCategoryEntity(), Wrappers.lambdaUpdate(BasicDeliveryCategoryEntity.class).eq(BasicDeliveryCategoryEntity::getId, row.getId())
                .set(BasicDeliveryCategoryEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicDeliveryCategoryEntity current, BasicDeliveryCategoryEntity patch, LambdaUpdateWrapper<BasicDeliveryCategoryEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "编码或名称已存在", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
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
        log.error("送货公司分类 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 未改动的历史关联原样保留。新选择以及主动清空均须有来源权限。 */
    private void validate(BasicDeliveryCategoryEntity row, BasicDeliveryCategoryEntity old) {
        if (old == null) {
            row.setAutoCode(row.getCode() == null);
            if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_DELIVERY_CATEGORY));
        } else {
            check(row.getCode() != null, "档案编码不能为空");
        }
        if (!Objects.equals(row.getParentId(), old == null ? null : old.getParentId())) {
            check(categoryAccess(), "需要分类查询和名称查看权");
            Long cursor = row.getParentId();
            Set<Long> seen = new HashSet<>();
            if (old != null) seen.add(old.getId());
            while (cursor != null) {
                check(seen.add(cursor), "分类不能形成循环");
                var node = super.lambdaQuery().eq(BasicDeliveryCategoryEntity::getId, cursor)
                        .eq(BasicDeliveryCategoryEntity::getDisabledFlag, false).last("FOR SHARE").one();
                check(node != null, "分类不存在或已停用");
                cursor = node.getParentId();
            }
        }
    }

    private boolean allowed(String permission) {
        var user = RequestUtil.getUserPermission();
        return user != null && user.getPermissionList() != null && user.getPermissionList().contains(permission);
    }

    private boolean categoryAccess() {
        return allowed("basic:deliverycategory:query") && fields.canView("basicDeliveryCategory", "name");
    }

    private com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<BasicDeliveryCategoryEntity> scope(BasicDeliveryCategoryQueryDTO query) {
        var wrapper = pageFields.restrict(query.toWrapper(), "basicDeliveryCategory", query.getExtensionFilter());
        if (query.getParentId() != null && !(fields.canView("basicDeliveryCategory", "parentId") && categoryAccess()))
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件", null);
        return wrapper;
    }

    private void fillReferences(List<BasicDeliveryCategoryVO> result, boolean detail) {
        var ids = result.stream().map(BasicDeliveryCategoryVO::getParentId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> labels = !ids.isEmpty() && categoryAccess() && fields.canView("basicDeliveryCategory", "parentId")
                ? super.listByIds(ids).stream().collect(Collectors.toMap(BasicDeliveryCategoryEntity::getId, BasicDeliveryCategoryEntity::getName)) : Map.of();
        for (var row : result) {
            if (row.getParentId() != null) {
                row.setParentName(labels.get(row.getParentId()));
                if (row.getParentName() == null) row.setParentId(null);
            }
        }
    }

    @Override
    public List<BasicDeliveryCategoryVO> queryList() {
        if (!fields.canView("basicDeliveryCategory", "name")) return List.of();
        return views(super.lambdaQuery().orderByAsc(BasicDeliveryCategoryEntity::getCreateTime,
                BasicDeliveryCategoryEntity::getId).list(), false);
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicDeliveryCategory", "name")) return List.of();
        boolean code = fields.canView("basicDeliveryCategory", "code");
        return super.lambdaQuery().eq(BasicDeliveryCategoryEntity::getDisabledFlag, false)
                .orderByDesc(BasicDeliveryCategoryEntity::getCreateTime, BasicDeliveryCategoryEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), code ? row.getCode() + " · " + row.getName() : row.getName())).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    public List<BasicDeliveryCategoryExcelVO> exportRows(BasicDeliveryCategoryQueryDTO query) {
        var rows = views(super.list(scope(query)), false);
        return rows.stream().map(v -> {
            var row = new BasicDeliveryCategoryExcelVO();
            row.setCode(v.getCode());
            row.setName(v.getName());
            row.setParentName(v.getParentName());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
    }

    @Resource
    private org.springframework.beans.factory.ObjectProvider<BasicDeliveryCategoryService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicDeliveryCategoryAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}
