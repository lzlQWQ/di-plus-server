package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityPlanDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityPlanEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 方案主键标识不可变发布版本。检验单按送检日首次匹配，后续读取只认原主键。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityPlanService {
    private static final String RESOURCE = "qualityPlan";
    private static final String QUERY = "quality:plan:query";
    private static final String EXPIRED = "方案已变化，请刷新后再试";
    private static final Map<String, String> KINDS = Map.of(
            "FABRIC", "面料", "ACCESSORY", "辅料", "FINISHED", "成品", "AQL", "AQL 档位");
    private static final List<String> RULE = List.of("samplingLevel", "qualityLevel", "firstQty",
            "lastQty", "sampleQty", "acceptLimit", "rejectLimit");
    private static final List<String> MATCH = List.of("kind", "effectiveDate", "published");
    private static final List<String> EDITABLE = List.of("name", "kind", "effectiveDate", "customerId",
            "requirement", "tolerance", "samplingLevel", "qualityLevel", "firstQty", "lastQty", "sampleQty",
            "acceptLimit", "rejectLimit");
    private final QualityPlanDao dao;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final CustomerArchiveService customers;
    private final UserService users;
    private final DataChangeLogDao logs;

    /** 方案共享，客户来源单独复核，分页前应用扩展过滤。 */
    @Transactional(readOnly = true)
    public PageResult<QualityPlanVO> page(QualityPlanQueryDTO input) {
        Page<QualityPlanEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filtered(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords()));
    }

    /** 查看特定版本。未授权客户与不存在的记录使用相同响应。 */
    @Transactional(readOnly = true)
    public QualityPlanVO detail(Long id) {
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id));
        check(row != null, "方案不存在或不可见");
        return views(List.of(row)).getFirst();
    }

    /** 旧检验单按原主键查询。权限撤销时保留单据，隐藏整个方案。 */
    @Transactional(readOnly = true)
    public QualityPlanVO history(Long id) {
        if (id == null || !granted(QUERY)) return null;
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id)
                .eq(QualityPlanEntity::getPublished, true));
        return row == null ? null : project(row);
    }

    /** 客户版本优先，客户无适用版本才回退全局。旧单据的保存不能忽略已配置的规则。 */
    @Transactional(rollbackFor = Exception.class)
    public QualityPlanVO match(String kind, Long customerId, LocalDate inspectionDate) {
        check(kind != null && KINDS.containsKey(kind) && !"AQL".equals(kind) && validDate(inspectionDate),
                "请核对适用类型与送检日");
        if (customerId != null) {
            require(granted(QUERY));
            verifyCustomer(customerId, true);
        }
        var query = Wrappers.lambdaQuery(QualityPlanEntity.class)
                .eq(QualityPlanEntity::getPublished, true).eq(QualityPlanEntity::getKind, kind)
                .le(QualityPlanEntity::getEffectiveDate, inspectionDate);
        if (customerId == null) query.isNull(QualityPlanEntity::getCustomerId);
        else query.and(group -> group.eq(QualityPlanEntity::getCustomerId, customerId)
                .or().isNull(QualityPlanEntity::getCustomerId));
        // 同一客户只有一套生效时间线，MySQL 降序时 NULL 排在客户之后。
        var row = dao.selectOne(query.orderByDesc(QualityPlanEntity::getCustomerId,
                QualityPlanEntity::getEffectiveDate, QualityPlanEntity::getId).last("LIMIT 1"));
        if (row == null && customerId == null && !granted(QUERY)) return null;
        require(granted(QUERY) && MATCH.stream().allMatch(key -> fields.canView(RESOURCE, key)));
        return row == null ? null : views(List.of(row)).getFirst();
    }

    /** 旧版只读字码档位，不与后续发布的覆盖版本混合。 */
    public List<QualityPlanVO> baselines(QualityPlanDTO.Baseline input) {
        require(granted(QUERY) && RULE.stream().allMatch(key -> fields.canView(RESOURCE, key)));
        return dao.baselines(input.samplingLevel(), input.qualityLevel());
    }

    /** 检验单试算与实际保存共用来源鉴权，不允许通过试算探测受控的档位。 */
    public static boolean canViewAql(FieldAccess access) {
        return granted(QUERY) && MATCH.stream().allMatch(key -> access.canView(RESOURCE, key))
                && RULE.stream().allMatch(key -> access.canView(RESOURCE, key));
    }

    /** 客户档案权限。当前单据的客户列由各自入口额外复核。 */
    public boolean customerAllowed() {
        return granted("customer:archive:query") && fields.canView("customer", "name");
    }

    /** 已停用客户仍可回显历史，已删除客户不返回标识。 */
    public String customerName(Long id) {
        if (id == null || !customerAllowed()) return null;
        var row = customers.lambdaQuery().select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                .eq(CustomerArchiveEntity::getId, id).one();
        return row == null ? null : row.getName();
    }

    /** 仅解绑旧客户允许已停用，仍需复核来源权限并锁定真实客户。 */
    private void verifyCustomer(Long id, boolean active) {
        if (id == null) return;
        require(fields.canView(RESOURCE, "customerId") && customerAllowed());
        var row = customers.lambdaQuery().select(CustomerArchiveEntity::getId)
                .eq(CustomerArchiveEntity::getId, id).eq(active, CustomerArchiveEntity::getStatus, 1)
                .last("FOR SHARE").one();
        check(row != null, "客户已失效，请重新选择");
    }

    /** 列表、详情、导出与动态工作簿按相同规则排除未获授权的客户方案。 */
    private LambdaQueryWrapper<QualityPlanEntity> visible() {
        require(granted(QUERY));
        return Wrappers.lambdaQuery(QualityPlanEntity.class)
                .isNull(!fields.canView(RESOURCE, "customerId") || !customerAllowed(), QualityPlanEntity::getCustomerId);
    }

    /** 只允许通过可见字段筛选，隐藏字段不能成为数量侧信道。 */
    private LambdaQueryWrapper<QualityPlanEntity> filtered(QualityPlanQueryDTO input) {
        var query = visible();
        if (StringUtils.isNotBlank(input.getKeyword())) {
            require(fields.canView(RESOURCE, "name"));
            query.like(QualityPlanEntity::getName, input.getKeyword().strip());
        }
        if (input.getKind() != null) {
            require(fields.canView(RESOURCE, "kind"));
            query.eq(QualityPlanEntity::getKind, input.getKind());
        }
        if (input.getPublished() != null) {
            require(fields.canView(RESOURCE, "published"));
            query.eq(QualityPlanEntity::getPublished, input.getPublished());
        }
        if (input.getCustomerId() != null) {
            require(fields.canView(RESOURCE, "customerId") && customerAllowed());
            query.eq(QualityPlanEntity::getCustomerId, input.getCustomerId());
        }
        var columns = Map.<String, SFunction<QualityPlanEntity, ?>>of("kind", QualityPlanEntity::getKind,
                "name", QualityPlanEntity::getName, "effectiveDate", QualityPlanEntity::getEffectiveDate,
                "published", QualityPlanEntity::getPublished);
        PageUtil.applyHeaders(input, query, columns).orderByDesc(QualityPlanEntity::getId);
        return design.restrict(query, RESOURCE, input.getExtensionFilter());
    }

    /** 跨模块调用无法依赖 HTTP 结果处理器，投影阶段即剔除受限字段。 */
    private QualityPlanVO project(QualityPlanEntity row) {
        var value = new QualityPlanVO();
        BeanUtils.copyProperties(row, value);
        if (!fields.canView(RESOURCE, "name")) value.setName(null);
        if (!fields.canView(RESOURCE, "kind")) value.setKind(null);
        if (!fields.canView(RESOURCE, "effectiveDate")) value.setEffectiveDate(null);
        if (!fields.canView(RESOURCE, "customerId")) value.setCustomerId(null);
        if (!fields.canView(RESOURCE, "requirement")) value.setRequirement(null);
        if (!fields.canView(RESOURCE, "tolerance")) value.setTolerance(null);
        if (!fields.canView(RESOURCE, "samplingLevel")) value.setSamplingLevel(null);
        if (!fields.canView(RESOURCE, "qualityLevel")) value.setQualityLevel(null);
        if (!fields.canView(RESOURCE, "firstQty")) value.setFirstQty(null);
        if (!fields.canView(RESOURCE, "lastQty")) value.setLastQty(null);
        if (!fields.canView(RESOURCE, "sampleQty")) value.setSampleQty(null);
        if (!fields.canView(RESOURCE, "acceptLimit")) value.setAcceptLimit(null);
        if (!fields.canView(RESOURCE, "rejectLimit")) value.setRejectLimit(null);
        if (!fields.canView(RESOURCE, "published")) value.setPublished(null);
        if (!fields.canView(RESOURCE, "createBy")) value.setCreateBy(null);
        if (!fields.canView(RESOURCE, "createTime")) value.setCreateTime(null);
        if (!fields.canView(RESOURCE, "updateBy")) value.setUpdateBy(null);
        if (!fields.canView(RESOURCE, "updateTime")) value.setUpdateTime(null);
        return value;
    }

    /** 批量取得已授权客户、人员名称与动态值。 */
    private List<QualityPlanVO> views(List<QualityPlanEntity> rows) {
        if (rows.isEmpty()) return List.of();
        var values = rows.stream().map(this::project).toList();
        var ids = values.stream().map(QualityPlanVO::getCustomerId).filter(Objects::nonNull).distinct().toList();
        if (!ids.isEmpty()) {
            require(customerAllowed());
            var names = customers.lambdaQuery().select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                    .in(CustomerArchiveEntity::getId, ids).list().stream().collect(Collectors.toMap(
                            CustomerArchiveEntity::getId, CustomerArchiveEntity::getName));
            for (var value : values) value.setCustomerName(names.get(value.getCustomerId()));
        }
        design.fill(RESOURCE, values);
        users.fillAuditNames(values, RESOURCE, false);
        return values;
    }

    /** 固定列和动态列按同一顺序投影。 */
    public record ExportData(List<QualityPlanExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 复用列表筛选并转换为业务中文名。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(QualityPlanQueryDTO input) {
        require(granted("quality:plan:export"));
        var rows = views(dao.selectList(filtered(input)));
        check(!rows.isEmpty(), "当前筛选没有可导出的记录");
        var fixed = rows.stream().map(row -> {
            var value = new QualityPlanExcelVO();
            BeanUtils.copyProperties(row, value);
            if (row.getKind() != null) value.setKind(KINDS.get(row.getKind()));
            if (row.getPublished() != null) value.setPublished(row.getPublished() ? "已发布" : "草稿");
            return value;
        }).toList();
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.display(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 查询权限和来源均通过时，最多返回最近一百次操作，隐藏原始差异与用户信息。 */
    @Transactional(readOnly = true)
    public List<QualityPlanVO.History> changes(Long id) {
        require(granted("quality:plan:history") && fields.canView(RESOURCE, "published"));
        check(dao.selectOne(visible().eq(QualityPlanEntity::getId, id)) != null, "方案不存在或不可见");
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new QualityPlanVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 复核工作簿范围，空集合不能放大到全量。 */
    public List<Long> extensionIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        var query = visible().select(QualityPlanEntity::getId);
        if (subset != null) query.in(QualityPlanEntity::getId, subset);
        return dao.selectList(query).stream().map(QualityPlanEntity::getId).toList();
    }

    /** 工作簿仅更新动态值，原记录同样受发布状态、来源锁和乐观锁保护。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#id", operation = "修改检验方案动态字段")
    public boolean updateExtensions(Long id, Integer version, Map<String, List<String>> extensions) {
        writable("update");
        var row = draft(id, version);
        verifyCustomer(row.getCustomerId(), true);
        if (!design.save(RESOURCE, id, extensions, false)) return false;
        // 与普通修改使用完整的已锁行，避免可空列被清除。
        write(row);
        return true;
    }

    /** 新建草稿，每次换版均生成独立主键。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增检验方案草稿")
    public Long create(QualityPlanDTO input) {
        writable("add");
        check(input.getId() == null && input.getVersion() == null, "新方案不能指定主键和版本");
        return save(input, null);
    }

    /** 锁定来源及草稿，复核版本再合并显式补丁。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改检验方案草稿")
    public Long update(QualityPlanDTO input) {
        writable("update");
        return save(input, draft(input.getId(), input.getVersion()));
    }

    /** 先鉴权再读取待写内容，新增和修改分别校验各自的写权限。 */
    private Long save(QualityPlanDTO input, QualityPlanEntity old) {
        boolean create = old == null;
        var keys = input.supplied();
        check(!keys.isEmpty() || input.getExtensions() != null && !input.getExtensions().isEmpty(), "请提交修改内容");
        for (String key : keys) {
            require(fields.canView(RESOURCE, key) && fields.canEdit(create ? "qualityPlanCreate" : RESOURCE, key));
        }
        var row = merged(input, old);
        validate(row);
        if (!create && !Objects.equals(row.getCustomerId(), old.getCustomerId())) {
            verifyCustomer(old.getCustomerId(), false);
        }
        verifyCustomer(row.getCustomerId(), true);
        design.validateRequired(RESOURCE, row, old);
        if (create) {
            RequestUtil.verifyCurrentSession();
            check(dao.insert(row) == 1, "新增方案失败，请重试");
            design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        } else {
            // 原单已锁定。同值补丁与动态值均未变化时，避免空操作推进版本或投递事件。
            boolean dynamic = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
            check(dynamic || !row.equals(old), "请提交实际变更");
            write(row);
        }
        log.info("检验方案 - 保存草稿, 主键: {}, 新增: {}", row.getId(), create);
        return row.getId();
    }

    /** 仅复制白名单中实际提交的字段。类型切换时由调用方显式清空不适用的字段。 */
    static QualityPlanEntity merged(QualityPlanDTO input, QualityPlanEntity old) {
        var row = new QualityPlanEntity();
        if (old != null) BeanUtils.copyProperties(old, row);
        else {
            row.setPublished(false);
            row.setVersion(0);
            row.setDeleted(0);
        }
        var keys = input.supplied();
        var ignored = new ArrayList<>(List.of("id", "version"));
        EDITABLE.stream().filter(key -> !keys.contains(key)).forEach(ignored::add);
        BeanUtils.copyProperties(input, row, ignored.toArray(String[]::new));
        if (keys.contains("name")) row.setName(StringUtils.stripToNull(row.getName()));
        if (keys.contains("requirement")) row.setRequirement(StringUtils.stripToNull(row.getRequirement()));
        if (old != null && old.getTolerance() != null && row.getTolerance() != null
                && row.getTolerance().compareTo(old.getTolerance()) == 0) {
            row.setTolerance(old.getTolerance());
        }
        return row;
    }

    /** 草稿与发布执行相同的数量、来源和类型校验。 */
    static void validate(QualityPlanEntity row) {
        check(row.getKind() != null && KINDS.containsKey(row.getKind()) && validDate(row.getEffectiveDate())
                && StringUtils.isNotBlank(row.getName()), "请填写名称、适用类型和生效日");
        boolean aql = "AQL".equals(row.getKind());
        if (aql || row.getSamplingLevel() != null || row.getQualityLevel() != null) {
            check(row.getSamplingLevel() != null && Set.of("I", "II", "III").contains(row.getSamplingLevel())
                    && row.getQualityLevel() != null && Set.of("1.0", "1.5", "2.5", "4.0", "6.5", "10")
                    .contains(row.getQualityLevel()), "请成对填写抽样水平和接收质量限");
        }
        if (!aql) {
            check(StringUtils.isNotBlank(row.getRequirement()), "请填写检验要求");
            check(row.getFirstQty() == null && row.getLastQty() == null && row.getSampleQty() == null
                    && row.getAcceptLimit() == null && row.getRejectLimit() == null, "检验方案不能填写抽检档位数量");
            check(row.getTolerance() == null || row.getTolerance().signum() >= 0, "色差容限不能为负数");
            return;
        }
        check(row.getCustomerId() == null && row.getTolerance() == null, "抽检档位全公司共用，不能填写客户或色差");
        check(row.getFirstQty() != null && row.getLastQty() != null && row.getFirstQty() >= 2
                && row.getFirstQty() <= row.getLastQty() && row.getLastQty() <= 99999999, "请输入有效的批量区间");
        check(row.getSampleQty() != null && row.getSampleQty() > 0 && row.getSampleQty() <= row.getFirstQty(),
                "应抽数量须为正整数且不能超过批量起点");
        check(row.getAcceptLimit() != null && row.getRejectLimit() != null && row.getAcceptLimit() >= 0
                && row.getAcceptLimit() + 1L == row.getRejectLimit() && row.getRejectLimit() <= row.getSampleQty(),
                "拒收下限须比接收上限多 1 且不能超过应抽数量");
    }

    /** 发布不接受业务字段，原草稿发布后永久只读。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "发布检验方案版本")
    public Long publish(QualityPlanDTO.Publish input) {
        writable("publish");
        var row = draft(input.id(), input.version());
        verifyCustomer(row.getCustomerId(), true);
        validate(row);
        if ("AQL".equals(row.getKind())) {
            // 同水平发布先锁一条固定的基础档位，再当前读已发布的重叠段，防止两个空段同时通过。
            check(dao.lockLevel(row.getSamplingLevel()) != null, "基础抽样水平缺失，请核对初始数据");
            var overlap = Wrappers.lambdaQuery(QualityPlanEntity.class).eq(QualityPlanEntity::getKind, "AQL")
                    .eq(QualityPlanEntity::getSamplingLevel, row.getSamplingLevel())
                    .eq(QualityPlanEntity::getQualityLevel, row.getQualityLevel())
                    .eq(QualityPlanEntity::getPublished, true)
                    .eq(QualityPlanEntity::getEffectiveDate, row.getEffectiveDate())
                    .le(QualityPlanEntity::getFirstQty, row.getLastQty())
                    .ge(QualityPlanEntity::getLastQty, row.getFirstQty()).last("LIMIT 1 FOR UPDATE");
            check(dao.selectOne(overlap) == null, "同一生效日已有重叠的抽检档位");
        }
        row.setPublished(true);
        try {
            write(row);
        } catch (DuplicateKeyException conflict) {
            log.error("检验方案 - 同日发布冲突, 主键: {}", row.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "同类型、客户及生效日已有发布版本");
        }
        log.info("检验方案 - 发布, 主键: {}", row.getId());
        return row.getId();
    }

    /** 锁定授权可见行，复核发布状态。写入前由调用点按是否更换来源复核客户。 */
    private QualityPlanEntity draft(Long id, Integer version) {
        require(fields.canView(RESOURCE, "published"));
        check(id != null && version != null, EXPIRED);
        var row = dao.selectOne(visible().eq(QualityPlanEntity::getId, id).last("FOR UPDATE"));
        check(row != null && Objects.equals(version, row.getVersion()), EXPIRED);
        check(Boolean.FALSE.equals(row.getPublished()), "已发布方案只读，请新增版本");
        return row;
    }

    /** 新版本号由框架生成，受影响行数必须为一。 */
    private void write(QualityPlanEntity row) {
        // 等待草稿、客户或档位锁期间角色可能变化，事务内最后一次写入前复核。
        RequestUtil.verifyCurrentSession();
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(dao.updateById(row) == 1, EXPIRED);
    }

    /** 写入前复核当前登录会话与操作权限。 */
    private static void writable(String action) {
        require(granted(QUERY) && granted("quality:plan:" + action));
        RequestUtil.verifyCurrentSession();
    }

    /** 业务与开放平台使用同一个权限上下文。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains(permission);
    }

    /** 数据库日期支持范围。 */
    private static boolean validDate(LocalDate value) {
        return value != null && value.getYear() >= 1000 && value.getYear() <= 9999;
    }

    /** 权限错误不返回受控的客户或参数。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("检验方案 - 无操作权限, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对检验方案、客户来源和字段权限");
        }
    }

    /** 业务错误统一转换为可操作提示。 */
    private static void check(boolean condition, String reason) {
        if (!condition) {
            log.error("检验方案 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }
}
