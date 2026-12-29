package com.diluxue.diplus.boot.module.business.basic.paymethod.service.impl;

import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.paymethod.dao.BasicPayMethodDao;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodAddDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.query.BasicPayMethodQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.service.BasicPayMethodService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 付款方式校验、行权限与事务审计。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicPayMethodServiceImpl extends ServiceImpl<BasicPayMethodDao, BasicPayMethodEntity>
        implements BasicPayMethodService, DataChangeLogSnapshotProvider {

    /** 主资源与新增资源分别认定写权。 */
    private static final String RESOURCE = "basicPayMethod";
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final BizNoUtil numbers;
    private final DataChangeLogDao logs;

    /** 步骤一 -> 排除自由排序 -> 步骤二 -> 同一权限条件下计算总数和当前页。 */
    @Override
    public PageResult<BasicPayMethodVO> queryPage(BasicPayMethodQueryDTO query) {
        // 分页参数和动态字段在数据库查询前完成校验。
        log.info("付款方式 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        // 已被删除、非分类或无查看权的筛选条件均不能影响下级数量。
        if (query.getCategoryIds() != null && !query.getCategoryIds().isEmpty()) {
            check(fields.canView(RESOURCE, "category") && fields.canView(RESOURCE, "name")
                    && fields.canView(RESOURCE, "parentId"), "无付款分类查看权");
            var categories = new HashSet<>(query.getCategoryIds());
            check(super.lambdaQuery().eq(BasicPayMethodEntity::getCategory, true)
                    .in(BasicPayMethodEntity::getId, categories).count() == categories.size(), "请选择有效的付款分类");
        }
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        var page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        // 转为注册的字段视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 步骤一 -> 按列表同一范围定位 -> 步骤二 -> 读取已授权详情。 */
    @Override
    public BasicPayMethodVO queryDetail(Long id) {
        log.info("付款方式 - 查看详情, id: {}", id);
        return views(List.of(find(id, null)), true).get(0);
    }

    /** 步骤一 -> 批量映射当前页 -> 步骤二 -> 隐去非管理员详情以外的人员主键。 */
    private List<BasicPayMethodVO> views(List<BasicPayMethodEntity> rows, boolean detail) {
        var result = BeanUtil.copyList(rows, BasicPayMethodVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        // 上级标签仅在上级和名称均可见时批量回显。
        if (fields.canView(RESOURCE, "parentId") && fields.canView(RESOURCE, "name")) {
            var parents = rows.stream().map(BasicPayMethodEntity::getParentId).filter(Objects::nonNull).distinct().toList();
            if (!parents.isEmpty()) {
                var names = super.lambdaQuery().select(BasicPayMethodEntity::getId, BasicPayMethodEntity::getName)
                        .in(BasicPayMethodEntity::getId, parents).list().stream().collect(Collectors.toMap(BasicPayMethodEntity::getId, BasicPayMethodEntity::getName));
                result.forEach(row -> row.setParentName(names.get(row.getParentId())));
            }
        }
        return result;
    }

    /** 步骤一 -> 按可信主键查询 -> 步骤二 -> 写入持有行锁并对比期望版本。 */
    private BasicPayMethodEntity find(Long id, Integer version) {
        var query = Wrappers.lambdaQuery(BasicPayMethodEntity.class).eq(BasicPayMethodEntity::getId, id);
        if (version != null) query.last("FOR UPDATE");
        var row = super.getOne(query);
        check(row != null, "记录不存在或不可访问");
        check(version == null || version.equals(row.getVersion()), "记录已变更，请刷新");
        return row;
    }

    /** 步骤一 -> 复核新增权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增付款方式")
    public String create(BasicPayMethodAddDTO input) {
        log.info("付款方式 - 新建, userId: {}", RequestUtil.getRequestUserId());
        // 字段请求拦截器已核验新增权限，仅复制登记输入。
        var row = BeanUtil.copy(input, BasicPayMethodEntity.class);
        row.setAutoCode(StringUtils.isBlank(row.getCode()));
        row.setCode(row.getAutoCode() ? numbers.generateOrderNo(BizOrderTypeEnum.BASIC_PAY_METHOD) : row.getCode().trim());
        row.setName(row.getName().trim());
        validateParent(null, row.getParentId(), row.getCategory());
        validateMapping(row.getCategory(), row.getNcCode(), row.getNcName());
        // 复核公司发布的必填字段。
        design.validateRequired(RESOURCE, row, null);
        // 约束冲突不披露另一条记录。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "保存失败");
        } catch (DuplicateKeyException conflict) {
            throw failure("编码已使用");
        }
        // 新增时即使无扩展值也执行强制规则。
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId().toString();
    }

    /** 步骤一 -> 复核修改权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改付款方式")
    public void update(BasicPayMethodUpdateDTO input) {
        log.info("付款方式 - 编辑, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        // 只处理当前请求明确提交并有修改权的字段。
        var merged = fields.merge(BeanUtil.copy(old, BasicPayMethodUpdateDTO.class), input);
        var row = BeanUtil.copy(old, BasicPayMethodEntity.class);
        row.setCode(merged.getCode());
        row.setName(merged.getName());
        row.setNcCode(merged.getNcCode());
        row.setNcName(merged.getNcName());
        row.setRemark(merged.getRemark());
        check(StringUtils.isNotBlank(row.getCode()), "已有编码不能清空");
        row.setCode(row.getCode().trim());
        row.setName(row.getName().trim());
        validateMapping(old.getCategory(), row.getNcCode(), row.getNcName());
        design.validateRequired(RESOURCE, row, old);
        // 显式清空与未提交不同，动态字段独立变更也推进版本。
        var update = patch(old);
        if (fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode())) {
            update.set(BasicPayMethodEntity::getCode, row.getCode()).set(BasicPayMethodEntity::getAutoCode, false);
        }
        update.set(!Objects.equals(old.getName(), row.getName()),
                BasicPayMethodEntity::getName, row.getName());
        update.set(!Objects.equals(old.getNcCode(), row.getNcCode()),
                BasicPayMethodEntity::getNcCode, row.getNcCode());
        update.set(!Objects.equals(old.getNcName(), row.getNcName()),
                BasicPayMethodEntity::getNcName, row.getNcName());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()),
                BasicPayMethodEntity::getRemark, row.getRemark());
        boolean dynamic = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (dynamic || StringUtils.isNotBlank(update.getSqlSet())) persist(old, update);
    }

    /** 步骤一 -> 复核删除权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除付款方式")
    public void delete(BasicPayMethodUpdateDTO.Action input) {
        log.info("付款方式 - 删除, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        // 子项新增、移动需先锁定同一上级，禁止产生孤立节点。
        check(super.lambdaQuery().eq(BasicPayMethodEntity::getParentId, old.getId()).last("LIMIT 1 FOR UPDATE").one() == null,
                "分类下仍有分类或付款方式");
        persist(old, patch(old).set(BasicPayMethodEntity::getDeleted, true));
    }

    /** 步骤一 -> 限定本记录 -> 步骤二 -> 保留状态前置条件。 */
    private LambdaUpdateWrapper<BasicPayMethodEntity> patch(BasicPayMethodEntity old) {
        return Wrappers.lambdaUpdate(BasicPayMethodEntity.class).eq(BasicPayMethodEntity::getId, old.getId());
    }

    /** 步骤一 -> 复核会话与版本 -> 步骤二 -> 框架原子推进版本并回填更新人。 */
    private void persist(BasicPayMethodEntity old, LambdaUpdateWrapper<BasicPayMethodEntity> update) {
        var patch = new BasicPayMethodEntity();
        patch.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, update), "记录已变更，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw failure("编码已使用");
        }
    }

    /** 步骤一 -> 识别业务类型 -> 步骤二 -> 仅处理本表审计。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE;
    }

    /** 步骤一 -> 按主键读取 -> 步骤二 -> 交给统一审计脱敏和差异处理。 */
    @Override
    public Object snapshot(Long targetDataId) {
        return super.getById(targetDataId);
    }

    /** 步骤一 -> 检查跨字段规则 -> 步骤二 -> 不满足时中止整单。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw failure(message);
    }

    /** 步骤一 -> 仅记固定提示 -> 步骤二 -> 交由统一异常链返回。 */
    private static BusinessException failure(String message) {
        log.error("付款方式 - 拒绝操作, reason: {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 步骤一 -> 检查树展示权限 -> 步骤二 -> 只取分类结构字段。 */
    @Override
    public List<BasicPayMethodVO> queryCategories() {
        check(fields.canView(RESOURCE, "category") && fields.canView(RESOURCE, "name")
                && fields.canView(RESOURCE, "parentId"), "无付款分类查看权");
        var rows = super.lambdaQuery().select(BasicPayMethodEntity::getId, BasicPayMethodEntity::getName, BasicPayMethodEntity::getParentId)
                .eq(BasicPayMethodEntity::getCategory, true).orderByAsc(BasicPayMethodEntity::getSortOrder)
                .orderByDesc(BasicPayMethodEntity::getCreateTime, BasicPayMethodEntity::getId).list();
        return BeanUtil.copyList(rows, BasicPayMethodVO.class);
    }

    /** 步骤一 -> 复核移动权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "移动付款方式")
    public void move(BasicPayMethodUpdateDTO.Position input) {
        log.info("付款方式 - 移动, id: {}", input.getId());
        // 位置专用动作仅改授权的分类及顺序，未授予相应字段不得改变。
        var row = find(input.getId(), input.getVersion());
        check(fields.canView(RESOURCE, "category") && fields.canView(RESOURCE, "parentId")
                && fields.canView(RESOURCE, "sortOrder"), "无权查看当前位置");
        if (!Objects.equals(row.getParentId(), input.getParentId())) fields.requireEdit(RESOURCE, "parentId");
        if (!Objects.equals(row.getSortOrder(), input.getSortOrder())) fields.requireEdit(RESOURCE, "sortOrder");
        if (Objects.equals(row.getParentId(), input.getParentId())
                && Objects.equals(row.getSortOrder(), input.getSortOrder())) return;
        // 移动只更新本行，子树以稳定父键整体随动。
        validateParent(row.getId(), input.getParentId(), row.getCategory());
        persist(row, patch(row).set(BasicPayMethodEntity::getParentId, input.getParentId())
                .set(BasicPayMethodEntity::getSortOrder, input.getSortOrder()));
    }

    /** 步骤一 -> 锁定目标父链 -> 步骤二 -> 拒绝非分类父节点、自引用及下级回挂。 */
    private void validateParent(Long id, Long parentId, boolean category) {
        check(category || parentId != null, "付款方式必须属于分类");
        if (parentId == null) return;
        check(fields.canView(RESOURCE, "name") && fields.canView(RESOURCE, "category")
                && fields.canView(RESOURCE, "parentId"), "无付款分类查看权");
        // 有向父链出现重复节点时整单阻断，不能仅检查直接父节点。
        var seen = new HashSet<Long>();
        if (id != null) seen.add(id);
        while (parentId != null) {
            check(seen.add(parentId), "不能移动到自身或下级");
            var parent = super.lambdaQuery().select(BasicPayMethodEntity::getParentId, BasicPayMethodEntity::getCategory)
                    .eq(BasicPayMethodEntity::getId, parentId).last("FOR UPDATE").one();
            check(parent != null && parent.getCategory(), "上级分类已失效");
            parentId = parent.getParentId();
        }
    }

    /** 步骤一 -> 区分目录和方式 -> 步骤二 -> 校验 NC 对照成对出现。 */
    static void validateMapping(boolean category, String code, String name) {
        if (category) check(StringUtils.isBlank(code) && StringUtils.isBlank(name), "分类不能填写 NC 对照");
        else check(StringUtils.isNotBlank(code) && StringUtils.isNotBlank(name), "付款方式须填写 NC 编码和名称");
    }

    /** 步骤一 -> 按原单范围和字段校验 -> 步骤二 -> 限定审计类型与已验证主键读取操作摘要。 */
    @Override
    public List<BasicPayMethodVO.History> queryHistory(Long id) {
        log.info("付款方式 - 变更记录, id: {}", id);
        var row = find(id, null);
        check(fields.canView(RESOURCE, "parentId") && fields.canView(RESOURCE, "sortOrder"), "请先取得分类和排序查看权");
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE);
        query.setTargetDataId(row.getId());
        // 屏蔽快照、变更前后值及请求上下文。
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(entry -> new BasicPayMethodVO.History(entry.getOccurTime(), entry.getOperation())).toList();
    }
}
