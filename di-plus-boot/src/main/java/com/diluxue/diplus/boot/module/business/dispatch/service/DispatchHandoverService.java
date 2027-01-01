package com.diluxue.diplus.boot.module.business.dispatch.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchHandoverDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchActionDTO;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchHandoverEntity;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService.allowed;
import static com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService.check;
import static com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService.permit;

/**
 * 工序派工送出及签收地点。数据由原派工锁和版本保护，关联仅由本域授权入口维护。
 * @author DiPlus
 * @since 2027/01/01
 */
@Service
@RequiredArgsConstructor
class DispatchHandoverService {
    /** 字段和动作归属原派工。 */
    private static final String JOB = "dispatchJob";
    /** 查无来源、停用、所属关系不符统一提示，不透露其他部门资料。 */
    private static final String INVALID = "交接资料已变化，请核对派工员工与接收员工所属生产班组、仓库及直属库位";
    private final DispatchHandoverDao links;
    private final EmployeeDao employees;
    private final TeamDao teams;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 核验开放应用的附加来源，普通交接和原单查询保持原有路径。 */
    private static void routes(boolean team, boolean place, boolean bin) {
        if (team) {
            // 班组与员工两边均可收窄字段。不是由部门、姓名或班组名称推导归属。
            RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
            // 查看启用和生产状态只由班组档案授权。
            RequestUtil.requireOpenRoute("GET /openapi/business/personnel/teams/{id}");
        }
        // 库位如有值，仓库也必须有路径许可。
        if (place || bin) RequestUtil.requireOpenRoute("GET /openapi/basic/warehouse/tree");
        // 范围和启用状态另由档案实时校验。
        if (bin) RequestUtil.requireOpenRoute("GET /openapi/basic/location/page");
    }

    /** 管理端按实际字段权补充交接资料。开放调用须显式请求，并在原派工查询前完成路径收窄。 */
    boolean projection(boolean requested) {
        // 非管理端默认维持原派工输出，避免既有调用和下游选单透出新增关联。
        if (RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN) return true;
        if (!requested) return false;
        // 先核对全部附加来源，再由原查询复核派工、员工与工票的最终字段交集。
        routes(true, true, true);
        return true;
    }

    /** 每一侧都须同时可看派工上的实际人员、员工归属和班组名称。 */
    private boolean teamVisible(boolean sending) {
        // 只授予派工不能反查班组。
        return allowed("personnel:employee:query") && allowed("personnel:team:query")
                && fields.canView("personnelEmployee", "name") && fields.canView("personnelEmployee", "teamId")
                && fields.canView("personnelTeam", "name") && fields.canView(JOB, sending ? "employeeId" : "receiverId")
                && fields.canView(JOB, sending ? "sendTeamId" : "receiveTeamId");
    }

    /** 库位以仓库为上级。隐藏仓库时不返回任何库位信息。 */
    private boolean warehouseVisible() {
        // 使用最小可见名称，绝不拼接无权读取的代码。
        return allowed("basic:warehouse:query") && fields.canView(JOB, "warehouseId")
                && fields.canView("basicWarehouse", "name");
    }

    /** 库位需有独立查看及所属仓库权。 */
    private boolean locationVisible() {
        // 先复核本域和上级，再核原档。
        return warehouseVisible() && allowed("basic:location:query") && fields.canView(JOB, "locationId")
                && fields.canView("basicLocation", "warehouseId") && fields.canView("basicLocation", "name");
    }

