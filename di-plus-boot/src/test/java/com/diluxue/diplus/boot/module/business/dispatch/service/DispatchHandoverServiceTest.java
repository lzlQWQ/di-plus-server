package com.diluxue.diplus.boot.module.business.dispatch.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchHandoverDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchActionDTO;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchHandoverEntity;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 交接登记的真实人员归属、仓库范围、连续签收与反向释放。 */
class DispatchHandoverServiceTest {
    private final DispatchHandoverDao links = mock(DispatchHandoverDao.class);
    private final EmployeeDao employees = mock(EmployeeDao.class);
    private final TeamDao teams = mock(TeamDao.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final BasicLocationDao locations = mock(BasicLocationDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final UserPermission grants = new UserPermission();
    private final DispatchHandoverService handovers = new DispatchHandoverService(links, employees, teams, warehouses,
            locations, fields, new DataScopeOperations(resolver), resolver);
    private final BasicWarehouseEntity warehouse = new BasicWarehouseEntity();
    private final BasicLocationEntity location = new BasicLocationEntity();
    private final TeamEntity team = new TeamEntity();
    private final EmployeeEntity employee = new EmployeeEntity();

    /** 当前操作人仅有仓库 30 的权限，员工及班组也限定本人范围。 */
    @BeforeEach void session() {
        for (var type : List.of(TeamEntity.class, BasicWarehouseEntity.class, BasicLocationEntity.class, DispatchHandoverEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
        grants.setPermissionList(List.of("personnel:employee:query", "personnel:team:query", "basic:warehouse:query", "basic:location:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 5L, List.of(), 4L));
        var local = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 5L, List.of(), null, List.of(30L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(local);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(local);
        warehouse.setId(30L);
        warehouse.setName("西仓");
        warehouse.setParentId(1L);
        warehouse.setEnabled(true);
        location.setId(31L);
        location.setWarehouseId(30L);
        location.setName("库位甲");
        location.setEnabled(true);
        team.setId(20L);
        team.setName("生产一组");
        team.setProduction(true);
        team.setDisabled(false);
        employee.setId(10L);
        employee.setTeamId(20L);
        when(employees.lock(any(), any())).thenReturn(List.of(employee));
        when(teams.lock(any(), any())).thenReturn(List.of(team));
        when(warehouses.shareByIds(List.of(30L))).thenReturn(List.of(warehouse));
        when(locations.shareByIds(List.of(31L))).thenReturn(List.of(location));
    }

    /** 清理测试线程中的身份与事务标记。 */
    @AfterEach void clear() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
        RequestUtil.remove();
    }

    /** 原派工只带派工人员，交接时才产生接收人。 */
    private static DispatchEntity row(String status) {
        var row = new DispatchEntity();
        row.setStatus(status);
        row.setId(9L);
        row.setEmployeeId(10L);
        row.setQuantity(BigDecimal.TEN);
        if (!"OFFLINE".equals(status)) row.setReceiverId(11L);
        return row;
    }

    /** 只登记有真实归属的送出方，接收员工可以没有班组。 */
    private static DispatchActionDTO posted() {
        var input = new DispatchActionDTO();
        input.setReceiverId(11L);
        input.setSendTeamId(20L);
        input.setWarehouseId(30L);
        input.setLocationId(31L);
        return input;
    }

    /** 不登记班组和仓位不依赖附加权限，其他动作夹带交接键拒绝。 */
    @Test void ordinaryHandoverHasNoAdditionalDependency() {
        grants.setPermissionList(List.of());
        var input = new DispatchActionDTO();
        input.setReceiverId(11L);
        var before = row("OFFLINE");
        var link = handovers.prepare(before, input, DispatchAction.HANDOVER);
        assertNull(link);
        assertTrue(handovers.save(before, row("PENDING"), input, DispatchAction.HANDOVER, link).isEmpty());
        verifyNoInteractions(employees, teams, warehouses, locations);
        verify(links, never()).insert(any(DispatchHandoverEntity.class));
        for (var action : List.of(DispatchAction.REVERSE, DispatchAction.APPROVE, DispatchAction.RECEIVE)) {
            assertThrows(BusinessException.class, () -> handovers.prepare(before, posted(), action));
        }
        input.setLocationId(31L);
        assertThrows(BusinessException.class, () -> handovers.prepare(before, input, DispatchAction.HANDOVER));
        TransactionSynchronizationManager.setActualTransactionActive(false);
        assertThrows(BusinessException.class, () -> handovers.prepare(before, posted(), DispatchAction.HANDOVER));
    }

    /** 只保存经员工归属和档案锁核准的四个来源，接收方缺班组不回填。 */
    @Test void saveMatchesRealEmployeeAndEnabledSources() {
        var before = row("OFFLINE");
        var input = posted();
        var sent = row("PENDING");
        when(links.insert(any(DispatchHandoverEntity.class))).thenReturn(1);
        var link = handovers.prepare(before, input, DispatchAction.HANDOVER);
        employee.setTeamId(null);
        assertThrows(BusinessException.class, () -> handovers.save(before, sent, input, DispatchAction.HANDOVER, link));
        employee.setTeamId(22L);
        assertThrows(BusinessException.class, () -> handovers.save(before, sent, input, DispatchAction.HANDOVER, link));
        employee.setTeamId(20L);
        team.setDisabled(true);
        assertThrows(BusinessException.class, () -> handovers.save(before, sent, input, DispatchAction.HANDOVER, link));
        team.setDisabled(false);
        team.setProduction(false);
        assertThrows(BusinessException.class, () -> handovers.save(before, sent, input, DispatchAction.HANDOVER, link));
        team.setProduction(true);
        assertEquals(3, handovers.save(before, sent, input, DispatchAction.HANDOVER, link).size());
        var saved = ArgumentCaptor.forClass(DispatchHandoverEntity.class);
        verify(links).insert(saved.capture());
        assertEquals(9L, saved.getValue().getDispatchId());
        assertEquals(20L, saved.getValue().getSendTeamId());
        assertNull(saved.getValue().getReceiveTeamId());
        assertEquals(30L, saved.getValue().getWarehouseId());
        assertEquals(31L, saved.getValue().getLocationId());
    }

    /** 读取、操作范围、停用和真实归属分别检验，异仓或根仓不能登记。 */
    @Test void warehouseAndBinCannotBypassScopeOrEnabledChecks() {
        var before = row("OFFLINE");
        var input = posted();
        var sent = row("PENDING");
        input.setSendTeamId(null);
        Runnable post = () -> handovers.save(before, sent, input, DispatchAction.HANDOVER, null);
        input.setWarehouseId(99L);
        assertThrows(BusinessException.class, post::run);
        verifyNoInteractions(warehouses);
        input.setWarehouseId(30L);
        warehouse.setParentId(null);
        assertThrows(BusinessException.class, post::run);
        warehouse.setParentId(1L);
        warehouse.setEnabled(false);
        assertThrows(BusinessException.class, post::run);
        warehouse.setEnabled(true);
        location.setEnabled(false);
        assertThrows(BusinessException.class, post::run);
        location.setEnabled(true);
        location.setWarehouseId(99L);
        assertThrows(BusinessException.class, post::run);
        location.setWarehouseId(30L);
        when(fields.canView("basicLocation", "warehouseId")).thenReturn(false);
        assertThrows(BusinessException.class, post::run);
        when(fields.canView("basicLocation", "warehouseId")).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 5L, List.of(), null, List.of(99L)));
        assertThrows(BusinessException.class, post::run);
        verifyNoInteractions(links);
    }

    /** 首次签收只补未登记的仓位。部分或全部签收冲销不释放送出，最后一步才允许解除。 */
    @Test void protectFirstPlaceUntilActualHandoverIsReversed() {
        var before = row("PENDING");
        var item = new DispatchHandoverEntity();
        item.setDispatchId(9L);
        item.setSendTeamId(20L);
        when(links.selectById(9L)).thenReturn(item);
        when(links.update(any(DispatchHandoverEntity.class), any())).thenReturn(1);
        var input = new DispatchActionDTO();
        input.setWarehouseId(30L);
        input.setLocationId(31L);
        var selected = handovers.prepare(before, input, DispatchAction.RECEIVE);
        before.setReceivedQuantity(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> handovers.save(before, row("PENDING"), input, DispatchAction.RECEIVE, selected));
        before.setReceivedQuantity(null);
        assertEquals(2, handovers.save(before, row("PENDING"), input, DispatchAction.RECEIVE, selected).size());
        verify(links).update(any(DispatchHandoverEntity.class), any());
        verifyNoInteractions(employees);
        item.setWarehouseId(30L);
        item.setLocationId(31L);
        assertThrows(BusinessException.class, () -> handovers.save(before, row("RECEIVED"), input, DispatchAction.RECEIVE, selected));
        var reverse = new DispatchActionDTO();
        reverse.setReason("登记错误");
        team.setDisabled(true);
        warehouse.setEnabled(false);
        location.setEnabled(false);
        assertThrows(BusinessException.class, () -> handovers.save(before, row("RECEIVED"), reverse, DispatchAction.RECEIVE, selected));
        assertTrue(handovers.save(row("RECEIVED"), before, reverse, DispatchAction.REVERSE, item).isEmpty());
        before.setReceivedQuantity(BigDecimal.ONE);
        assertTrue(handovers.save(before, row("PENDING"), reverse, DispatchAction.REVERSE, item).isEmpty());
        verify(links, never()).deleteById(9L);
        when(links.deleteById(9L)).thenReturn(1);
        before.setReceivedQuantity(null);
        when(fields.canView("dispatchJob", "warehouseId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> handovers.save(before, row("OFFLINE"), reverse, DispatchAction.REVERSE, item));
        when(fields.canView("dispatchJob", "warehouseId")).thenReturn(true);
        assertEquals(3, handovers.save(before, row("OFFLINE"), reverse, DispatchAction.REVERSE, item).size());
        verify(links).deleteById(9L);
    }

    /** 同组双方逐项核权，仓库撤权和跨仓库位均不得通过派工回显。 */
    @Test void hideUnauthorizedSideEvenWhenBothTeamsAreEqual() {
        var linked = new DispatchHandoverEntity();
        linked.setDispatchId(9L);
        linked.setSendTeamId(20L);
        linked.setReceiveTeamId(20L);
        linked.setWarehouseId(30L);
        linked.setLocationId(31L);
        var visible = new DispatchVO();
        visible.setId(9L);
        visible.setStatus("PENDING");
        when(links.selectByIds(List.of(9L))).thenReturn(List.of(linked));
        when(teams.selectList(any())).thenReturn(List.of(team));
        when(warehouses.selectList(any())).thenReturn(List.of(warehouse));
        when(locations.selectList(any())).thenReturn(List.of(location));
        when(fields.canView("dispatchJob", "receiveTeamId")).thenReturn(false);
        location.setWarehouseId(99L);
        handovers.attach(List.of(visible));
        assertEquals(20L, visible.getSendTeamId());
        assertEquals("生产一组", visible.getSendTeamName());
        assertNull(visible.getReceiveTeamId());
        assertNull(visible.getReceiveTeamName());
        assertEquals("西仓", visible.getWarehouseName());
        assertNull(visible.getLocationId());
        assertNull(visible.getLocationName());
        when(fields.canView("personnelEmployee", "teamId")).thenReturn(false);
        when(fields.canView("basicWarehouse", "name")).thenReturn(false);
        var restricted = new DispatchVO();
        restricted.setId(9L);
        restricted.setStatus("PENDING");
        handovers.attach(List.of(restricted));
        assertNull(restricted.getWarehouseId());
        assertNull(restricted.getLocationId());
        assertNull(restricted.getSendTeamId());
        verifyNoInteractions(employees);
    }

    /** 未申请附加来源路径的应用仍可按原口径请求，显式请求受限资料时一并拒绝。 */
    @Test void optionalOpenRoutesRemainIndependent() {
        RequestUtil.setOpenAccount(10L);
        RequestUtil.setOpenRouteVerifier(key -> {
            if (key.endsWith("/basic/location/page")) throw new BusinessException("缺少库位路径");
        });
        assertFalse(handovers.projection(false));
        assertThrows(BusinessException.class, () -> handovers.projection(true));
        assertThrows(BusinessException.class, () -> handovers.prepare(row("OFFLINE"), posted(), DispatchAction.HANDOVER));
        verifyNoInteractions(warehouses, locations, employees, teams);
    }
}
