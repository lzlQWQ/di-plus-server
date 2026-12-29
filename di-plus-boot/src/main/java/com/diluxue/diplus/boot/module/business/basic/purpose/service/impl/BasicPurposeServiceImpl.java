package com.diluxue.diplus.boot.module.business.basic.purpose.service.impl;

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
import com.diluxue.diplus.boot.module.business.basic.purpose.dao.BasicPurposeDao;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.query.BasicPurposeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO;
import com.diluxue.diplus.boot.module.business.basic.purpose.service.BasicPurposeService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 结算用途校验、行权限与事务审计。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicPurposeServiceImpl extends ServiceImpl<BasicPurposeDao, BasicPurposeEntity>
        implements BasicPurposeService, DataChangeLogSnapshotProvider {

    /** 主资源与新增资源分别认定写权。 */
    private static final String RESOURCE = "basicPurpose";
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final BizNoUtil numbers;
    private final DataChangeLogDao logs;

    /** 步骤一 -> 排除自由排序 -> 步骤二 -> 同一权限条件下计算总数和当前页。 */
    @Override
    public PageResult<BasicPurposeVO> queryPage(BasicPurposeQueryDTO query) {
        // 分页参数和动态字段在数据库查询前完成校验。
        log.info("结算用途 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        var page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        // 转为注册的字段视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 步骤一 -> 按列表同一范围定位 -> 步骤二 -> 读取已授权详情。 */
    @Override
    public BasicPurposeVO queryDetail(Long id) {
        log.info("结算用途 - 查看详情, id: {}", id);
        return views(List.of(find(id, null)), true).get(0);
    }

    /** 步骤一 -> 批量映射当前页 -> 步骤二 -> 隐去非管理员详情以外的人员主键。 */
    private List<BasicPurposeVO> views(List<BasicPurposeEntity> rows, boolean detail) {
        var result = BeanUtil.copyList(rows, BasicPurposeVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 步骤一 -> 按可信主键查询 -> 步骤二 -> 写入持有行锁并对比期望版本。 */
    private BasicPurposeEntity find(Long id, Integer version) {
        var query = Wrappers.lambdaQuery(BasicPurposeEntity.class).eq(BasicPurposeEntity::getId, id);
        if (version != null) query.last("FOR UPDATE");
        var row = super.getOne(query);
        check(row != null, "记录不存在或不可访问");
        check(version == null || version.equals(row.getVersion()), "记录已变更，请刷新");
        return row;
    }

    /** 步骤一 -> 复核新增权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增结算用途")
    public String create(BasicPurposeAddDTO input) {
        log.info("结算用途 - 新建, userId: {}", RequestUtil.getRequestUserId());
        // 字段请求拦截器已核验新增权限，仅复制登记输入。
        var row = BeanUtil.copy(input, BasicPurposeEntity.class);
        row.setAutoCode(StringUtils.isBlank(row.getCode()));
        row.setCode(row.getAutoCode() ? numbers.generateOrderNo(BizOrderTypeEnum.BASIC_PURPOSE) : row.getCode().trim());
        row.setName(row.getName().trim());
        // 新建不接收系统预置标记。
        row.setSystemPreset(false);
        row.setIncludeCurrent(Boolean.TRUE.equals(row.getIncludeCurrent()));
        row.setEnabled(!Boolean.FALSE.equals(row.getEnabled()));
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
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改结算用途")
    public void update(BasicPurposeUpdateDTO input) {
        log.info("结算用途 - 编辑, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        // 只处理当前请求明确提交并有修改权的字段。
        var merged = fields.merge(BeanUtil.copy(old, BasicPurposeUpdateDTO.class), input);
        var row = BeanUtil.copy(old, BasicPurposeEntity.class);
        row.setCode(merged.getCode());
        row.setName(merged.getName());
        row.setPurposeType(merged.getPurposeType());
        row.setBusinessType(merged.getBusinessType());
        row.setIncludeCurrent(merged.getIncludeCurrent());
        row.setEnabled(merged.getEnabled());
        row.setRemark(merged.getRemark());
        check(StringUtils.isNotBlank(row.getCode()), "已有编码不能清空");
        row.setCode(row.getCode().trim());
        row.setName(row.getName().trim());
        check(!old.getSystemPreset(), "预置用途不能编辑");
        design.validateRequired(RESOURCE, row, old);
        // 显式清空与未提交不同，动态字段独立变更也推进版本。
        var update = patch(old);
        if (fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode())) {
            update.set(BasicPurposeEntity::getCode, row.getCode()).set(BasicPurposeEntity::getAutoCode, false);
        }
        update.set(!Objects.equals(old.getName(), row.getName()),
                BasicPurposeEntity::getName, row.getName());
        update.set(!Objects.equals(old.getPurposeType(), row.getPurposeType()),
                BasicPurposeEntity::getPurposeType, row.getPurposeType());
        update.set(!Objects.equals(old.getBusinessType(), row.getBusinessType()),
                BasicPurposeEntity::getBusinessType, row.getBusinessType());
        update.set(!Objects.equals(old.getIncludeCurrent(), row.getIncludeCurrent()),
                BasicPurposeEntity::getIncludeCurrent, row.getIncludeCurrent());
        update.set(!Objects.equals(old.getEnabled(), row.getEnabled()),
                BasicPurposeEntity::getEnabled, row.getEnabled());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()),
                BasicPurposeEntity::getRemark, row.getRemark());
        boolean dynamic = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (dynamic || StringUtils.isNotBlank(update.getSqlSet())) persist(old, update);
    }

    /** 步骤一 -> 复核删除权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除结算用途")
    public void delete(BasicPurposeUpdateDTO.Action input) {
        log.info("结算用途 - 删除, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        check(!old.getSystemPreset(), "预置用途不能删除");
        persist(old, patch(old).set(BasicPurposeEntity::getDeleted, true));
    }

    /** 步骤一 -> 限定本记录 -> 步骤二 -> 保留状态前置条件。 */
    private LambdaUpdateWrapper<BasicPurposeEntity> patch(BasicPurposeEntity old) {
        return Wrappers.lambdaUpdate(BasicPurposeEntity.class).eq(BasicPurposeEntity::getId, old.getId())
                .eq(BasicPurposeEntity::getSystemPreset, false);
    }

    /** 步骤一 -> 复核会话与版本 -> 步骤二 -> 框架原子推进版本并回填更新人。 */
    private void persist(BasicPurposeEntity old, LambdaUpdateWrapper<BasicPurposeEntity> update) {
        var patch = new BasicPurposeEntity();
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
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE;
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
        log.error("结算用途 - 拒绝操作, reason: {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 步骤一 -> 按原单范围和字段校验 -> 步骤二 -> 限定审计类型与已验证主键读取操作摘要。 */
    @Override
    public List<BasicPurposeVO.History> queryHistory(Long id) {
        log.info("结算用途 - 变更记录, id: {}", id);
        var row = find(id, null);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE);
        query.setTargetDataId(row.getId());
        // 屏蔽快照、变更前后值及请求上下文。
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(entry -> new BasicPurposeVO.History(entry.getOccurTime(), entry.getOperation())).toList();
    }
}