    /** 只认明确的仓库范围，父仓和归属部门都不传递子仓权限。 */
    private static boolean includes(ResolvedDataScope scope, Long id) {
        // 空范围和空主键均不参与匹配。
        return scope != null && id != null && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id));
    }

    /** 以关联时的班组主键取当前可见名称。历史人员换组不能改变已登记班组。 */
    private Map<Long, String> teamNames(Collection<DispatchHandoverEntity> records) {
        // 两边各自控制，不以送出权代替接收权。
        boolean send = teamVisible(true);
        // 对无权的一侧不读取班组主键对应的姓名或信息。
        boolean receive = teamVisible(false);
        // 两侧按同一批次收集，去重后只查一次。
        var ids = new TreeSet<Long>();
        for (var item : records) {
            // 仅加入有权且实际存在的关联。
            if (send && item.getSendTeamId() != null) ids.add(item.getSendTeamId());
            if (receive && item.getReceiveTeamId() != null) ids.add(item.getReceiveTeamId());
        }
        if (ids.isEmpty()) return Map.of();
        // 历史允许停用，范围仍按班组的原建档归属裁剪。
        var q = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId, TeamEntity::getName)
                .in(TeamEntity::getId, ids);
        // 同一条记录部分关联失权只隐藏对应的键和名称。
        return teams.selectList(scopes.query(q, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(TeamEntity::getId, TeamEntity::getName));
    }

    /** 先取有权且实际存在的仓库，防止通过历史库位名反推隐藏仓库。 */
    private Map<Long, String> warehouseNames(Collection<DispatchHandoverEntity> records) {
        if (!warehouseVisible()) return Map.of();
        // 由本次已授权派工中出现的主键与真实查询范围取交集。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 多张派工使用同一仓库只读一次。
        var ids = records.stream().map(DispatchHandoverEntity::getWarehouseId).filter(id -> includes(scope, id)).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        // 不回显根节点或已逻辑删除的档案。
        return warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getName)
                .in(BasicWarehouseEntity::getId, ids).isNotNull(BasicWarehouseEntity::getParentId))
                .stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, BasicWarehouseEntity::getName));
    }

    /** 只在仓库和库位均可见时读取真实直属库位。 */
    private Map<Long, BasicLocationEntity> bins(Collection<DispatchHandoverEntity> records, Set<Long> visible) {
        if (visible.isEmpty() || !locationVisible()) return Map.of();
        // 仅收集可见仓库下的非空引用。
        var ids = records.stream().filter(item -> item.getWarehouseId() != null && visible.contains(item.getWarehouseId()))
                .map(DispatchHandoverEntity::getLocationId).filter(id -> id != null).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        // 双重限制，在装配各行时还会逐条比对归属。
        return locations.selectList(Wrappers.lambdaQuery(BasicLocationEntity.class)
                .select(BasicLocationEntity::getId, BasicLocationEntity::getName, BasicLocationEntity::getWarehouseId)
                .in(BasicLocationEntity::getId, ids).in(BasicLocationEntity::getWarehouseId, visible))
                .stream().collect(Collectors.toMap(BasicLocationEntity::getId, Function.identity()));
    }

    /** 按原单本次可见的派工主键批量回显，工资、质检与库存来源不会调用此投影。 */
    void attach(List<DispatchVO> rows) {
        if (rows.isEmpty() || !teamVisible(true) && !teamVisible(false) && !warehouseVisible()) return;
        // 仅当前交接中的记录可能持有引用，历史未登记记录绝不按现有员工资料推算。
        var ids = rows.stream().filter(row -> DispatchStatus.PENDING.equalsValue(row.getStatus())
                        || DispatchStatus.RECEIVED.equalsValue(row.getStatus()))
                .map(DispatchVO::getId).distinct().toList();
        if (ids.isEmpty()) return;
        // 同一派工至多一条本轮关联，无关联的派工维持原值。
        var records = links.selectByIds(ids).stream().collect(Collectors.toMap(DispatchHandoverEntity::getDispatchId, Function.identity()));
        if (records.isEmpty()) return;
        // 三个来源均按当前身份和档案权限批量读取。
        var names = teamNames(records.values());
        // 库位只能使用上游可见的仓库。
        var places = warehouseNames(records.values());
        // 只回读本批次出现的所属关系。
        var binsById = bins(records.values(), places.keySet());
        for (var row : rows) {
            // 每张派工只认自己的关联。
            var item = records.get(row.getId());
            if (item == null) continue;
            // 同一班组同时出现在两侧时仍须分别验权。
            if (teamVisible(true) && item.getSendTeamId() != null && names.containsKey(item.getSendTeamId())) {
                // 无权的主键和名称不得分开输出。
                row.setSendTeamId(item.getSendTeamId());
                row.setSendTeamName(names.get(item.getSendTeamId()));
            }
            if (teamVisible(false) && item.getReceiveTeamId() != null && names.containsKey(item.getReceiveTeamId())) {
                // 接收方的名称来自登记时关联的生产班组。
                row.setReceiveTeamId(item.getReceiveTeamId());
                row.setReceiveTeamName(names.get(item.getReceiveTeamId()));
            }
            if (item.getWarehouseId() == null || !places.containsKey(item.getWarehouseId())) continue;
            // 已核对主键和原仓库范围。
            row.setWarehouseId(item.getWarehouseId());
            row.setWarehouseName(places.get(item.getWarehouseId()));
            if (item.getLocationId() == null) continue;
            // 跨仓错配或缺失时不输出库位。
            var bin = binsById.get(item.getLocationId());
            if (bin != null && item.getWarehouseId().equals(bin.getWarehouseId())) {
                // 始终使用真实有权名称。
                row.setLocationId(bin.getId());
                row.setLocationName(bin.getName());
            }
        }
    }

    /** 只在派工锁中读取已存在的本轮引用，先核动作与开放路径，再核对实际状态。 */
    DispatchHandoverEntity prepare(DispatchEntity row, DispatchActionDTO input, DispatchAction action) {
        // 只要提交了键就须按动作验证，禁止在其他动作夹带显式空值清除引用。
        boolean team = input.getSendTeamId() != null || input.getReceiveTeamId() != null
                || fields.submitted(input, "sendTeamId") || fields.submitted(input, "receiveTeamId");
        // 地点允许首次签收补录，不能用于调整或冲销。
        boolean place = input.getWarehouseId() != null || input.getLocationId() != null
                || fields.submitted(input, "warehouseId") || fields.submitted(input, "locationId");
        // 交接关联不接受普通编辑或签收时改写收发班组。
        check(!team || action == DispatchAction.HANDOVER, "仅在交接送出时登记收发班组");
        check(!place || action == DispatchAction.HANDOVER || action == DispatchAction.RECEIVE, "仅在交接送出或首次签收时登记仓位");
        check(input.getLocationId() == null || input.getWarehouseId() != null, "登记库位时须同时选择所属仓库");
        // 其他生产动作不需要交接关联的查询权。
        if (action != DispatchAction.HANDOVER && action != DispatchAction.RECEIVE
                && !(action == DispatchAction.REVERSE && (DispatchStatus.PENDING.equalsValue(row.getStatus())
                || DispatchStatus.RECEIVED.equalsValue(row.getStatus())))) return null;
        // 持有派工锁至事务提交，避免分批签收跨版本写入。
        permit(TransactionSynchronizationManager.isActualTransactionActive());
        // 同一派工所有交接修改均在原派工行锁内串行。先读本轮关系，再依次锁班组、仓库、库位。
        var old = links.selectById(row.getId());
        // 送出前若遇到未释放的异常引用不能覆盖。
        check(action != DispatchAction.HANDOVER || old == null, INVALID);
        // 与普通签收共用入口，只有实际登记或此前保存的来源需要额外权限。
        routes(team || old != null && (old.getSendTeamId() != null || old.getReceiveTeamId() != null),
                place || old != null && old.getWarehouseId() != null, input.getLocationId() != null || old != null && old.getLocationId() != null);
        return old;
    }

    /** 批量锁定送出时的员工归属。只有本次明确提交的班组才核实，不从创建部门、派工人或姓名补值。 */
    private void verifyEmployees(DispatchEntity row, DispatchHandoverEntity item) {
        // 相同员工两侧去重，按主键顺序读。
        var ids = new TreeSet<Long>();
        if (item.getSendTeamId() != null) ids.add(row.getEmployeeId());
        if (item.getReceiveTeamId() != null) ids.add(row.getReceiverId());
        if (ids.isEmpty()) return;
        // 先前已锁定在职员工，此处按原员工范围重新取得其实际归属，空归属不得冒用其他班组。
        var homes = new HashMap<Long, Long>();
        for (var employee : employees.lock(ids, resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE))) {
            // 空归属保留原语义。
            homes.put(employee.getId(), employee.getTeamId());
        }
        // 不允许借用一侧的班组替代另一侧。
        check(item.getSendTeamId() == null || item.getSendTeamId().equals(homes.get(row.getEmployeeId())), INVALID);
        check(item.getReceiveTeamId() == null || item.getReceiveTeamId().equals(homes.get(row.getReceiverId())), INVALID);
    }

    /** 在职员工仅送出时校验所属班组，签收和冲销按当时实际保存的班组核对。 */
    private void verifyTeams(DispatchEntity row, DispatchHandoverEntity item, DispatchAction action) {
        // 缺一侧时不需要另一侧的授权。
        var ids = new TreeSet<Long>();
        if (item.getSendTeamId() != null) {
            // 限制新增及再次读取送出班组。
            permit(teamVisible(true));
            ids.add(item.getSendTeamId());
        }
        if (item.getReceiveTeamId() != null) {
            // 独立限制接收班组。
            permit(teamVisible(false));
            ids.add(item.getReceiveTeamId());
        }
        if (ids.isEmpty()) return;
        if (action == DispatchAction.HANDOVER) {
            // 只在建立关联时要求相应修改权。
            if (item.getSendTeamId() != null) fields.requireEdit(JOB, "sendTeamId");
            if (item.getReceiveTeamId() != null) fields.requireEdit(JOB, "receiveTeamId");
            // 收发角色与实际人员归属逐个匹配。
            verifyEmployees(row, item);
        }
        // 锁定原班组，限定正式范围。
        var selected = teams.lock(ids, resolver.resolve(DataScopeTypeEnum.PERSONNEL_TEAM));
        // 反向解除原引用允许班组已停用，不能取消权限或记录范围校验。
        permit(selected.size() == ids.size());
        if (action == DispatchAction.REVERSE) return;
        // 只有处于启用状态的生产班组可正向办理。
        permit(fields.canView("personnelTeam", "production") && fields.canView("personnelTeam", "disabled"));
        check(selected.stream().allMatch(team -> Boolean.TRUE.equals(team.getProduction())
                && Boolean.FALSE.equals(team.getDisabled())), INVALID);
    }

    /** 先限制业务仓库的查看及操作范围，再按固定顺序共享锁定仓库和库位。 */
    private void verifyPlace(DispatchHandoverEntity item, boolean recording, boolean reverse) {
        // 仅班组记录不依赖仓库授权。
        var warehouse = item.getWarehouseId();
        if (warehouse == null) {
            // 历史损坏记录不得按无仓位处理。
            check(item.getLocationId() == null, INVALID);
            return;
        }
        // 查询权限和操作范围独立，不因上级仓、部门或派工权限扩大。
        permit(warehouseVisible() && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), warehouse)
                && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), warehouse));
        // 签收、冲销不会重填先前的仓库。
        if (recording) fields.requireEdit(JOB, "warehouseId");
        // 共享锁持有至派工单和从表同事务完成，防止同时停用或删除。
        var places = warehouses.shareByIds(List.of(warehouse));
        check(places.size() == 1 && places.getFirst().getParentId() != null
                && (reverse || Boolean.TRUE.equals(places.getFirst().getEnabled())), INVALID);
        // 库位可选，未登记时不要求库位授权。
        var location = item.getLocationId();
        if (location == null) return;
        // 上级仓可见不能代替库位权，正向校验启用字段。
        permit(locationVisible() && (reverse || fields.canView("basicLocation", "enabled")));
        if (recording) fields.requireEdit(JOB, "locationId");
        // 反向允许停用，仍需锁内核对库位的真实归属。
        var selected = locations.shareByIds(List.of(location));
        check(selected.size() == 1 && warehouse.equals(selected.getFirst().getWarehouseId())
                && (reverse || Boolean.TRUE.equals(selected.getFirst().getEnabled())), INVALID);
    }

    /** 审计只记录公开的字段标题和有变化的事实。 */
    private static void changed(List<AuditFieldChange> out, String key, String label, Long value) {
        // 业务值和主键均不进入审计。
        if (value != null) out.add(AuditFieldChange.builder().field(key).label(label).after("已变更").build());
    }

    /** 在派工行锁内办理本轮引用。已有签收、修复、工资或库存占用由派工主流程先行核实。 */
    List<AuditFieldChange> save(DispatchEntity before, DispatchEntity row, DispatchActionDTO input,
                                DispatchAction action, DispatchHandoverEntity old) {
        // 新建引用只来自手工确认的有效主键。
        boolean posting = action == DispatchAction.HANDOVER;
        // 只要有已登记值就不得以分批签收覆盖。
        boolean place = input.getWarehouseId() != null;
        // 没有任何引用的普通交接沿用原业务。
        if (old == null && !place && input.getSendTeamId() == null && input.getReceiveTeamId() == null) return List.of();
        // 防止在非派工事务中操作引用。
        permit(TransactionSynchronizationManager.isActualTransactionActive());
        // 分批签收不可改换地点，首次签收可在尚未登记地点时补填。
        check(!place || posting || action == DispatchAction.RECEIVE && before.getReceivedQuantity() == null
                && (old == null || old.getWarehouseId() == null), "交接地点仅可在送出或未登记仓位的首次签收时填写");
        // 按原派工定位唯一关联。原归属只允许在交接送出时确定，后续只补未填仓位。
        var item = new DispatchHandoverEntity();
        item.setDispatchId(row.getId());
        item.setSendTeamId(old == null ? input.getSendTeamId() : old.getSendTeamId());
        item.setReceiveTeamId(old == null ? input.getReceiveTeamId() : old.getReceiveTeamId());
        item.setWarehouseId(old == null || place ? input.getWarehouseId() : old.getWarehouseId());
        item.setLocationId(old == null || place ? input.getLocationId() : old.getLocationId());
        // 锁内复核班组、仓库与库位。冲销时沿用真实已登记关系，原档停用不阻止释放。
        verifyTeams(row, item, action);
        // 先验仓库范围和所属关系，不产生任何库存增减。
        verifyPlace(item, place, action == DispatchAction.REVERSE);
        // 审计事件与派工状态同批提交。
        var audit = new ArrayList<AuditFieldChange>();
        // 已签收冲销和部分签收冲销保留交接，只有最终回到已下线才解除本轮关系。
        boolean release = action == DispatchAction.REVERSE && DispatchStatus.PENDING.equalsValue(before.getStatus())
                && DispatchStatus.OFFLINE.equalsValue(row.getStatus());
        if (!release && old != null && !place) return List.of();
        // 等待上游锁期间失权须中止整个派工事务。
        RequestUtil.verifyCurrentSession();
        if (release) {
            // 当前有效关系随送出动作撤回，关联按父单唯一键删除，派工及原有冲销记录不删除。
            check(links.deleteById(row.getId()) == 1, INVALID);
        } else if (old == null) {
            // 新轮次仅有一个派工主键，数据库主键防止重复占用。
            check(links.insert(item) == 1, INVALID);
        } else {
            // 只更新已存在关联中的空仓位，原班组键不能被首次签收请求覆盖。
            var patch = new DispatchHandoverEntity();
            patch.setWarehouseId(item.getWarehouseId());
            patch.setLocationId(item.getLocationId());
            // 即使出现异常并发变更也不允许覆盖原地点。
            check(links.update(patch, Wrappers.lambdaUpdate(DispatchHandoverEntity.class)
                    .eq(DispatchHandoverEntity::getDispatchId, row.getId())
                    .isNull(DispatchHandoverEntity::getWarehouseId).isNull(DispatchHandoverEntity::getLocationId)) == 1, INVALID);
        }
        if (posting || release) {
            // 只登记实际发生变化的班组字段。
            changed(audit, "sendTeamId", "送出班组", item.getSendTeamId());
            changed(audit, "receiveTeamId", "接收班组", item.getReceiveTeamId());
        }
        // 地点在首次登记或解除时保留脱敏变更记录。
        changed(audit, "warehouseId", "交接仓库", item.getWarehouseId());
        changed(audit, "locationId", "交接库位", item.getLocationId());
        return audit;
    }
}
