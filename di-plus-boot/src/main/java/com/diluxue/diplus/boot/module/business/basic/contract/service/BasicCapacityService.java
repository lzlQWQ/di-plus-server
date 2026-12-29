package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.contract.dao.BasicCapacityDao;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicCapacityVO;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryLineDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryLineEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 工厂产能计划授权、建档及状态流转。 */
@Service
@RequiredArgsConstructor
public class BasicCapacityService extends ServiceImpl<BasicCapacityDao, BasicCapacityEntity> {
    private final PageDesignService design;
    private final ContractAudit audit;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final BasicAgreementService agreements;
    private final PartnerFactoryService factories;
    private final PartnerFactoryLineDao lines;

    /** 校验分页 -> 过滤动态列及范围 -> 批量裁剪关联键和人员信息。 */
    public PageResult<BasicCapacityVO> queryPage(BasicCapacityQueryDTO input) {
        // 仅接受可信列名和正数分页。
        check(input.getPageSize() > 0 && input.getPageNum() > 0, "分页参数无效");
        input.setSortItemList(null);
        var q = design.restrict(input.toWrapper(), "basicCapacity", input.getExtensionFilter());
        // 范围参与总数统计。
        Page<BasicCapacityEntity> page = super.page(PageUtil.convert2PageQuery(input), scopes.read(q, DataScopeTypeEnum.BASIC_CAPACITY, BasicCapacityEntity::getDepartmentId));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 校验原单范围 -> 只返回授权内容。 */
    public BasicCapacityVO queryDetail(Long id) {
        // 不通过响应区分无权和无记录。
        return views(List.of(read(id)), true).getFirst();
    }

    /** 批量映射 -> 裁剪无权来源 -> 读取允许展示的审计姓名。 */
    private List<BasicCapacityVO> views(List<BasicCapacityEntity> rows, boolean detail) {
        // 外键仅供已授权的来源选择器回显。
        var result = BeanUtil.copyList(rows, BasicCapacityVO.class);
        for (var row : result) {
            if (!agreements.canFactory()) row.setFactoryId(null);
                if (!agreements.canFactory() || !agreements.canLine()) row.setLineId(null);
        }
        var factoryLabels = agreements.labels(result.stream().map(BasicCapacityVO::getFactoryId)
                .filter(Objects::nonNull).toList(), true);
        result.forEach(row -> {
            if (row.getFactoryId() != null) {
                row.setFactoryName(factoryLabels.get(row.getFactoryId()));
                if (row.getFactoryName() == null) row.setFactoryId(null);
            }
        });
        // 生产线按实际归属再次核对，不使用工厂名称猜测班组。
        var lineIds = result.stream().map(BasicCapacityVO::getLineId).filter(Objects::nonNull).toList();
        if (!lineIds.isEmpty()) {
            var groups = lines.selectList(Wrappers.lambdaQuery(PartnerFactoryLineEntity.class)
                    .select(PartnerFactoryLineEntity::getId, PartnerFactoryLineEntity::getFactoryId,
                            PartnerFactoryLineEntity::getGroupName)
                    .in(PartnerFactoryLineEntity::getId, lineIds)).stream()
                    .collect(Collectors.toMap(PartnerFactoryLineEntity::getId, line -> line));
            result.forEach(row -> {
                var group = groups.get(row.getLineId());
                if (group != null && Objects.equals(group.getFactoryId(), row.getFactoryId())) row.setLineName(group.getGroupName());
                else row.setLineId(null);
            });
        }
        // 避免序列化人员主键。
        users.fillAuditNames(result, "basicCapacity", detail);
        design.fill("basicCapacity", result);
        return result;
    }

    /** 按主键和操作范围重读 -> 无权拒绝。 */
    private BasicCapacityEntity read(Long id) {
        // 记录范围由服务端计算。
        var q = Wrappers.lambdaQuery(BasicCapacityEntity.class).eq(BasicCapacityEntity::getId, id);
        var row = super.getOne(scopes.query(q, DataScopeTypeEnum.BASIC_CAPACITY, BasicCapacityEntity::getDepartmentId));
        check(row != null, "工厂产能计划不存在或不可用");
        return row;
    }

    /** 先持锁核对版本 -> 读取当前值供字段合并。 */
    private BasicCapacityEntity lock(Long id, Integer version) {
        // 引用校验可不指定版本，更新调用由 DTO 强制校验版本。
        var current = baseMapper.lockVersion(id, resolver.resolve(DataScopeTypeEnum.BASIC_CAPACITY));
        check(current != null && (version == null || current.equals(version)), "工厂产能计划已变化或不可用");
        return read(id);
    }

    /** 检查业务前置条件 -> 条件未满足时整单回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 整理文本 -> 校验主从来源与状态 -> 校验已发布的字段规则。 */
    private void validate(BasicCapacityEntity row, BasicCapacityEntity old) {
        // 用户输入和原记录经字段权限合并后统一规范化。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        // 校验来源身份和业务约束，异常由外层事务处理。
        agreements.requirePartner(null, row.getFactoryId());
        check(agreements.canLine() && factories.queryLines(row.getFactoryId()).stream()
                .anyMatch(line -> row.getLineId().equals(line.getId())), "请检查生产线归属和查看权");
        check(row.getPeriodStart().getDayOfMonth() == 1 && row.getDays().compareTo(
                BigDecimal.valueOf(row.getPeriodStart().lengthOfMonth())) <= 0, "月份必须从首日开始，工作天数不能超过当月天数");
        row.setCapacityQty(calculate(row));
        design.validateRequired("basicCapacity", row, old);
    }

    /** 校验建档范围 -> 取号保存 -> 同事务写入动态字段和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(BasicCapacityAddDTO input) {
        // 同时要求原档可见和新增填写，避免撤销查看权后凭旧表单写入。
        if (input.getFactoryId() != null) check(fields.canView("basicCapacity", "factoryId")
                && fields.canEdit("basicCapacityCreate", "factoryId"), "请检查加工厂新增权限");
        if (input.getLineId() != null) check(fields.canView("basicCapacity", "lineId")
                && fields.canEdit("basicCapacityCreate", "lineId"), "请检查生产线新增权限");
        if (input.getPeriodStart() != null) check(fields.canView("basicCapacity", "periodStart")
                && fields.canEdit("basicCapacityCreate", "periodStart"), "请检查计划月份新增权限");
        if (input.getPeopleQty() != null) check(fields.canView("basicCapacity", "peopleQty")
                && fields.canEdit("basicCapacityCreate", "peopleQty"), "请检查车工人数新增权限");
        if (input.getHours() != null) check(fields.canView("basicCapacity", "hours")
                && fields.canEdit("basicCapacityCreate", "hours"), "请检查日工时新增权限");
        if (input.getDays() != null) check(fields.canView("basicCapacity", "days")
                && fields.canEdit("basicCapacityCreate", "days"), "请检查工作天数新增权限");
        if (input.getAttendance() != null) check(fields.canView("basicCapacity", "attendance")
                && fields.canEdit("basicCapacityCreate", "attendance"), "请检查出勤率（%）新增权限");
        if (input.getEfficiency() != null) check(fields.canView("basicCapacity", "efficiency")
                && fields.canEdit("basicCapacityCreate", "efficiency"), "请检查效率（%）新增权限");
        if (input.getSmv() != null) check(fields.canView("basicCapacity", "smv")
                && fields.canEdit("basicCapacityCreate", "smv"), "请检查单件标准分钟新增权限");
        if (input.getRemark() != null) check(fields.canView("basicCapacity", "remark")
                && fields.canEdit("basicCapacityCreate", "remark"), "请检查备注新增权限");
        // 不允许指定编号和状态。
        var row = BeanUtil.copy(input, BasicCapacityEntity.class);
        // 按本人部门建立单据，不接受客户端传入部门。
        var dept = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(DataScopeTypeEnum.BASIC_CAPACITY);
        check(dept != null && dept > 0 && scope.kind() != ResolvedDataScope.Kind.NONE
                && (scope.kind() != ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(dept)), "无当前部门建档权");
        row.setDepartmentId(dept);
        validate(row, null);
        // 单号统一由服务端发放，数据库再保证唯一性。
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_CAPACITY));
        row.setVersion(0);
        try {
            check(super.save(row), "保存工厂产能计划失败");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "工厂产能计划业务键重复，请检查后重试");
        }
        // 扩展字段失败回滚主记录。
        design.save("basicCapacity", row.getId(), input.getExtensions(), true);
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CAPACITY_VALUE, row.getId(), "新增工厂产能计划", 0, true);
        return row.getId().toString();
    }

    /** 锁定最新记录 -> 合并可改字段 -> 差异保存，未提交字段保留。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(BasicCapacityUpdateDTO input) {
        // 不用裁剪后的展示对象做更新基线。
        var old = lock(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, BasicCapacityUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, BasicCapacityEntity.class);
        validate(row, old);
        // 只写实际发生变化的授权字段，显式清空保留为 NULL。
        var changes = Wrappers.lambdaUpdate(BasicCapacityEntity.class);
        changes.set(!Objects.equals(old.getFactoryId(), row.getFactoryId()), BasicCapacityEntity::getFactoryId, row.getFactoryId());
        changes.set(!Objects.equals(old.getLineId(), row.getLineId()), BasicCapacityEntity::getLineId, row.getLineId());
        changes.set(!Objects.equals(old.getPeriodStart(), row.getPeriodStart()), BasicCapacityEntity::getPeriodStart, row.getPeriodStart());
        changes.set(!Objects.equals(old.getPeopleQty(), row.getPeopleQty()), BasicCapacityEntity::getPeopleQty, row.getPeopleQty());
        changes.set(!Objects.equals(old.getHours(), row.getHours()), BasicCapacityEntity::getHours, row.getHours());
        changes.set(!Objects.equals(old.getDays(), row.getDays()), BasicCapacityEntity::getDays, row.getDays());
        changes.set(!Objects.equals(old.getAttendance(), row.getAttendance()), BasicCapacityEntity::getAttendance, row.getAttendance());
        changes.set(!Objects.equals(old.getEfficiency(), row.getEfficiency()), BasicCapacityEntity::getEfficiency, row.getEfficiency());
        changes.set(!Objects.equals(old.getSmv(), row.getSmv()), BasicCapacityEntity::getSmv, row.getSmv());
        changes.set(!Objects.equals(old.getCapacityQty(), row.getCapacityQty()), BasicCapacityEntity::getCapacityQty, row.getCapacityQty());
        changes.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicCapacityEntity::getRemark, row.getRemark());
        // 扩展单独变化时同样递增版本。
        boolean dynamic = input.getExtensions() != null && design.save("basicCapacity", old.getId(), input.getExtensions(), false);
        if (!dynamic && StringUtils.isBlank(changes.getSqlSet())) return;
        persist(old, changes, "修改工厂产能计划");
    }

    /** 在相同数据范围内按旧版本更新 -> 审计成功操作。 */
    private void persist(BasicCapacityEntity old, LambdaUpdateWrapper<BasicCapacityEntity> changes, String operation) {
        // 框架负责版本条件与自增。
        var patch = new BasicCapacityEntity();
        patch.setVersion(old.getVersion());
        changes.eq(BasicCapacityEntity::getId, old.getId());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, scopes.update(changes, DataScopeTypeEnum.BASIC_CAPACITY, BasicCapacityEntity::getDepartmentId)), "记录已变化，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "工厂产能计划业务键重复，请检查");
        }
        // 审计事件跟随外层事务。
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CAPACITY_VALUE, old.getId(), operation, old.getVersion(), false);
    }

    /** 人数 × 日工时 × 工作天数 × 出勤率 × 效率，换算为标准分钟后只取可完成的整件数。 */
    static BigDecimal calculate(BasicCapacityEntity row) {
        // 百分比均以 100 为满值，全程按十进制运算。
        return BigDecimal.valueOf(row.getPeopleQty()).multiply(row.getHours()).multiply(row.getDays())
                .multiply(row.getAttendance()).multiply(row.getEfficiency()).multiply(BigDecimal.valueOf(60))
                .movePointLeft(4).divide(row.getSmv(), 0, RoundingMode.DOWN);
    }

    /** 起始月与连续月份数 -> 逐月执行相同建档校验，任一重复或越界全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> generate(BasicCapacityAddDTO input, int months) {
        // 以首月为基准逐月创建，禁止隐式覆盖已有分期。
        var ids = new ArrayList<String>();
        for (int i = 0; i < months; i++) {
            var period = BeanUtil.copy(input, BasicCapacityAddDTO.class);
            period.setPeriodStart(input.getPeriodStart().plusMonths(i));
            ids.add(create(period));
        }
        return ids;
    }
}
