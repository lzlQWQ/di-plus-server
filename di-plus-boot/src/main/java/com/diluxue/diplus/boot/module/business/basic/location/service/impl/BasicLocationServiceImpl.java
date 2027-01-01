package com.diluxue.diplus.boot.module.business.basic.location.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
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
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationAccessoryDao;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationCustomerDao;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationAddDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query.BasicLocationQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationAccessoryEntity;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationCustomerEntity;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationExcelVO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationVO;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.regex.Pattern;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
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
 * 库位档案：统一处理授权、当前读、变更和导入。
 * @author lzl
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class BasicLocationServiceImpl extends ServiceImpl<BasicLocationDao, BasicLocationEntity> implements BasicLocationService {
    @Resource
    private AutomationReferenceGuard automationReferenceGuard;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 当前档案的字段目录。 */
    private static final String RESOURCE = "basicLocation";
    /** 网页分页和导出共用排序，导出不继承前端页码。 */
    private static final int EXPORT_SIZE = 500;

    private final ObjectProvider<BasicLocationService> self;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final UserService users;
    private final CustomerArchiveDao customers;
    private final BizNoUtil numbers;
    private final DataScopeOperations dataScope;
    private final MaterialItemDao materials;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationCustomerDao customerLinks;
    private final BasicLocationAccessoryDao accessoryLinks;

    /** 权限与数据错误：记录安全的业务原因 -> 由统一异常链返回，不暴露范围外对象。 */
    private static BusinessException failure(UserErrorCode code, String reason) {
        // 不记录关联值及原始表单。
        log.error("库位档案 - 操作被拒绝, reason: {}", reason);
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
        if (!authorized) throw failure(UserErrorCode.NO_PERMISSION, "缺少库位操作权限或超出授权范围");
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
    private void restrict(BasicLocationUpdateDTO input, Set<String> allowed) {
        // 读取绑定前记录的请求字段，而非根据值是否非空推断。
        var submitted = RequestUtil.getSubmittedProperties(input);
        check(submitted == null || allowed.containsAll(submitted), "专用操作不能同时提交其他字段");
    }

    /** 客户至少有一个可用标签才允许关联和回显。 */
    private boolean canReadCustomers() {
        return can("customer:archive:query") && (fields.canView("customer", "code") || fields.canView("customer", "name"));
    }

    /** 事务内发号 -> 写入完整档案，业务键冲突不改成更新。 */
    private Long insert(BasicLocationEntity row) {
        // 自动号仅在进入持久化时生成，导入已在同一事务内批量分配。
        if (row.getCode() == null) {
            row.setAutoCode(true);
            row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_LOCATION));
        } else if (row.getAutoCode() == null) {
            row.setAutoCode(false);
        }
        // 自然顺序始终由最终编码决定。
        row.setNaturalCodeKey(naturalKey(row.getCode()));
        // 避免等待行锁时会话已被撤销。
        RequestUtil.verifyCurrentSession();
        try {
            // 由 ORM 分配雪花主键。
            check(super.save(row), "库位保存失败");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "库位编码已存在");
        }
        return row.getId();
    }

    /** 事务中通过代理调用：使用已复核数据 -> 按真实主键生成新增快照。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "导入新增库位")
    public Long insertPrepared(BasicLocationEntity row) {
        // Excel 走独立插入路径，不能省略模块必填校验。
        Long id = insert(row);
        pageFields.save("basicLocation", id, null, true);
        return id;
    }

    /** 更新时以原版本和原授权归属限定写入，只有实际差异触发修改。 */
    private void persist(BasicLocationEntity old, LambdaUpdateWrapper<BasicLocationEntity> changes) {
        // 所属仓库或仓库主键精确匹配，不能把未授权记录带进更新。
        require(includes(writable(), old.getWarehouseId()));
        changes.eq(BasicLocationEntity::getId, old.getId())
                .eq(BasicLocationEntity::getWarehouseId, old.getWarehouseId())
                .eq(BasicLocationEntity::getEnabled, old.getEnabled());
        // 版本交给 MyBatis-Plus 乐观锁插件统一递增。
        var patch = new BasicLocationEntity();
        patch.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            // 更新丢失时整笔回滚，避免关系已改而主表未改。
            current(super.update(patch, changes));
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "库位编码已存在");
        }
    }

    /**
     * 执行流程：校验库位列 → 复核客户与辅料标签字段和范围 → 解析扩展筛选。
     * @param query 单仓查询或导出条件
     * @return 服务端核定的标签可见范围，禁止从请求中绑定
     */
    private BasicLocationDao.LabelAccess prepareQuery(BasicLocationQueryDTO query) {
        PageUtil.validateHeaders(query);
        require(StringUtils.isBlank(query.getName()) || fields.canView(RESOURCE, "name"));
        require(query.getEnabled() == null || fields.canView(RESOURCE, "enabled"));
        // 无编码权限时固定按主键，避免以自然排序探测编码。
        if (!fields.canView(RESOURCE, "code")) query.setOrder("id");
        var requested = new HashSet<String>();
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(filter -> requested.add(filter.getField()));
        if (query.getHeaderSort() != null) requested.add(query.getHeaderSort().getField());
        boolean customer = requested.contains("customers");
        boolean accessory = requested.contains("accessories");
        require(!customer || canReadCustomers());
        require(!accessory || canReadAccessories());
        query.prepareFilters(pageFields, RESOURCE, query.getExtensionFilter());
        var material = MaterialArchive.ACCESSORY;
        return new BasicLocationDao.LabelAccess(customer && fields.canView("customer", "name"),
                customer && fields.canView("customer", "code"), accessory && fields.canView(material.resource, "name"),
                accessory && fields.canView(material.resource, "code"), accessory ? resolver.resolve(material.scope) : null);
    }

    /** 读取指定仓库的直属库位，排序在分页前完成。 */
    @Override
    public PageResult<BasicLocationVO> queryPage(BasicLocationQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "页码和页大小必须为正数");
        var scope = readable();
        require(can("basic:warehouse:query") && includes(scope, query.getWarehouseId()));
        // 根仅供导航，不作为业务仓库。
        var warehouse = warehouses.selectById(query.getWarehouseId());
        check(warehouse != null && warehouse.getParentId() != null, "请选择有效仓库");
        var labels = prepareQuery(query);
        Page<BasicLocationEntity> page = PageUtil.convert2PageQuery(query);
        var rows = super.baseMapper.selectRows(page, query, scope, labels);
        return PageUtil.convert2PageResult(page, views(rows, false));
    }

    /** 详情同时检查仓库查询与当前归属，越界和不存在同样处理。 */
    @Override
    public BasicLocationVO queryDetail(Long id) {
        var row = super.getById(id);
        if (row == null || !can("basic:warehouse:query") || !includes(readable(), row.getWarehouseId())) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "库位不存在或不可访问");
        }
        return views(List.of(row), true).getFirst();
    }

    /** 按保存后的真实归属收窄新主键。 */
    @Override
    public Long visibleId(Long id) {
        if (!can("basic:warehouse:query") || !can("basic:location:query")) return null;
        var row = super.getById(id);
        return row != null && includes(readable(), row.getWarehouseId()) ? id : null;
    }

    /** 两个多选都使用来源主键，标签按可见字段逐项生成。 */
    private boolean canReadAccessories() {
        var source = MaterialArchive.ACCESSORY;
        return can(source.permission + "query") && (fields.canView(source.resource, "code") || fields.canView(source.resource, "name"));
    }

    /** 对辅料显式使用 202 数据范围，不能按当前库位 Controller 推断物料类别。 */
    private List<MaterialItemEntity> accessories(Collection<Long> ids, boolean lock) {
        if (ids.isEmpty() || !canReadAccessories()) return List.of();
        var source = MaterialArchive.ACCESSORY;
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName, MaterialItemEntity::getDisabledFlag)
                .eq(MaterialItemEntity::getAccessoryFlag, true).in(MaterialItemEntity::getId, ids);
        dataScope.query(query, source.scope, MaterialItemEntity::getDepartmentId);
        // 写入时保证全部来源按主键顺序锁定；展示按编码顺序。
        if (lock) query.orderByAsc(MaterialItemEntity::getId).last("FOR SHARE");
        else query.orderByAsc(MaterialItemEntity::getCode);
        return materials.selectList(query);
    }

    /** 批量解析客户或辅料，隐藏每个无权字段，避免以 ID 回退。 */
    private BasicLocationVO.Reference reference(String resource, Long id, String code, String name) {
        return new BasicLocationVO.Reference(id, fields.canView(resource, "code") ? code : null,
                fields.canView(resource, "name") ? name : null);
    }

    /** 先按库位批量查关系，再按实际来源允许的字段、范围汇总，最后处理人员姓名。 */
    private List<BasicLocationVO> views(List<BasicLocationEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var result = BeanUtil.copyList(rows, BasicLocationVO.class);
        var ids = rows.stream().map(BasicLocationEntity::getId).toList();
        if (fields.canView(RESOURCE, "warehouseId")) {
            // /page、详情及导出均限定一个仓库。
            var owner = warehouses.selectById(rows.getFirst().getWarehouseId());
            for (var row : result) {
                if (fields.canView("basicWarehouse", "code")) row.setWarehouseCode(owner.getCode());
                if (fields.canView("basicWarehouse", "name")) row.setWarehouseName(owner.getName());
            }
        }
        if (fields.canView(RESOURCE, "customerIds") && canReadCustomers()) {
            var links = customerLinks.selectList(Wrappers.lambdaQuery(BasicLocationCustomerEntity.class)
                    .in(BasicLocationCustomerEntity::getLocationId, ids));
            var bySource = links.stream().collect(Collectors.groupingBy(BasicLocationCustomerEntity::getCustomerId));
            var tags = new HashMap<Long, List<BasicLocationVO.Reference>>();
            if (!links.isEmpty()) {
                // 按编码加载，再在各自所在库位内按同样顺序追加。
                var sources = customers.selectList(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                        .select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getCode, CustomerArchiveEntity::getName)
                        .in(CustomerArchiveEntity::getId, bySource.keySet()).orderByAsc(CustomerArchiveEntity::getCode));
                for (var item : sources) {
                    var value = reference("customer", item.getId(), item.getCode(), item.getName());
                    for (var link : bySource.get(item.getId())) tags.computeIfAbsent(link.getLocationId(), id -> new ArrayList<>()).add(value);
                }
            }
            for (var row : result) {
                row.setCustomers(tags.getOrDefault(row.getId(), List.of()));
                row.setCustomerIds(row.getCustomers().stream().map(BasicLocationVO.Reference::id).toList());
            }
        }
        if (fields.canView(RESOURCE, "accessoryIds") && canReadAccessories()) {
            var links = accessoryLinks.selectList(Wrappers.lambdaQuery(BasicLocationAccessoryEntity.class)
                    .in(BasicLocationAccessoryEntity::getLocationId, ids));
            var bySource = links.stream().collect(Collectors.groupingBy(BasicLocationAccessoryEntity::getItemId));
            var tags = new HashMap<Long, List<BasicLocationVO.Reference>>();
            for (var item : accessories(bySource.keySet(), false)) {
                var value = reference(MaterialArchive.ACCESSORY.resource, item.getId(), item.getCode(), item.getName());
                for (var link : bySource.get(item.getId())) tags.computeIfAbsent(link.getLocationId(), id -> new ArrayList<>()).add(value);
            }
            for (var row : result) {
                row.setAccessories(tags.getOrDefault(row.getId(), List.of()));
                row.setAccessoryIds(row.getAccessories().stream().map(BasicLocationVO.Reference::id).toList());
            }
        }
        users.fillAuditNames(result, RESOURCE, detail);
        return result;
    }

    /** 根锁是所有仓库、库位和来源关系写操作的首把业务锁。 */
    private void lockRoot() {
        check(warehouses.lockRoot() != null, "仓库根目录未初始化");
    }

    /** 最长 50 位编码的连续数字段。 */
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    /** 完整数字段按最大编码长度左补零，其他字符保留，数值相同再由编码和主键排序。 */
    static String naturalKey(String code) {
        return DIGITS.matcher(code)
                .replaceAll(match -> "0".repeat(50 - match.group().length()) + match.group());
    }

    /** 新增与移入目标要处于操作范围，且是启用的普通仓库。 */
    private BasicWarehouseEntity destination(Long id) {
        require(includes(writable(), id));
        var targets = warehouses.lockByIds(List.of(id));
        check(!targets.isEmpty() && targets.getFirst().getParentId() != null && targets.getFirst().getEnabled(),
                "请选择启用的普通仓库");
        return targets.getFirst();
    }

    /** 核对当前归属和版本，不以请求中的原仓作为授权依据。 */
    private BasicLocationEntity locked(Long id, Integer version) {
        var rows = super.baseMapper.lockByIds(List.of(id));
        current(!rows.isEmpty() && rows.getFirst().getVersion().equals(version));
        require(includes(writable(), rows.getFirst().getWarehouseId()));
        return rows.getFirst();
    }

    /** 客户和辅料按原始主键维护，不为不可见的关联执行逻辑删除。 */
    private List<BasicLocationCustomerEntity> customerRows(Long id, boolean lock) {
        if (id == null) return List.of();
        return customerLinks.selectList(Wrappers.lambdaQuery(BasicLocationCustomerEntity.class)
                .eq(BasicLocationCustomerEntity::getLocationId, id).orderByAsc(BasicLocationCustomerEntity::getId)
                .last(lock, "FOR UPDATE"));
    }

    /** 辅料关系只到主档，不根据规格颜色货位反向生成。 */
    private List<BasicLocationAccessoryEntity> accessoryRows(Long id, boolean lock) {
        if (id == null) return List.of();
        return accessoryLinks.selectList(Wrappers.lambdaQuery(BasicLocationAccessoryEntity.class)
                .eq(BasicLocationAccessoryEntity::getLocationId, id).orderByAsc(BasicLocationAccessoryEntity::getId)
                .last(lock, "FOR UPDATE"));
    }

    /** 只校验新选客户，原有停用关联允许回显并保留。 */
    private Set<Long> customerSelection(Long id, List<Long> submitted) {
        if (submitted == null) return null;
        fields.requireEdit(RESOURCE, "customerIds");
        var requested = new LinkedHashSet<>(submitted);
        if (requested.isEmpty() && !canReadCustomers()) return null;
        require(canReadCustomers());
        var existing = customerRows(id, false).stream().map(BasicLocationCustomerEntity::getCustomerId).collect(Collectors.toSet());
        // 读取最新来源，停用不影响已建立的关联。
        if (!requested.isEmpty()) {
            var visible = customers.selectByIdsForUpdate(requested.stream().sorted().toList());
            check(visible.size() == requested.size() && visible.stream().allMatch(source ->
                    existing.contains(source.getId()) || CustomerStatusEnum.ENABLED.equalsValue(source.getStatus())), "客户不可用");
        }
        return requested;
    }

    /** 新选辅料检查 202 和启用，原有的不可见项只允许原样保留。 */
    private Set<Long> accessorySelection(Long id, List<Long> submitted) {
        if (submitted == null) return null;
        fields.requireEdit(RESOURCE, "accessoryIds");
        var requested = new LinkedHashSet<>(submitted);
        if (requested.isEmpty() && !canReadAccessories()) return null;
        require(canReadAccessories());
        var existing = accessoryRows(id, false).stream().map(BasicLocationAccessoryEntity::getItemId).collect(Collectors.toSet());
        var all = new HashSet<>(requested);
        all.addAll(existing);
        // 锁定全部可见来源，在同一视图内判断移除和新增，避免空列表清除隐藏行。
        var visible = accessories(all, true).stream().collect(Collectors.toMap(MaterialItemEntity::getId, Function.identity()));
        for (Long source : requested) {
            check(visible.containsKey(source) && (existing.contains(source) || !visible.get(source).getDisabledFlag()), "辅料不可用");
        }
        existing.stream().filter(item -> !visible.containsKey(item)).forEach(requested::add);
        return requested;
    }

    /** 以行 ID 和版本差量修改两张关系表；删除库位时清除自身全部关系。 */
    private boolean links(Long id, Set<Long> customerIds, Set<Long> accessoryIds) {
        boolean changed = false;
        if (customerIds != null) {
            var remaining = new LinkedHashSet<>(customerIds);
            for (var link : customerRows(id, true)) {
                if (remaining.remove(link.getCustomerId())) continue;
                // 乐观锁插件核对原关系版本，避免删除被并发重建的关联。
                var patch = new BasicLocationCustomerEntity();
                patch.setVersion(link.getVersion());
                current(customerLinks.update(patch, Wrappers.lambdaUpdate(BasicLocationCustomerEntity.class)
                        .eq(BasicLocationCustomerEntity::getId, link.getId()).eq(BasicLocationCustomerEntity::getLocationId, id)
                        .set(BasicLocationCustomerEntity::getDeleted, true)) == 1);
                changed = true;
            }
            for (Long source : remaining) {
                var link = new BasicLocationCustomerEntity();
                link.setLocationId(id);
                link.setCustomerId(source);
                current(customerLinks.insert(link) == 1);
                changed = true;
            }
        }
        if (accessoryIds != null) {
            var remaining = new LinkedHashSet<>(accessoryIds);
            for (var link : accessoryRows(id, true)) {
                if (remaining.remove(link.getItemId())) continue;
                var patch = new BasicLocationAccessoryEntity();
                patch.setVersion(link.getVersion());
                current(accessoryLinks.update(patch, Wrappers.lambdaUpdate(BasicLocationAccessoryEntity.class)
                        .eq(BasicLocationAccessoryEntity::getId, link.getId()).eq(BasicLocationAccessoryEntity::getLocationId, id)
                        .set(BasicLocationAccessoryEntity::getDeleted, true)) == 1);
                changed = true;
            }
            for (Long source : remaining) {
                var link = new BasicLocationAccessoryEntity();
                link.setLocationId(id);
                link.setItemId(source);
                current(accessoryLinks.insert(link) == 1);
                changed = true;
            }
        }
        return changed;
    }

    /** 状态变更和新增即停用均须具备对应单独操作权限。 */
    private void status(boolean enabled) {
        fields.requireEdit(RESOURCE, "enabled");
        require(can(enabled ? "basic:location:enable" : "basic:location:disable"));
    }

    /** 先校验并锁定引用，再写主档和多选关联，在同一事务内形成完整新增快照。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增库位")
    public Long create(BasicLocationAddDTO input) {
        fields.requireEdit(RESOURCE, "name");
        fields.requireEdit(RESOURCE, "warehouseId");
        if (Boolean.FALSE.equals(input.getEnabled())) status(false);
        lockRoot();
        var customerIds = customerSelection(null, input.getCustomerIds());
        var accessoryIds = accessorySelection(null, input.getAccessoryIds());
        destination(input.getWarehouseId());
        var row = BeanUtil.copy(input, BasicLocationEntity.class);
        row.setCode(StringUtils.stripToNull(input.getCode()));
        row.setName(input.getName().strip());
        Long id = insert(row);
        links(id, customerIds, accessoryIds);
        var createdId = id;
        pageFields.save("basicLocation",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 局部编辑先按原始提交判断是否锁根，未提交的两组关系不参与覆盖。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改库位")
    public void update(BasicLocationUpdateDTO input) {
        check(input.getWarehouseId() == null && input.getRows() == null && input.getTargetWarehouseId() == null
                && input.getEmptyBox() == null, "编辑不能同时提交批量动作");
        boolean editCustomers = fields.submitted(input, "customerIds");
        boolean editAccessories = fields.submitted(input, "accessoryIds");
        if (editCustomers || editAccessories || fields.submitted(input, "enabled")) lockRoot();
        var customerIds = editCustomers ? customerSelection(input.getId(), input.getCustomerIds()) : null;
        var accessoryIds = editAccessories ? accessorySelection(input.getId(), input.getAccessoryIds()) : null;
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, BasicLocationUpdateDTO.class), input);
        var row = BeanUtil.copy(old, BasicLocationEntity.class);
        // 所属仓库仅由专用移仓入口修改。
        BeanUtil.copyProperties(merged, row);
        row.setWarehouseId(old.getWarehouseId());
        if (fields.submitted(input, "code")) row.setCode(row.getCode().strip());
        row.setName(row.getName().strip());
        if (!old.getCode().equals(row.getCode())) row.setNaturalCodeKey(naturalKey(row.getCode()));
        if (!old.getEnabled().equals(row.getEnabled())) status(row.getEnabled());
        var patch = changes(old, row);
        RequestUtil.verifyCurrentSession();
        // 仅关系有差异也通过插件推进版本并更新审计时间。
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicLocation", input.getId(), input.getExtensions(), false);
        if (links(old.getId(), customerIds, accessoryIds) || extensionsChanged || StringUtils.isNotBlank(patch.getSqlSet())) persist(old, patch);
    }

    /** 所有批量操作先锁定全批，复核版本及真实归属再执行第一笔变更。 */
    private List<BasicLocationEntity> batch(BasicLocationUpdateDTO input) {
        require(includes(writable(), input.getWarehouseId()));
        var versions = new HashMap<Long, Integer>();
        for (var item : input.getRows()) {
            check(versions.put(item.id(), item.version()) == null, "请勿重复选择同一库位");
        }
        var rows = super.baseMapper.lockByIds(versions.keySet().stream().sorted().toList());
        current(rows.size() == versions.size());
        for (var row : rows) {
            current(input.getWarehouseId().equals(row.getWarehouseId()) && row.getVersion().equals(versions.get(row.getId())));
        }
        return rows;
    }

    /** 所有目标通过引用检查后才允许移仓，不改物料货位。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(BasicLocationUpdateDTO input) {
        restrict(input, Set.of("warehouseId", "rows", "targetWarehouseId"));
        fields.requireEdit(RESOURCE, "warehouseId");
        check(!input.getWarehouseId().equals(input.getTargetWarehouseId()), "请选择其他仓库");
        lockRoot();
        destination(input.getTargetWarehouseId());
        var rows = batch(input);
        var ids = rows.stream().map(BasicLocationEntity::getId).toList();
        // 已入库或已建草稿的库位不能移至其他仓库，否则批次实际归属将与单据不符。
        // 交接库位的历史归属须保留到冲销送出，不能借档案权限绕过。
        check(!super.baseMapper.usedByHandover(ids), "库位仍被派工交接引用，不能移仓");
        check(!super.baseMapper.usedBySupply(ids), "库位仍被供货单据引用，不能移仓");
        // 调入端同样需要保留历史归属。
        check(!super.baseMapper.usedByStock(input.getWarehouseId(), ids), "库位仍被库存单据引用，不能移仓");
        check(warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId).in(BasicWarehouseEntity::getLocationInId, ids)
                .last("LIMIT 1 FOR SHARE")).isEmpty(), "请先解除调入库位引用");
        var proxy = self.getObject();
        for (var row : rows) {
            row.setWarehouseId(input.getTargetWarehouseId());
            proxy.updatePrepared(row);
        }
    }

    /** 仅启停状态发生变化的库位进入逐项变更审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(BasicLocationUpdateDTO input) {
        restrict(input, Set.of("warehouseId", "rows", "enabled"));
        fields.requireEdit(RESOURCE, "enabled");
        check(input.getEnabled() != null, "请选择启用或停用");
        status(input.getEnabled());
        lockRoot();
        var proxy = self.getObject();
        for (var row : batch(input)) {
            if (row.getEnabled().equals(input.getEnabled())) continue;
            row.setEnabled(input.getEnabled());
            proxy.updatePrepared(row);
        }
    }

    /** 只设置空箱标记，不更改仓库状态或其他料箱开关。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEmptyBox(BasicLocationUpdateDTO input) {
        restrict(input, Set.of("warehouseId", "rows", "emptyBox"));
        fields.requireEdit(RESOURCE, "isEmptyBox");
        lockRoot();
        var proxy = self.getObject();
        for (var row : batch(input)) {
            if (row.getIsEmptyBox().equals(input.getEmptyBox())) continue;
            row.setIsEmptyBox(input.getEmptyBox());
            proxy.updatePrepared(row);
        }
    }

    /** 先核实全部引用，再逐个解除选项关系并删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(BasicLocationUpdateDTO input) {
        restrict(input, Set.of("warehouseId", "rows"));
        lockRoot();
        var rows = batch(input);
        // 在解除任何关联之前一次校验整批，避免部分删除。
        var ids = rows.stream().map(BasicLocationEntity::getId).toList();
        // 交接库位的历史归属须保留到冲销送出，不能借档案权限绕过。
        check(!super.baseMapper.usedByHandover(ids), "库位仍被派工交接引用，不能删除");
        check(!super.baseMapper.usedBySupply(ids), "库位仍被供货单据引用，不能删除");
        // 调出或调入任一端命中均拒绝整批，不返回单号。
        check(!super.baseMapper.usedByStock(input.getWarehouseId(), ids), "库位仍被库存单据引用，不能删除");
        for (var row : rows) check(!super.baseMapper.referenced(row.getId()), "库位仍被调入仓库或物料货位引用");
        rows.forEach(self.getObject()::deletePrepared);
    }

    /** 单条删除保留最后所属仓库供历史审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#row.id", operation = "删除库位")
    public void deletePrepared(BasicLocationEntity row) {
        automationReferenceGuard.requireUnusedLocation(row.getId());
        RequestUtil.verifyCurrentSession();
        links(row.getId(), Set.of(), Set.of());
        persist(row, Wrappers.lambdaUpdate(BasicLocationEntity.class).set(BasicLocationEntity::getDeleted, true));
    }

    /** 逐条复核版本后保存批量或导入变化，无变化不推进版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#row.id", operation = "批量修改或导入库位")
    public void updatePrepared(BasicLocationEntity row) {
        var old = locked(row.getId(), row.getVersion());
        var patch = changes(old, row);
        if (StringUtils.isNotBlank(patch.getSqlSet())) persist(old, patch);
    }

    /** 锁根 -> 复核所属仓库与既有版本 -> 批量发号 -> 在同一事务内逐条审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicLocationEntity> rows) {
        lockRoot();
        var scope = writable();
        var owners = warehouses.lockByIds(rows.stream().map(BasicLocationEntity::getWarehouseId).distinct().sorted().toList())
                .stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, Function.identity()));
        var ids = rows.stream().map(BasicLocationEntity::getId).filter(Objects::nonNull).sorted().toList();
        var originals = super.baseMapper.lockByIds(ids).stream().collect(Collectors.toMap(BasicLocationEntity::getId, Function.identity()));
        // 预检后发生改仓、停用、删除或客户并发修改时均不得写入过期值。
        for (var row : rows) {
            require(includes(scope, row.getWarehouseId()));
            var owner = owners.get(row.getWarehouseId());
            current(owner != null && owner.getParentId() != null && owner.getVersion().equals(row.getExpectedWarehouseVersion()));
            if (row.getId() == null) {
                require(can("basic:location:add"));
                check(owner.getEnabled(), "停用仓库不能新增库位");
                if (Boolean.FALSE.equals(row.getEnabled())) status(false);
            } else {
                require(can("basic:location:update"));
                var old = originals.get(row.getId());
                current(old != null && old.getVersion().equals(row.getVersion())
                        && old.getWarehouseId().equals(row.getWarehouseId()) && old.getCode().equals(row.getCode()));
                if (!row.getEnabled().equals(old.getEnabled())) status(row.getEnabled());
            }
        }
        // 手填编码保持原文；自动码统一分配，不按行发号。
        int count = (int) rows.stream().filter(row -> row.getCode() == null).count();
        var generated = count == 0 ? Collections.<String>emptyIterator()
                : numbers.generateOrderNos(BizOrderTypeEnum.BASIC_LOCATION, count).iterator();
        var proxy = self.getObject();
        for (var row : rows) {
            if (row.getId() != null) {
                proxy.updatePrepared(row);
                continue;
            }
            if (row.getCode() == null) {
                row.setCode(generated.next());
                row.setAutoCode(true);
            }
            proxy.insertPrepared(row);
        }
    }

    /** 依业务字段比较原值和合并值：只写差异，显式清空时保留 NULL。 */
    private LambdaUpdateWrapper<BasicLocationEntity> changes(BasicLocationEntity old, BasicLocationEntity row) {
        if (!Objects.equals(old.getWarehouseId(), row.getWarehouseId())
                || Boolean.TRUE.equals(old.getEnabled()) && Boolean.FALSE.equals(row.getEnabled())) {
            automationReferenceGuard.requireUnusedLocation(old.getId());
        }
        // 更新列白名单不含定位、版本、审计和关联展示字段。
        var changes = Wrappers.lambdaUpdate(BasicLocationEntity.class);
        changes.set(!Objects.equals(old.getWarehouseId(), row.getWarehouseId()), BasicLocationEntity::getWarehouseId, row.getWarehouseId());
        if (!Objects.equals(old.getCode(), row.getCode())) {
            changes.set(BasicLocationEntity::getCode, row.getCode()).set(BasicLocationEntity::getAutoCode, false);
        }
        changes.set(!Objects.equals(old.getName(), row.getName()), BasicLocationEntity::getName, row.getName());
        changes.set(!Objects.equals(old.getEnabled(), row.getEnabled()), BasicLocationEntity::getEnabled, row.getEnabled());
        changes.set(!Objects.equals(old.getIsEmptyBox(), row.getIsEmptyBox()), BasicLocationEntity::getIsEmptyBox, row.getIsEmptyBox());
        changes.set(!Objects.equals(old.getReplenishEmptyBox(), row.getReplenishEmptyBox()), BasicLocationEntity::getReplenishEmptyBox, row.getReplenishEmptyBox());
        changes.set(!Objects.equals(old.getBoxBackToWarehouse(), row.getBoxBackToWarehouse()), BasicLocationEntity::getBoxBackToWarehouse, row.getBoxBackToWarehouse());
        changes.set(!Objects.equals(old.getCapacityQty(), row.getCapacityQty()), BasicLocationEntity::getCapacityQty, row.getCapacityQty());
        changes.set(!Objects.equals(old.getShelfNo(), row.getShelfNo()), BasicLocationEntity::getShelfNo, row.getShelfNo());
        changes.set(!Objects.equals(old.getLayerNo(), row.getLayerNo()), BasicLocationEntity::getLayerNo, row.getLayerNo());
        changes.set(!Objects.equals(old.getLayerHeight(), row.getLayerHeight()), BasicLocationEntity::getLayerHeight, row.getLayerHeight());
        changes.set(!Objects.equals(old.getNaturalCodeKey(), row.getNaturalCodeKey()), BasicLocationEntity::getNaturalCodeKey, row.getNaturalCodeKey());
        return changes;
    }

    /** 按页面相同筛选和稳定顺序，在同一数据库快照中分批读取。 */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void export(BasicLocationQueryDTO query, HttpServletResponse response) throws IOException {
        var scope = readable();
        require(can("basic:warehouse:query") && includes(scope, query.getWarehouseId()));
        var labels = prepareQuery(query);
        ExcelUtil.exportBatches(response, "库位档案.xlsx", "库位档案", BasicLocationExcelVO.class, page -> {
            // 关闭逐页总数查询，空页结束。
            var rows = super.baseMapper.selectRows(new Page<>(page, EXPORT_SIZE, false), query, scope, labels);
            return views(rows, false).stream().map(this::excel).toList();
        });
    }

    /** 汇总已裁剪的名称或编码，禁止在导出中使用主键作为标签。 */
    private static String labels(List<BasicLocationVO.Reference> refs) {
        return refs == null ? null : refs.stream().map(ref -> StringUtils.defaultIfBlank(ref.name(), ref.code()))
                .collect(Collectors.joining("、"));
    }

    /** 将经来源权限裁剪的展示内容映射到统一受控表头。 */
    private BasicLocationExcelVO excel(BasicLocationVO v) {
        var row = new BasicLocationExcelVO();
        row.setWarehouseName(StringUtils.defaultIfBlank(v.getWarehouseName(), v.getWarehouseCode()));
        row.setCode(v.getCode());
        row.setName(v.getName());
        row.setEnabled(Boolean.TRUE.equals(v.getEnabled()) ? "启用" : "停用");
        row.setIsEmptyBox(Boolean.TRUE.equals(v.getIsEmptyBox()) ? "是" : "否");
        row.setReplenishEmptyBox(Boolean.TRUE.equals(v.getReplenishEmptyBox()) ? "是" : "否");
        row.setBoxBackToWarehouse(Boolean.TRUE.equals(v.getBoxBackToWarehouse()) ? "是" : "否");
        row.setCapacityQty(Objects.toString(v.getCapacityQty(), ""));
        row.setShelfNo(Objects.toString(v.getShelfNo(), ""));
        row.setLayerNo(Objects.toString(v.getLayerNo(), ""));
        row.setLayerHeight(Objects.toString(v.getLayerHeight(), ""));
        row.setCustomers(labels(v.getCustomers()));
        row.setAccessories(labels(v.getAccessories()));
        row.setCreateByName(v.getCreateByName());
        row.setCreateTime(Objects.toString(v.getCreateTime(), ""));
        row.setUpdateByName(v.getUpdateByName());
        row.setUpdateTime(Objects.toString(v.getUpdateTime(), ""));
        return row;
    }

}
