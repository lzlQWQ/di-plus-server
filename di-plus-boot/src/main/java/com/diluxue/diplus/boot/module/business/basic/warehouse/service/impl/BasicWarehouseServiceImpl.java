package com.diluxue.diplus.boot.module.business.basic.warehouse.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationReferenceGuard;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.boot.module.business.basic.company.dao.BasicCompanyDao;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仓库档案：统一处理授权、当前读、变更和导入。
 * @author lzl
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class BasicWarehouseServiceImpl extends ServiceImpl<BasicWarehouseDao, BasicWarehouseEntity> implements BasicWarehouseService {
    @Resource
    private AutomationReferenceGuard automationReferenceGuard;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 当前档案的字段目录。 */
    private static final String RESOURCE = "basicWarehouse";
    /** 网页分页和导出共用排序，导出不继承前端页码。 */
    private static final int EXPORT_SIZE = 500;

    private final ObjectProvider<BasicWarehouseService> self;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final UserService users;
    private final CustomerArchiveDao customers;
    private final BizNoUtil numbers;
    private final DepartmentDao departments;
    private final BasicCompanyDao companies;
    private final DictDao dicts;
    private final DictDataDao dictData;
    private final BasicLocationDao locations;
    private final RoleDataScopeService roles;
    private final DataScopeOperations dataScope;

    /** 权限与数据错误：记录安全的业务原因 -> 由统一异常链返回，不暴露范围外对象。 */
    private static BusinessException failure(UserErrorCode code, String reason) {
        // 不记录关联值及原始表单。
        log.error("仓库档案 - 操作被拒绝, reason: {}", reason);
        return new BusinessException(code, reason);
    }

    /** 业务条件不成立时整笔失败。 */
    private static void check(boolean allowed, String reason) {
        if (!allowed) throw failure(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 版本或原归属发生变化时拒绝覆盖。 */
    private static void current(boolean unchanged) {
        if (!unchanged) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新后核对");
    }

    /** 对分支、引用、专用动作分别核对授权。 */
    private static void require(boolean authorized) {
        if (!authorized) throw failure(UserErrorCode.NO_PERMISSION, "缺少仓库操作权限或超出授权范围");
    }

    /** 核对当前账号来源菜单权限，不以字段可见代替。 */
    private static boolean can(String action) {
        // 和管理端登录使用同一权限集合。
        return StpAdminUtil.hasPermission(action);
    }

    /** 只接受全部仓库或明确列出的主键，不按部门或上级推断。 */
    private static boolean includes(ResolvedDataScope scope, Long id) {
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id);
    }

    /** 获取操作范围，空集合不允许执行任何写入。 */
    private ResolvedDataScope writable() {
        return resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
    }

    /** 取当前可见仓库，包含本人有操作权的仓库。 */
    private ResolvedDataScope readable() {
        return resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
    }

    /** 业务动作的提交集合仅可包含本操作允许的参数，包括显式清空。 */
    private void restrict(BasicWarehouseUpdateDTO input, Set<String> allowed) {
        // 读取绑定前记录的请求字段，而非根据值是否非空推断。
        var submitted = RequestUtil.getSubmittedProperties(input);
        check(submitted == null || allowed.containsAll(submitted), "专用操作不能同时提交其他字段");
    }

    /** 客户至少有一个可用标签才允许关联和回显。 */
    private boolean canReadCustomers() {
        return can("customer:archive:query") && (fields.canView("customer", "code") || fields.canView("customer", "name"));
    }

    /** 事务内发号 -> 写入完整档案，业务键冲突不改成更新。 */
    private Long insert(BasicWarehouseEntity row) {
        // 自动号仅在进入持久化时生成，导入已在同一事务内批量分配。
        if (row.getCode() == null) {
            row.setAutoCode(true);
            row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_WAREHOUSE));
        } else if (row.getAutoCode() == null) {
            row.setAutoCode(false);
        }
        // 避免等待行锁时会话已被撤销。
        RequestUtil.verifyCurrentSession();
        try {
            // 由 ORM 分配雪花主键。
            check(super.save(row), "仓库保存失败");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "仓库编码或名称已存在");
        }
        return row.getId();
    }

    /** 事务中通过代理调用：使用已复核数据 -> 按真实主键生成新增快照。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "导入新增仓库")
    public Long insertPrepared(BasicWarehouseEntity row) {
        // Excel 走独立插入路径，不能省略模块必填校验。
        Long id = insert(row);
        pageFields.save("basicWarehouse", id, null, true);
        return id;
    }

    /** 更新时以原版本和原授权归属限定写入，只有实际差异触发修改。 */
    private void persist(BasicWarehouseEntity old, LambdaUpdateWrapper<BasicWarehouseEntity> changes) {
        // 所属仓库或仓库主键精确匹配，不能把未授权记录带进更新。
        require(includes(writable(), old.getId()));
        changes.eq(BasicWarehouseEntity::getId, old.getId())
                .eq(BasicWarehouseEntity::getEnabled, old.getEnabled());
        // 版本交给 MyBatis-Plus 乐观锁插件统一递增。
        var patch = new BasicWarehouseEntity();
        patch.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            // 更新丢失时整笔回滚，避免关系已改而主表未改。
            current(super.update(patch, changes));
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "仓库编码或名称已存在");
        }
    }

    /** 先检查用途与目标，再按真实查询范围生成导航树或候选。 */
    @Override
    public List<BasicWarehouseVO> queryTree(BasicWarehouseQueryDTO query) {
        // 授权入口不允许夹带业务筛选，不借角色菜单读取整棵业务树。
        String purpose = query.getPurpose();
        check(purpose == null || !hasHeaders(query), "授权和选仓不支持业务表头条件");
        if ("grantRead".equals(purpose) || "grantOperate".equals(purpose)) return grants(query);
        require(can("basic:warehouse:query"));
        check(query.getRoleId() == null && query.getUserId() == null, "业务查询不能指定授权目标");
        // 仓库授权不沿父子传播，导航只保留已授权上级。
        var scope = readable();
        var ordered = ordered(scope, false, query);
        if (purpose != null) {
            // 移动目标另取操作范围；普通引用目的仅检查查看范围。
            var target = "parent".equals(purpose) || "locationTarget".equals(purpose) ? writable() : scope;
            return ordered.stream().filter(row -> includes(target, row.getId()) && eligible(row, purpose))
                    .map(row -> option(row, true)).filter(Objects::nonNull).toList();
        }
        // 直接命中与仅导航节点分开，避免导出误包含上级。
        Set<Long> hits = matches(query, ordered);
        Set<Long> shown = new HashSet<>(hits);
        if (fields.canView(RESOURCE, "parentId")) {
            // 子节点总在父节点之后，逆序一趟即可补足可见祖先。
            for (var node : ordered.reversed()) {
                if (shown.contains(node.getId())) shown.add(node.getParentId());
            }
        }
        var result = views(ordered.stream().filter(row -> shown.contains(row.getId())).toList(), false, scope);
        result.forEach(row -> row.setMatched(hits.contains(row.getId())));
        return result;
    }

    /** 用途白名单：先限制启用及根，再按仓库类型区分引用场景。 */
    private static boolean eligible(BasicWarehouseEntity row, String purpose) {
        if (!row.getEnabled()) return false;
        if ("parent".equals(purpose)) return true;
        if (row.getParentId() == null) return false;
        return switch (purpose) {
            case "customer" -> WarehouseTypeEnum.of(row.getType()).customerTarget();
            case "transfer" -> WarehouseTypeEnum.of(row.getType()).transferTarget();
            case "material", "locationTarget" -> true;
            default -> false;
        };
    }

    /** 校验唯一授权对象，角色只读返回配置交集，编辑返回完整授权目录。 */
    private List<BasicWarehouseVO> grants(BasicWarehouseQueryDTO query) {
        check((query.getRoleId() != null) != (query.getUserId() != null)
                && query.getWarehouse() == null && query.getProduceUnit() == null, "请指定唯一的授权目标");
        Set<Long> configured = null;
        if (query.getRoleId() != null) {
            // 原角色查询自带账号有效性与目标角色检查。
            boolean edit = can("system:role:dataScope:update");
            require(edit || can("system:role:query"));
            var items = roles.getRoleDataScopeList(query.getRoleId());
            if (!edit) {
                var type = "grantOperate".equals(query.getPurpose()) ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY;
                // 全部只由授权配置显示文字，不返回候选或主键占位。
                configured = items.stream().filter(item -> type.equalsValue(item.getDataScopeType())
                                && DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(item.getViewType()))
                        .flatMap(item -> item.getWarehouseIds().stream()).collect(Collectors.toSet());
                if (configured.isEmpty()) return List.of();
            }
        } else {
            // 个人选仓复核 USER 范围，不加载目标账号的其他授权信息。
            require(can("system:user:permission:update"));
            var target = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId)
                    .eq(UserEntity::getId, query.getUserId());
            require(users.getOne(dataScope.query(target, DataScopeTypeEnum.USER,
                    UserEntity::getDepartmentId, UserEntity::getId)) != null);
        }
        // 只读配置已按本人查询范围裁剪，授权编辑不受本人业务范围限制。
        var result = new ArrayList<BasicWarehouseVO>();
        for (var row : orderedRows(configured, true)) {
            var item = option(row, false);
            if (item != null) result.add(item);
        }
        return result;
    }

    /** 构造最小可见标签，不能用主键代替不可读的业务文本。 */
    private BasicWarehouseVO option(BasicWarehouseEntity source, boolean business) {
        var row = new BasicWarehouseVO();
        if (fields.canView(RESOURCE, "code")) row.setCode(source.getCode());
        if (fields.canView(RESOURCE, "name")) row.setName(source.getName());
        if (row.getCode() == null && row.getName() == null) return null;
        row.setId(source.getId());
        if (business) row.setRoot(source.getParentId() == null);
        return row;
    }

    /** 执行流程：区分原始树与业务表头 → 关联选仓和授权入口保持原始顺序。 */
    private static boolean hasHeaders(BasicWarehouseQueryDTO query) {
        return query.getHeaderSort() != null || query.getHeaderFilters() != null && !query.getHeaderFilters().isEmpty()
                || StringUtils.isNotBlank(query.getExtensionFilter());
    }

    /** 只按范围和同级排序读取骨架，迭代先序展开，不按上级推导授权。 */
    private List<BasicWarehouseEntity> ordered(ResolvedDataScope scope, boolean compact, BasicWarehouseQueryDTO query) {
        if (scope.kind() != ResolvedDataScope.Kind.ALL && scope.kind() != ResolvedDataScope.Kind.WAREHOUSES) return List.of();
        if (hasHeaders(query)) {
            // 合成的仓库列仅按有权查看的部分生成，不能通过排序推测另一半。
            PageUtil.validateHeaders(query);
            boolean name = fields.canView(RESOURCE, "name");
            boolean code = fields.canView(RESOURCE, "code");
            boolean identity = query.getHeaderSort() != null && "identity".equals(query.getHeaderSort().getField())
                    || query.getHeaderFilters() != null && query.getHeaderFilters().stream().anyMatch(item -> "identity".equals(item.getField()));
            require(!identity || name || code);
            query.prepareFilters(pageFields, RESOURCE, query.getExtensionFilter());
            var rows = super.baseMapper.selectHeaderTree(query, scope, name, code, compact);
            // 无上级查看权限时前端显示平表，表头排序也不能按不可见父级分组。
            return query.getHeaderSort() != null && !fields.canView(RESOURCE, "parentId") ? rows : preorder(rows);
        }
        return orderedRows(scope.kind() == ResolvedDataScope.Kind.ALL ? null : scope.warehouseIds(), compact);
    }

    /** 按主键集合读取并排序，null 表示完整目录。 */
    private List<BasicWarehouseEntity> orderedRows(Collection<Long> ids, boolean compact) {
        // 导出与授权只保留定位、排序和标签，不预加载所有导出字段。
        var query = super.lambdaQuery();
        if (compact) query.select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getParentId,
                BasicWarehouseEntity::getSortOrder, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName,
                BasicWarehouseEntity::getProduceUnit);
        if (ids != null) query.in(BasicWarehouseEntity::getId, ids);
        return preorder(query.orderByAsc(BasicWarehouseEntity::getSortOrder, BasicWarehouseEntity::getId).list());
    }

    /** 执行流程：按已排序的兄弟节点建索引 → 逐级展开，保持父节点在子节点之前。 */
    static List<BasicWarehouseEntity> preorder(List<BasicWarehouseEntity> rows) {
        // 隐藏上级下的可见节点独立展示；不可见的父键不参与输出。
        var visible = rows.stream().map(BasicWarehouseEntity::getId).collect(Collectors.toSet());
        var children = new HashMap<Long, List<BasicWarehouseEntity>>();
        var pending = new ArrayDeque<BasicWarehouseEntity>();
        for (var row : rows) {
            if (visible.contains(row.getParentId())) {
                children.computeIfAbsent(row.getParentId(), id -> new ArrayList<>()).add(row);
            } else pending.addLast(row);
        }
        var result = new ArrayList<BasicWarehouseEntity>();
        while (!pending.isEmpty()) {
            var row = pending.removeFirst();
            result.add(row);
            for (var child : children.getOrDefault(row.getId(), List.of()).reversed()) pending.addFirst(child);
        }
        return result;
    }

    /** 两个筛选条件同时满足，根只用于导航。 */
    private Set<Long> matches(BasicWarehouseQueryDTO query, List<BasicWarehouseEntity> rows) {
        // 空筛选展示根，导出时单独排除。
        String word = StringUtils.stripToEmpty(query.getWarehouse());
        String unit = StringUtils.stripToEmpty(query.getProduceUnit());
        boolean code = fields.canView(RESOURCE, "code");
        boolean name = fields.canView(RESOURCE, "name");
        require(word.isEmpty() || code || name);
        require(unit.isEmpty() || fields.canView(RESOURCE, "produceUnit"));
        boolean checkHeaders = hasHeaders(query);
        return rows.stream().filter(row -> !checkHeaders || Boolean.TRUE.equals(row.getHeaderMatch()))
                .filter(row -> word.isEmpty() || code && row.getCode().contains(word) || name && row.getName().contains(word))
                .filter(row -> unit.isEmpty() || StringUtils.contains(row.getProduceUnit(), unit))
                .map(BasicWarehouseEntity::getId).collect(Collectors.toSet());
    }

    /** 按授权精确定位，越界与不存在使用同一提示。 */
    @Override
    public BasicWarehouseVO queryDetail(Long id) {
        var scope = readable();
        var row = includes(scope, id) ? super.getById(id) : null;
        if (row == null || row.getParentId() == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "仓库不存在或不可访问");
        return views(List.of(row), true, scope).get(0);
    }

    /** 批量获取可见来源：先提取非空引用，再按唯一主键加载。 */
    private static <T> Set<Long> ids(List<T> rows, Function<T, Long> getter) {
        return rows.stream().map(getter).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** 同一批次按来源权限组装标签，隐藏的关联不返回占位主键。 */
    private List<BasicWarehouseVO> views(List<BasicWarehouseEntity> rows, boolean detail, ResolvedDataScope scope) {
        if (rows.isEmpty()) return List.of();
        // 每类来源最多一次查询，使用数据库授权范围而非缓存中的候选。
        var result = BeanUtil.copyList(rows, BasicWarehouseVO.class);
        var companyIds = ids(rows, BasicWarehouseEntity::getCompanyId);
        Map<Long, BasicCompanyEntity> companyMap = !companyIds.isEmpty() && fields.canView(RESOURCE, "companyId")
                && can("basic:company:query") && fields.canView("basicCompany", "name")
                ? companies.selectByIds(companyIds).stream().collect(Collectors.toMap(BasicCompanyEntity::getId, Function.identity())) : Map.of();
        var departmentIds = ids(rows, BasicWarehouseEntity::getDepartmentId);
        Map<Long, DepartmentEntity> departmentMap = !departmentIds.isEmpty() && fields.canView(RESOURCE, "departmentId")
                && can("system:department:query") ? departments.selectList(Wrappers.lambdaQuery(DepartmentEntity.class)
                .in(DepartmentEntity::getId, departmentIds).eq(DepartmentEntity::getDeleted, 0)).stream()
                .collect(Collectors.toMap(DepartmentEntity::getId, Function.identity())) : Map.of();
        var customerIds = ids(rows, BasicWarehouseEntity::getCustomerId);
        Map<Long, CustomerArchiveEntity> customerMap = !customerIds.isEmpty() && fields.canView(RESOURCE, "customerId")
                && canReadCustomers() ? customers.selectList(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getCode, CustomerArchiveEntity::getName)
                .in(CustomerArchiveEntity::getId, customerIds)).stream().collect(Collectors.toMap(CustomerArchiveEntity::getId, Function.identity())) : Map.of();
        // 调入仓和上级共享授权范围，调入库位还需校验实际归属。
        var warehouseIds = ids(rows, BasicWarehouseEntity::getParentId);
        warehouseIds.addAll(ids(rows, BasicWarehouseEntity::getWarehouseInId));
        warehouseIds.removeIf(id -> !includes(scope, id));
        Map<Long, BasicWarehouseEntity> warehouseMap = warehouseIds.isEmpty() ? Map.of() : super.listByIds(warehouseIds)
                .stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, Function.identity()));
        var locationIds = ids(rows, BasicWarehouseEntity::getLocationInId);
        Map<Long, BasicLocationEntity> locationMap = !locationIds.isEmpty() && fields.canView(RESOURCE, "locationInId")
                && can("basic:location:query") ? locations.selectByIds(locationIds).stream()
                .filter(row -> includes(scope, row.getWarehouseId())).collect(Collectors.toMap(BasicLocationEntity::getId, Function.identity())) : Map.of();
        for (var row : result) {
            // 区分固定根与因权限平铺的节点。
            row.setRoot(row.getParentId() == null);
            var parent = row.getParentId() == null ? null : warehouseMap.get(row.getParentId());
            if (parent == null || !fields.canView(RESOURCE, "parentId")) row.setParentId(null);
            else if (fields.canView(RESOURCE, "name")) row.setParentName(parent.getName());
            if (row.getCustomerId() != null) {
                var source = customerMap.get(row.getCustomerId());
                if (source == null) row.setCustomerId(null);
                else {
                    if (fields.canView("customer", "code")) row.setCustomerCode(source.getCode());
                    if (fields.canView("customer", "name")) row.setCustomerName(source.getName());
                }
            }
            if (row.getCompanyId() != null) {
                var source = companyMap.get(row.getCompanyId());
                if (source == null) row.setCompanyId(null);
                else row.setCompanyName(source.getName());
            }
            if (row.getDepartmentId() != null) {
                var source = departmentMap.get(row.getDepartmentId());
                if (source == null) row.setDepartmentId(null);
                else row.setDepartmentName(source.getDepartmentName());
            }
            // 两级引用单独裁剪，不能通过库位标签反查无权仓库。
            if (row.getWarehouseInId() != null) {
                var target = warehouseMap.get(row.getWarehouseInId());
                if (target == null || !fields.canView(RESOURCE, "warehouseInId")
                        || !fields.canView(RESOURCE, "code") && !fields.canView(RESOURCE, "name")) row.setWarehouseInId(null);
                else {
                    if (fields.canView(RESOURCE, "code")) row.setWarehouseInCode(target.getCode());
                    if (fields.canView(RESOURCE, "name")) row.setWarehouseInName(target.getName());
                    if (fields.canView(RESOURCE, "enabled")) row.setWarehouseInEnabled(target.getEnabled());
                }
            }
            if (row.getLocationInId() != null) {
                var target = locationMap.get(row.getLocationInId());
                if (target == null || !fields.canView("basicLocation", "code") && !fields.canView("basicLocation", "name")) row.setLocationInId(null);
                else {
                    if (fields.canView("basicLocation", "code")) row.setLocationInCode(target.getCode());
                    if (fields.canView("basicLocation", "name")) row.setLocationInName(target.getName());
                    if (fields.canView("basicLocation", "enabled")) row.setLocationInEnabled(target.getEnabled());
                }
            }
        }
        // 按审计查看权批量回填人员姓名，普通列表移除人员主键。
        users.fillAuditNames(result, RESOURCE, detail);
        return result;
    }

    /** 响应只在仓库查询权和新仓范围同时可用时暴露主键。 */
    @Override
    public Long visibleId(Long id) {
        return can("basic:warehouse:query") && includes(readable(), id) ? id : null;
    }

    /** 先锁固定根，所在事务内任何树和引用操作都遵守同一顺序。 */
    private Long lockRoot() {
        Long id = super.baseMapper.lockRoot();
        check(id != null, "仓库根目录未初始化");
        return id;
    }

    /** 以最新锁定记录和原版本定位普通仓库，根不允许作为操作对象。 */
    private BasicWarehouseEntity locked(Long id, Integer version) {
        // 授权不能由提交的上级推断。
        require(includes(writable(), id));
        var rows = super.baseMapper.lockByIds(List.of(id));
        current(!rows.isEmpty() && Objects.equals(version, rows.getFirst().getVersion()));
        check(rows.getFirst().getParentId() != null, "不能修改根目录");
        return rows.getFirst();
    }

    /** 锁定新来源，按公司、部门、客户的约定顺序校验；旧关联不因停用而丢失。 */
    private void lockSources(BasicWarehouseEntity input, BasicWarehouseEntity original) {
        if (input.getCompanyId() != null && (original == null || !input.getCompanyId().equals(original.getCompanyId()))) {
            require(can("basic:company:query") && fields.canView("basicCompany", "name"));
            check(companies.selectOne(Wrappers.lambdaQuery(BasicCompanyEntity.class)
                    .eq(BasicCompanyEntity::getId, input.getCompanyId()).eq(BasicCompanyEntity::getDisabledFlag, false)
                    .last("FOR SHARE")) != null, "公司不可用");
        }
        if (input.getDepartmentId() != null && (original == null || !input.getDepartmentId().equals(original.getDepartmentId()))) {
            require(can("system:department:query"));
            check(departments.lockId(input.getDepartmentId()) != null, "部门不可用");
        }
        if (input.getCustomerId() != null && (original == null || !input.getCustomerId().equals(original.getCustomerId()))) {
            require(canReadCustomers());
            var customer = customers.selectForUpdate(input.getCustomerId());
            check(customer != null && CustomerStatusEnum.ENABLED.equalsValue(customer.getStatus()), "客户不可用");
        }
    }

    /** 锁定调入仓库与所属库位，禁止通过不可见目标或错误归属建立新引用。 */
    private void transfer(BasicWarehouseEntity row, BasicWarehouseEntity old) {
        // 已保存且未变的引用允许保留停用历史。
        if (old != null && Objects.equals(row.getWarehouseInId(), old.getWarehouseInId())
                && Objects.equals(row.getLocationInId(), old.getLocationInId())) return;
        if (row.getWarehouseInId() == null) {
            check(row.getLocationInId() == null, "请选择调入仓库");
            return;
        }
        require(can("basic:warehouse:query") && includes(readable(), row.getWarehouseInId())
                && (fields.canView(RESOURCE, "name") || fields.canView(RESOURCE, "code")));
        // 根锁内按当前读检查目标资格。
        var targets = super.baseMapper.lockByIds(List.of(row.getWarehouseInId()));
        check(!targets.isEmpty() && eligible(targets.getFirst(), "transfer"), "调入仓库不可用");
        if (row.getLocationInId() != null) {
            require(can("basic:location:query") && (fields.canView("basicLocation", "name") || fields.canView("basicLocation", "code")));
            var bins = locations.lockByIds(List.of(row.getLocationInId()));
            check(!bins.isEmpty() && bins.getFirst().getEnabled() && row.getWarehouseInId().equals(bins.getFirst().getWarehouseId()),
                    "调入库位必须启用且属于调入仓库");
        }
    }

    /** 依据最终类型检查受影响的引用，反查不得按操作者范围裁剪。 */
    private void validateType(BasicWarehouseEntity row, BasicWarehouseEntity old) {
        var type = WarehouseTypeEnum.of(row.getType());
        if (Boolean.TRUE.equals(row.getCardAgainIn()) && !type.multipleReceipts()) {
            if (old != null && old.getCardAgainIn() && !row.getType().equals(old.getType())) {
                // 切换类型时必须有对应联动字段修改权。
                fields.requireEdit(RESOURCE, "cardAgainIn");
                row.setCardAgainIn(false);
            } else throw failure(UserErrorCode.PARAM_ERROR, "只有半成品仓和裁片仓允许多次入库");
        }
        if (old == null || row.getType().equals(old.getType())) return;
        // 更换用途会使本仓既有库存或默认规则与权限候选不一致。
        check(!super.baseMapper.usageLocked(row.getId()), "仓库已有有效业务或默认规则引用，不能更换类型");
        if (!type.customerTarget()) {
            // 查询全部当前有效默认仓引用。
            check(customers.selectList(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                    .select(CustomerArchiveEntity::getId).eq(CustomerArchiveEntity::getWarehouseId, row.getId())
                    .last("LIMIT 1 FOR SHARE")).isEmpty(), "仓库仍为客户默认仓库，请先解除引用");
        }
        if (!type.transferTarget()) {
            // 自引用也以合并后的值判断，不能保留无效目标。
            check(!Objects.equals(row.getWarehouseInId(), row.getId()) && super.lambdaQuery()
                    .select(BasicWarehouseEntity::getId).eq(BasicWarehouseEntity::getWarehouseInId, row.getId())
                    .ne(BasicWarehouseEntity::getId, row.getId()).last("LIMIT 1 FOR SHARE").list().isEmpty(),
                    "仓库仍被用作调入仓库，请先解除引用");
        }
    }

    /** 新选生产单位只接受加工厂共用字典中的有效显示文字。 */
    private void produceUnit(BasicWarehouseEntity row, BasicWarehouseEntity old) {
        if (row.getProduceUnit() == null || old != null && Objects.equals(old.getProduceUnit(), row.getProduceUnit())) return;
        var dict = dicts.selectByCode("partner_produce_unit");
        check(dict != null && !dict.getDisabledFlag() && dictData.exists(Wrappers.lambdaQuery(DictDataEntity.class)
                .eq(DictDataEntity::getDictId, dict.getId()).eq(DictDataEntity::getDeleted, 0)
                .eq(DictDataEntity::getDisabledFlag, false).eq(DictDataEntity::getDataLabel, row.getProduceUnit())), "请选择有效生产单位");
    }

    /** 在可操作且启用的上级末尾追加节点，父级已由根锁保护。 */
    private int append(Long parentId) {
        require(includes(writable(), parentId));
        var parents = super.baseMapper.lockByIds(List.of(parentId));
        check(!parents.isEmpty() && parents.getFirst().getEnabled(), "上级仓库不可用");
        // 不依赖曾经删除过的同级数量。
        var tail = super.lambdaQuery().select(BasicWarehouseEntity::getSortOrder)
                .eq(BasicWarehouseEntity::getParentId, parentId)
                .orderByDesc(BasicWarehouseEntity::getSortOrder).last("LIMIT 1 FOR UPDATE").one();
        return tail == null ? 1 : Math.addExact(tail.getSortOrder(), 1);
    }

    /** 客户服务已按根、客户顺序加锁并排除已有仓库，只采用已锁定的客户数据。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "客户自动建立成品仓")
    public Long create(CustomerArchiveEntity lockedCustomer) {
        // 客户保存入口已校验本次自动建仓勾选，仓库侧核实将读取的客户名称。
        require(fields.canView("customer", "name"));
        // 自动建仓与手工选客使用不同的授权入口，关联对象来自当前客户保存事务。
        var input = new BasicWarehouseAddDTO();
        input.setName(lockedCustomer.getName());
        input.setCustomerId(lockedCustomer.getId());
        return create(input, true);
    }

    /** 手工新建：根锁 -> 来源 -> 上级和调入目标 -> 真实主键。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增仓库")
    public Long create(BasicWarehouseAddDTO input) {
        return create(input, false);
    }

    /** 两个受审入口共用必填权限、普通仓默认值、上级范围、顺序和编号。 */
    private Long create(BasicWarehouseAddDTO input, boolean fromCustomer) {
        require(can("basic:warehouse:add"));
        fields.requireEdit(RESOURCE, "name");
        fields.requireEdit(RESOURCE, "parentId");
        if (input.getCustomerId() != null) fields.requireEdit(RESOURCE, "customerId");
        Long rootId = lockRoot();
        var row = BeanUtil.copy(input, BasicWarehouseEntity.class);
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(row.getName().strip());
        if (row.getType() == null) row.setType(WarehouseTypeEnum.FINISHED.getValue());
        if (row.getWarehouseType() == null) row.setWarehouseType(WarehouseQualityEnum.STANDARD.getValue());
        // 其余可省略开关使用表结构统一默认值。
        if (fromCustomer) row.setParentId(rootId);
        else lockSources(row, null);
        produceUnit(row, null);
        row.setSortOrder(append(row.getParentId()));
        validateType(row, null);
        transfer(row, null);
        // 客户自动建仓与手工建仓使用同一套动态字段规则。
        Long id = insert(row);
        pageFields.save("basicWarehouse", id, input.getExtensions(), true);
        return id;
    }

    /** 合并已授权的输入，联动修改必须经过相应字段的修改权检查。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改仓库")
    public void update(BasicWarehouseUpdateDTO input) {
        check(input.getTargetParentId() == null && input.getDirection() == null && input.getAdjacentId() == null
                && input.getAdjacentVersion() == null, "编辑不能同时移动或换序");
        // 变更来源前先锁根，再按来源顺序取得锁。随后复核提交版本。
        boolean related = List.of("type", "warehouseInId", "locationInId", "customerId", "companyId", "departmentId", "enabled")
                .stream().anyMatch(key -> fields.submitted(input, key));
        if (related) {
            lockRoot();
            require(includes(writable(), input.getId()));
            lockSources(BeanUtil.copy(input, BasicWarehouseEntity.class), super.getById(input.getId()));
        }
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, BasicWarehouseUpdateDTO.class), input);
        var row = BeanUtil.copy(old, BasicWarehouseEntity.class);
        BeanUtil.copyProperties(merged, row);
        if (fields.submitted(input, "code")) row.setCode(row.getCode().strip());
        row.setName(row.getName().strip());
        if (!Objects.equals(old.getWarehouseInId(), row.getWarehouseInId()) && old.getLocationInId() != null) {
            fields.requireEdit(RESOURCE, "locationInId");
            if (!fields.submitted(input, "locationInId")) row.setLocationInId(null);
        }
        produceUnit(row, old);
        validateType(row, old);
        transfer(row, old);
        var patch = changes(old, row);
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicWarehouse", input.getId(), input.getExtensions(), false);
        if (extensionsChanged || StringUtils.isNotBlank(patch.getSqlSet())) persist(old, patch);
    }

    /** 从指定顶点按层核实完整分支的操作权，并检查新上级是否位于其中。 */
    private void branch(Long top, Long destination, ResolvedDataScope scope) {
        List<Long> level = List.of(top);
        while (!level.isEmpty()) {
            // 隐藏节点仍然参与授权检查，拒绝整枝越界。
            for (Long id : level) {
                require(includes(scope, id));
                check(!id.equals(destination), "不能移动到自身或下级仓库");
            }
            // 固定根串行化结构变更，使用当前读保证能看到之前提交的子节点。
            level = super.lambdaQuery().select(BasicWarehouseEntity::getId).in(BasicWarehouseEntity::getParentId, level)
                    .orderByAsc(BasicWarehouseEntity::getId).last("FOR SHARE").list().stream().map(BasicWarehouseEntity::getId).toList();
        }
    }

    /** 核对新旧上级和完整分支；同父不改，跨父只更新顶点。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "移动仓库")
    public void move(BasicWarehouseUpdateDTO input) {
        restrict(input, Set.of("id", "version", "targetParentId"));
        fields.requireEdit(RESOURCE, "parentId");
        lockRoot();
        var row = locked(input.getId(), input.getVersion());
        var scope = writable();
        require(includes(scope, row.getParentId()) && includes(scope, input.getTargetParentId()));
        branch(row.getId(), input.getTargetParentId(), scope);
        if (row.getParentId().equals(input.getTargetParentId())) return;
        int position = append(input.getTargetParentId());
        persist(row, Wrappers.lambdaUpdate(BasicWarehouseEntity.class).set(BasicWarehouseEntity::getParentId, input.getTargetParentId())
                .set(BasicWarehouseEntity::getSortOrder, position));
    }

    /** 当前真实邻居和两棵分支都通过校验后才交换，逐项通过代理记账。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void order(BasicWarehouseUpdateDTO input) {
        restrict(input, Set.of("id", "version", "direction", "adjacentId", "adjacentVersion"));
        fields.requireEdit(RESOURCE, "sortOrder");
        boolean up = "UP".equals(input.getDirection());
        require(can(up ? "basic:warehouse:up" : "basic:warehouse:down") && fields.canView(RESOURCE, "parentId"));
        lockRoot();
        var scope = writable();
        require(includes(scope, input.getId()) && includes(scope, input.getAdjacentId()));
        var pair = super.baseMapper.lockByIds(List.of(input.getId(), input.getAdjacentId()));
        current(pair.size() == 2);
        var first = pair.getFirst().getId().equals(input.getId()) ? pair.getFirst() : pair.getLast();
        var second = pair.getFirst() == first ? pair.getLast() : pair.getFirst();
        current(first.getVersion().equals(input.getVersion()) && second.getVersion().equals(input.getAdjacentVersion()));
        check(first.getParentId() != null && first.getParentId().equals(second.getParentId()), "请选择相邻的同级仓库");
        require(includes(readable(), first.getParentId()));
        // 不以筛选树中的相邻位置代替真实相邻位置。
        var neighbor = super.lambdaQuery().eq(BasicWarehouseEntity::getParentId, first.getParentId())
                .lt(up, BasicWarehouseEntity::getSortOrder, first.getSortOrder())
                .gt(!up, BasicWarehouseEntity::getSortOrder, first.getSortOrder())
                .orderBy(true, !up, BasicWarehouseEntity::getSortOrder).last("LIMIT 1 FOR SHARE").one();
        current(neighbor != null && neighbor.getId().equals(second.getId()));
        branch(first.getId(), null, scope);
        branch(second.getId(), null, scope);
        int oldOrder = first.getSortOrder();
        first.setSortOrder(second.getSortOrder());
        second.setSortOrder(oldOrder);
        self.getObject().updatePrepared(first);
        self.getObject().updatePrepared(second);
    }

    /** 删除时统一复核子节点、库位及反向引用。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除仓库")
    public void delete(BasicWarehouseUpdateDTO input) {
        restrict(input, Set.of("id", "version"));
        lockRoot();
        var row = locked(input.getId(), input.getVersion());
        check(!super.baseMapper.referenced(row.getId()), "仓库有下级、库位或已被引用，不能删除");
        automationReferenceGuard.requireUnusedWarehouse(row.getId());
        persist(row, Wrappers.lambdaUpdate(BasicWarehouseEntity.class).set(BasicWarehouseEntity::getDeleted, true));
    }

    /** 对已锁定的目标重新核验原版本，只维护顺序或导入允许修改的名称。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#row.id", operation = "调整仓库顺序或导入名称")
    public void updatePrepared(BasicWarehouseEntity row) {
        var old = locked(row.getId(), row.getVersion());
        var patch = Wrappers.lambdaUpdate(BasicWarehouseEntity.class)
                .set(!old.getName().equals(row.getName()), BasicWarehouseEntity::getName, row.getName())
                .set(row.getSortOrder() != null && !row.getSortOrder().equals(old.getSortOrder()), BasicWarehouseEntity::getSortOrder, row.getSortOrder());
        if (StringUtils.isNotBlank(patch.getSqlSet())) persist(old, patch);
    }

    /** 预检与实际写入分离：锁根 -> 复核动作和父级 -> 批量发号 -> 父仓在前逐档审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicWarehouseEntity> rows) {
        lockRoot();
        // 原目标与原父级按主键顺序锁定；同批未落库上级由预检排在子记录之前。
        var ids = ids(rows, BasicWarehouseEntity::getId);
        ids.addAll(ids(rows, BasicWarehouseEntity::getParentId));
        var locked = super.baseMapper.lockByIds(ids.stream().sorted().toList()).stream()
                .collect(Collectors.toMap(BasicWarehouseEntity::getId, Function.identity()));
        var scope = writable();
        for (var row : rows) {
            if (row.getId() != null) {
                var old = locked.get(row.getId());
                require(includes(scope, row.getId()) && can("basic:warehouse:update"));
                current(old != null && old.getVersion().equals(row.getVersion()) && old.getCode().equals(row.getCode())
                        && Objects.equals(old.getParentId(), row.getParentId()));
                if (row.getParentLabel() != null) {
                    // 预检时指定的原上级编码必须仍可定位同一条上级。
                    var parent = locked.get(row.getParentId());
                    current(parent != null && parent.getCode().equals(row.getParentLabel()));
                }
            } else {
                require(can("basic:warehouse:add"));
                if (row.getParentId() != null) {
                    var parent = locked.get(row.getParentId());
                    current(parent != null && parent.getEnabled() && parent.getCode().equals(row.getParentLabel()));
                    require(includes(scope, row.getParentId()));
                } else require(scope.kind() == ResolvedDataScope.Kind.ALL);
            }
        }
        // 显式编码新增依赖条件唯一键，不将并发重号当作更新。
        int count = (int) rows.stream().filter(row -> row.getCode() == null).count();
        var generated = count == 0 ? Collections.<String>emptyIterator()
                : numbers.generateOrderNos(BizOrderTypeEnum.BASIC_WAREHOUSE, count).iterator();
        var created = new HashMap<String, Long>();
        var proxy = self.getObject();
        for (var row : rows) {
            if (row.getId() != null) {
                proxy.updatePrepared(row);
                continue;
            }
            // 解析预检留下的父编码后立即释放，真实审计标签由快照查询产生。
            if (row.getParentId() == null) row.setParentId(created.get(row.getParentLabel()));
            row.setParentLabel(null);
            row.setSortOrder(append(row.getParentId()));
            if (row.getCode() == null) {
                row.setCode(generated.next());
                row.setAutoCode(true);
            }
            created.put(row.getCode(), proxy.insertPrepared(row));
        }
    }

    /** 依业务字段比较原值和合并值：只写差异，显式清空时保留 NULL。 */
    private LambdaUpdateWrapper<BasicWarehouseEntity> changes(BasicWarehouseEntity old, BasicWarehouseEntity row) {
        if (!Objects.equals(old.getType(), row.getType())
                || Boolean.TRUE.equals(old.getEnabled()) && Boolean.FALSE.equals(row.getEnabled())) {
            automationReferenceGuard.requireUnusedWarehouse(old.getId());
        }
        // 更新列白名单不含定位、版本、审计和关联展示字段。
        var changes = Wrappers.lambdaUpdate(BasicWarehouseEntity.class);
        changes.set(!Objects.equals(old.getParentId(), row.getParentId()), BasicWarehouseEntity::getParentId, row.getParentId());
        changes.set(!Objects.equals(old.getSortOrder(), row.getSortOrder()), BasicWarehouseEntity::getSortOrder, row.getSortOrder());
        if (!Objects.equals(old.getCode(), row.getCode())) {
            changes.set(BasicWarehouseEntity::getCode, row.getCode()).set(BasicWarehouseEntity::getAutoCode, false);
        }
        changes.set(!Objects.equals(old.getName(), row.getName()), BasicWarehouseEntity::getName, row.getName());
        changes.set(!Objects.equals(old.getCustomerId(), row.getCustomerId()), BasicWarehouseEntity::getCustomerId, row.getCustomerId());
        changes.set(!Objects.equals(old.getCompanyId(), row.getCompanyId()), BasicWarehouseEntity::getCompanyId, row.getCompanyId());
        changes.set(!Objects.equals(old.getDepartmentId(), row.getDepartmentId()), BasicWarehouseEntity::getDepartmentId, row.getDepartmentId());
        changes.set(!Objects.equals(old.getType(), row.getType()), BasicWarehouseEntity::getType, row.getType());
        changes.set(!Objects.equals(old.getWarehouseType(), row.getWarehouseType()), BasicWarehouseEntity::getWarehouseType, row.getWarehouseType());
        changes.set(!Objects.equals(old.getProduceUnit(), row.getProduceUnit()), BasicWarehouseEntity::getProduceUnit, row.getProduceUnit());
        changes.set(!Objects.equals(old.getFloor(), row.getFloor()), BasicWarehouseEntity::getFloor, row.getFloor());
        changes.set(!Objects.equals(old.getHeavyGoodsMaxLayerNo(), row.getHeavyGoodsMaxLayerNo()), BasicWarehouseEntity::getHeavyGoodsMaxLayerNo, row.getHeavyGoodsMaxLayerNo());
        changes.set(!Objects.equals(old.getJstWarehouseMainCode(), row.getJstWarehouseMainCode()), BasicWarehouseEntity::getJstWarehouseMainCode, row.getJstWarehouseMainCode());
        changes.set(!Objects.equals(old.getJstWarehouseCode(), row.getJstWarehouseCode()), BasicWarehouseEntity::getJstWarehouseCode, row.getJstWarehouseCode());
        changes.set(!Objects.equals(old.getOracleNsErpId(), row.getOracleNsErpId()), BasicWarehouseEntity::getOracleNsErpId, row.getOracleNsErpId());
        changes.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicWarehouseEntity::getRemark, row.getRemark());
        changes.set(!Objects.equals(old.getWarehouseInId(), row.getWarehouseInId()), BasicWarehouseEntity::getWarehouseInId, row.getWarehouseInId());
        changes.set(!Objects.equals(old.getLocationInId(), row.getLocationInId()), BasicWarehouseEntity::getLocationInId, row.getLocationInId());
        changes.set(!Objects.equals(old.getEnabled(), row.getEnabled()), BasicWarehouseEntity::getEnabled, row.getEnabled());
        changes.set(!Objects.equals(old.getImsDistinguishStock(), row.getImsDistinguishStock()), BasicWarehouseEntity::getImsDistinguishStock, row.getImsDistinguishStock());
        changes.set(!Objects.equals(old.getIsAddStock(), row.getIsAddStock()), BasicWarehouseEntity::getIsAddStock, row.getIsAddStock());
        changes.set(!Objects.equals(old.getCardAgainIn(), row.getCardAgainIn()), BasicWarehouseEntity::getCardAgainIn, row.getCardAgainIn());
        changes.set(!Objects.equals(old.getIsNegative(), row.getIsNegative()), BasicWarehouseEntity::getIsNegative, row.getIsNegative());
        changes.set(!Objects.equals(old.getIncludingTax(), row.getIncludingTax()), BasicWarehouseEntity::getIncludingTax, row.getIncludingTax());
        changes.set(!Objects.equals(old.getApsOrder(), row.getApsOrder()), BasicWarehouseEntity::getApsOrder, row.getApsOrder());
        changes.set(!Objects.equals(old.getOrderMateClose(), row.getOrderMateClose()), BasicWarehouseEntity::getOrderMateClose, row.getOrderMateClose());
        changes.set(!Objects.equals(old.getImsInOutCount(), row.getImsInOutCount()), BasicWarehouseEntity::getImsInOutCount, row.getImsInOutCount());
        changes.set(!Objects.equals(old.getIsTransit(), row.getIsTransit()), BasicWarehouseEntity::getIsTransit, row.getIsTransit());
        changes.set(!Objects.equals(old.getIsAutoAllot(), row.getIsAutoAllot()), BasicWarehouseEntity::getIsAutoAllot, row.getIsAutoAllot());
        changes.set(!Objects.equals(old.getImsOrderClose(), row.getImsOrderClose()), BasicWarehouseEntity::getImsOrderClose, row.getImsOrderClose());
        changes.set(!Objects.equals(old.getImsStockDiffOrder(), row.getImsStockDiffOrder()), BasicWarehouseEntity::getImsStockDiffOrder, row.getImsStockDiffOrder());
        changes.set(!Objects.equals(old.getGenBillDefaultPrice(), row.getGenBillDefaultPrice()), BasicWarehouseEntity::getGenBillDefaultPrice, row.getGenBillDefaultPrice());
        changes.set(!Objects.equals(old.getIsExtractStock(), row.getIsExtractStock()), BasicWarehouseEntity::getIsExtractStock, row.getIsExtractStock());
        changes.set(!Objects.equals(old.getNotReserveStock(), row.getNotReserveStock()), BasicWarehouseEntity::getNotReserveStock, row.getNotReserveStock());
        changes.set(!Objects.equals(old.getIsDict(), row.getIsDict()), BasicWarehouseEntity::getIsDict, row.getIsDict());
        changes.set(!Objects.equals(old.getEmptyBoxUnbindLocation(), row.getEmptyBoxUnbindLocation()), BasicWarehouseEntity::getEmptyBoxUnbindLocation, row.getEmptyBoxUnbindLocation());
        return changes;
    }

    /** 按页面相同筛选和稳定顺序，在同一数据库快照中分批读取。 */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void export(BasicWarehouseQueryDTO query, HttpServletResponse response) throws IOException {
        var scope = readable();
        check(query.getPurpose() == null && query.getRoleId() == null && query.getUserId() == null, "导出仅支持业务筛选");
        var order = exportOrder(query, scope);
        ExcelUtil.exportBatches(response, "仓库档案.xlsx", "仓库档案", BasicWarehouseExcelVO.class, page -> {
            // 每批只加载本段可见主键的完整字段。
            int offset = (page - 1) * EXPORT_SIZE;
            if (offset >= order.size()) return List.of();
            var keys = order.subList(offset, Math.min(offset + EXPORT_SIZE, order.size()));
            var byId = super.listByIds(keys).stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, Function.identity()));
            return views(keys.stream().map(byId::get).toList(), false, scope).stream().map(this::excel).toList();
        });
    }

    /** 排除根和导航祖先，获取稳定主键后即可释放导航行。 */
    private List<Long> exportOrder(BasicWarehouseQueryDTO query, ResolvedDataScope scope) {
        var rows = ordered(scope, true, query);
        var hits = matches(query, rows);
        return rows.stream().filter(row -> row.getParentId() != null && hits.contains(row.getId()))
                .map(BasicWarehouseEntity::getId).toList();
    }

    /** 将经来源权限裁剪的展示内容映射到统一受控表头。 */
    private BasicWarehouseExcelVO excel(BasicWarehouseVO v) {
        var row = new BasicWarehouseExcelVO();
        row.setParentName(v.getParentName());
        row.setSortOrder(Objects.toString(v.getSortOrder(), ""));
        row.setCode(v.getCode());
        row.setName(v.getName());
        row.setCustomerName(StringUtils.defaultIfBlank(v.getCustomerName(), v.getCustomerCode()));
        row.setCompanyName(v.getCompanyName());
        row.setDepartmentName(v.getDepartmentName());
        row.setType(WarehouseTypeEnum.of(v.getType()).getDesc());
        row.setWarehouseType(WarehouseQualityEnum.of(v.getWarehouseType()).getDesc());
        row.setProduceUnit(v.getProduceUnit());
        row.setFloor(v.getFloor());
        row.setHeavyGoodsMaxLayerNo(Objects.toString(v.getHeavyGoodsMaxLayerNo(), ""));
        row.setJstWarehouseMainCode(v.getJstWarehouseMainCode());
        row.setJstWarehouseCode(v.getJstWarehouseCode());
        row.setOracleNsErpId(v.getOracleNsErpId());
        row.setRemark(v.getRemark());
        row.setWarehouseInName(StringUtils.defaultIfBlank(v.getWarehouseInName(), v.getWarehouseInCode()));
        row.setLocationInName(StringUtils.defaultIfBlank(v.getLocationInName(), v.getLocationInCode()));
        row.setEnabled(Boolean.TRUE.equals(v.getEnabled()) ? "启用" : "停用");
        row.setImsDistinguishStock(Boolean.TRUE.equals(v.getImsDistinguishStock()) ? "是" : "否");
        row.setIsAddStock(Boolean.TRUE.equals(v.getIsAddStock()) ? "是" : "否");
        row.setCardAgainIn(Boolean.TRUE.equals(v.getCardAgainIn()) ? "是" : "否");
        row.setIsNegative(Boolean.TRUE.equals(v.getIsNegative()) ? "是" : "否");
        row.setIncludingTax(Boolean.TRUE.equals(v.getIncludingTax()) ? "是" : "否");
        row.setApsOrder(Boolean.TRUE.equals(v.getApsOrder()) ? "是" : "否");
        row.setOrderMateClose(Boolean.TRUE.equals(v.getOrderMateClose()) ? "是" : "否");
        row.setImsInOutCount(Boolean.TRUE.equals(v.getImsInOutCount()) ? "是" : "否");
        row.setIsTransit(Boolean.TRUE.equals(v.getIsTransit()) ? "是" : "否");
        row.setIsAutoAllot(Boolean.TRUE.equals(v.getIsAutoAllot()) ? "是" : "否");
        row.setImsOrderClose(Boolean.TRUE.equals(v.getImsOrderClose()) ? "是" : "否");
        row.setImsStockDiffOrder(Boolean.TRUE.equals(v.getImsStockDiffOrder()) ? "是" : "否");
        row.setGenBillDefaultPrice(Boolean.TRUE.equals(v.getGenBillDefaultPrice()) ? "是" : "否");
        row.setIsExtractStock(Boolean.TRUE.equals(v.getIsExtractStock()) ? "是" : "否");
        row.setNotReserveStock(Boolean.TRUE.equals(v.getNotReserveStock()) ? "是" : "否");
        row.setIsDict(Boolean.TRUE.equals(v.getIsDict()) ? "是" : "否");
        row.setEmptyBoxUnbindLocation(Boolean.TRUE.equals(v.getEmptyBoxUnbindLocation()) ? "是" : "否");
        row.setCreateByName(v.getCreateByName());
        row.setCreateTime(Objects.toString(v.getCreateTime(), ""));
        row.setUpdateByName(v.getUpdateByName());
        row.setUpdateTime(Objects.toString(v.getUpdateTime(), ""));
        return row;
    }

}
