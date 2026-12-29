package com.diluxue.diplus.boot.module.business.basic.country.service.impl;

import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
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
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.country.dao.BasicCountryDao;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.query.BasicCountryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 国家地区档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicCountryServiceImpl extends ServiceImpl<BasicCountryDao, BasicCountryEntity> implements BasicCountryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    private final FieldAccess fields;

    /**
     * 分页查询国家地区档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicCountryVO> queryPage(BasicCountryQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("国家地区档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicCountryEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicCountry", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询国家地区档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicCountryVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("国家地区档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicCountryEntity row = super.lambdaQuery().eq(BasicCountryEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换国家地区档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicCountryVO> views(List<BasicCountryEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicCountryVO> result = BeanUtil.copyList(rows, BasicCountryVO.class);
        auditUsers.fillAuditNames(result, "basicCountry", detail);
        return result;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicCountryEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        check(!Long.valueOf(1).equals(id), "系统根节点仅允许新增下级");
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicCountryEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setShortCode(StringUtils.stripToNull(row.getShortCode()));
        row.setEnName(StringUtils.stripToNull(row.getEnName()));
        if (row.getSortOrder() == null) row.setSortOrder(0);
        row.setGspFormName(StringUtils.stripToNull(row.getGspFormName()));
        row.setGspFormNo(StringUtils.stripToNull(row.getGspFormNo()));
        row.setCategoryIdentification(StringUtils.stripToNull(row.getCategoryIdentification()));
        row.setTagCategory(StringUtils.stripToNull(row.getTagCategory()));
        row.setMainLabel(StringUtils.stripToNull(row.getMainLabel()));
        row.setWashedLabel(StringUtils.stripToNull(row.getWashedLabel()));
        row.setSizeLabel(StringUtils.stripToNull(row.getSizeLabel()));
        row.setListingLabel(StringUtils.stripToNull(row.getListingLabel()));
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setNameTw(StringUtils.stripToNull(row.getNameTw()));
        row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        row.setNameVi(StringUtils.stripToNull(row.getNameVi()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增国家地区档案")
    public String create(BasicCountryAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("国家地区档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicCountryEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "同级地区名称已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicCountry",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改国家地区档案")
    public void update(BasicCountryUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("国家地区档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicCountryUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicCountryEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicCountryEntity.class).eq(BasicCountryEntity::getId, old.getId());
        var patch = new BasicCountryEntity();
        update.set(!Objects.equals(old.getName(), row.getName()), BasicCountryEntity::getName, row.getName());
        update.set(!Objects.equals(old.getShortCode(), row.getShortCode()), BasicCountryEntity::getShortCode, row.getShortCode());
        update.set(!Objects.equals(old.getEnName(), row.getEnName()), BasicCountryEntity::getEnName, row.getEnName());
        update.set(!Objects.equals(old.getParentId(), row.getParentId()), BasicCountryEntity::getParentId, row.getParentId());
        update.set(!Objects.equals(old.getSortOrder(), row.getSortOrder()), BasicCountryEntity::getSortOrder, row.getSortOrder());
        update.set(!Objects.equals(old.getGspFormName(), row.getGspFormName()), BasicCountryEntity::getGspFormName, row.getGspFormName());
        update.set(!Objects.equals(old.getGspFormNo(), row.getGspFormNo()), BasicCountryEntity::getGspFormNo, row.getGspFormNo());
        update.set(!Objects.equals(old.getCategoryIdentification(), row.getCategoryIdentification()), BasicCountryEntity::getCategoryIdentification, row.getCategoryIdentification());
        update.set(!Objects.equals(old.getTagCategory(), row.getTagCategory()), BasicCountryEntity::getTagCategory, row.getTagCategory());
        update.set(!Objects.equals(old.getMainLabel(), row.getMainLabel()), BasicCountryEntity::getMainLabel, row.getMainLabel());
        update.set(!Objects.equals(old.getWashedLabel(), row.getWashedLabel()), BasicCountryEntity::getWashedLabel, row.getWashedLabel());
        update.set(!Objects.equals(old.getSizeLabel(), row.getSizeLabel()), BasicCountryEntity::getSizeLabel, row.getSizeLabel());
        update.set(!Objects.equals(old.getListingLabel(), row.getListingLabel()), BasicCountryEntity::getListingLabel, row.getListingLabel());
        update.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicCountryEntity::getNameEn, row.getNameEn());
        update.set(!Objects.equals(old.getNameTw(), row.getNameTw()), BasicCountryEntity::getNameTw, row.getNameTw());
        update.set(!Objects.equals(old.getNameJa(), row.getNameJa()), BasicCountryEntity::getNameJa, row.getNameJa());
        update.set(!Objects.equals(old.getNameVi(), row.getNameVi()), BasicCountryEntity::getNameVi, row.getNameVi());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicCountry", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：锁定可见记录 -> 排除引用 -> 在范围内按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除国家地区档案")
    public void delete(BasicCountryUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("国家地区档案 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!baseMapper.referenced(row.getId()), "已有客户或往来单位引用，不能删除");
        requireUnused(row);
        persist(row, new BasicCountryEntity(), Wrappers.lambdaUpdate(BasicCountryEntity.class).eq(BasicCountryEntity::getId, row.getId())
                .set(BasicCountryEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicCountryEntity current, BasicCountryEntity patch, LambdaUpdateWrapper<BasicCountryEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "同级地区名称已存在", current.getId());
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
        log.error("国家地区档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }


    /** 沿目标的祖先逐一加锁，移动时禁止选择自己、后代及无效父级。 */
    private void validate(BasicCountryEntity row, BasicCountryEntity old) {
        Long parent = row.getParentId();
        check(parent != null, "请先选择上级地区");
        if (old == null || !Objects.equals(old.getName(), row.getName())) {
            check(super.lambdaQuery().eq(BasicCountryEntity::getName, row.getName())
                    .last("FOR UPDATE").list().isEmpty(), "已有同名地区，请检查后再保存");
        }
        if (old != null && Objects.equals(parent, old.getParentId())) return;
        if (!fields.canView("basicCountry", "name") || !fields.canView("basicCountry", "parentId")) {
            throw failure(UserErrorCode.NO_PERMISSION, "没有查看上级地区的权限", null);
        }
        Set<Long> seen = new HashSet<>();
        if (old != null) seen.add(old.getId());
        while (parent != null) {
            check(seen.add(parent), "上级地区不能是自己或下级");
            var node = super.lambdaQuery().eq(BasicCountryEntity::getId, parent).last("FOR UPDATE").one();
            check(node != null, "上级地区不存在，请刷新");
            parent = node.getParentId();
        }
    }

    /** 删除树节点不得遗留孤儿。 */
    private void requireUnused(BasicCountryEntity row) {
        check(!super.lambdaQuery().eq(BasicCountryEntity::getParentId, row.getId()).exists(), "请先移动或删除下级地区");
    }

    @Override
    public List<BasicCountryVO> queryList(BasicCountryQueryDTO query) {
        return views(super.list(pageFields.restrict(query.toWrapper(), "basicCountry", query.getExtensionFilter())), false);
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicCountry", "name")) return List.of();
        return super.lambdaQuery().ne(BasicCountryEntity::getId, 1L).orderByAsc(BasicCountryEntity::getSortOrder)
                .orderByDesc(BasicCountryEntity::getCreateTime, BasicCountryEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), row.getName())).toList();
    }

    /** 校验排序和层级权限，按列表顺序锁定同级项，再交换并处理同序号。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "调整顺序国家地区档案")
    public void updatePosition(BasicCountryUpdateDTO.Position input) {
        fields.requireEdit("basicCountry", "sortOrder");
        if (!fields.canView("basicCountry", "parentId")) {
            throw failure(UserErrorCode.NO_PERMISSION, "无权查看层级", input.getId());
        }
        var row = lock(input.getId(), input.getVersion());
        var siblings = super.lambdaQuery()
                .eq(row.getParentId() != null, BasicCountryEntity::getParentId, row.getParentId())
                .isNull(row.getParentId() == null, BasicCountryEntity::getParentId)
                .orderByAsc(BasicCountryEntity::getSortOrder)
                .orderByDesc(BasicCountryEntity::getCreateTime, BasicCountryEntity::getId)
                .last("FOR UPDATE").list();
        int index = siblings.stream().map(BasicCountryEntity::getId).toList().indexOf(row.getId());
        int first = "up".equals(input.getDirection()) ? index - 1 : index;
        check(index >= 0 && first >= 0 && first + 1 < siblings.size(), "已到达同级边界");
        int low = siblings.get(first).getSortOrder();
        int high = siblings.get(first + 1).getSortOrder();
        Collections.swap(siblings, first, first + 1);
        // 若前面还有同序号，则当前行仍需严格位于前一行之后，避免被创建时间重新排序。
        long previous = first == 0 ? -1 : siblings.get(first - 1).getSortOrder();
        for (int i = first; i < siblings.size(); i++) {
            // 第一个未受影响的后续位置就是停止边界。
            BasicCountryEntity sibling = siblings.get(i);
            if (i > first + 1 && sibling.getSortOrder() > previous) {
                break;
            }
            // 同序号冲突时推移至最近的可用位置，不影响后续有间隔的行。
            long next = Math.max(previous + 1, i == first ? low : high);
            if (next > Integer.MAX_VALUE) {
                throw failure(UserErrorCode.PARAM_ERROR, "排序号已满，请先调低排序号", row.getId());
            }
            if (sibling.getSortOrder() != next) {
                // 所有改变顺序的节点均按原版本写入，任一冲突则整批回滚。
                persist(sibling, new BasicCountryEntity(), Wrappers.lambdaUpdate(BasicCountryEntity.class)
                        .eq(BasicCountryEntity::getId, sibling.getId()).set(BasicCountryEntity::getSortOrder, (int) next));
            }
            previous = next;
        }
    }

    /**
     * 按列表范围导出业务列与只读审计信息。
     * 执行流程：复用列表条件 -> 批量填充授权姓名 -> 转换时间，空值留空 -> 由 ExcelUtil 按字段权限裁列。
     * @param query 列表筛选及排序
     * @return 含授权姓名且不携带人员主键的导出行
     */
    @Override
    public List<BasicCountryExcelVO> exportRows(BasicCountryQueryDTO query) {
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicCountry", query.getExtensionFilter())), false);
        var parents = new java.util.HashMap<Long, String>();
        if (fields.canView("basicCountry", "parentId") && fields.canView("basicCountry", "name")) {
            super.list().forEach(p -> parents.put(p.getId(), p.getName()));
        }
        return rows.stream().map(v -> {
            var row = new BasicCountryExcelVO();
            row.setName(v.getName());
            row.setShortCode(v.getShortCode());
            row.setEnName(v.getEnName());
            row.setParentName(parents.get(v.getParentId()));
            row.setSortOrder(v.getSortOrder());
            row.setGspFormName(v.getGspFormName());
            row.setGspFormNo(v.getGspFormNo());
            row.setCategoryIdentification(v.getCategoryIdentification());
            row.setTagCategory(v.getTagCategory());
            row.setMainLabel(v.getMainLabel());
            row.setWashedLabel(v.getWashedLabel());
            row.setSizeLabel(v.getSizeLabel());
            row.setListingLabel(v.getListingLabel());
            row.setNameEn(v.getNameEn());
            row.setNameTw(v.getNameTw());
            row.setNameJa(v.getNameJa());
            row.setNameVi(v.getNameVi());
            // 沿用列表已按人员范围及来源授权裁剪的姓名，不能用人员主键补位。
            row.setCreateByName(v.getCreateByName());
            row.setUpdateByName(v.getUpdateByName());
            // 和页面使用同一业务时间，历史空时间不产生占位日期。
            row.setCreateTime(v.getCreateTime() == null ? null : DateUtil.format(v.getCreateTime(), DateFormatterEnum.YMD_HMS));
            row.setUpdateTime(v.getUpdateTime() == null ? null : DateUtil.format(v.getUpdateTime(), DateFormatterEnum.YMD_HMS));
            return row;
        }).toList();
    }
}
