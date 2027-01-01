package com.diluxue.diplus.boot.module.business.cost.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostResultBO;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostEntity;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 归集必须受原单和目标授权约束，且只能写未确认快照。
 * @author DiPlus
 * @since 2026/12/29
 */
@ExtendWith(MockitoExtension.class)
class MpsCostCloseTest {
    @Mock FieldAccess fields;
    @Mock MpsService mps;
    @Mock MpsCostDao costs;
    @Mock MpsStepDao steps;
    @Mock SupplyDao supply;
    @Mock CooperationDocumentDao cooperation;
    @Mock DataScopeResolver resolver;
    @Mock DataScopeOperations scopes;
    @InjectMocks MpsCostService service;

    /** 注册本组查询实体元数据，避免对数据库的依赖。 */
    @BeforeAll
    static void metadata() {
        for (var type : List.of(MpsCostEntity.class, MpsStep.class, SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 清理当前测试的权限上下文。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 构造制单锁内读取的用户及核算权限。 */
    private void login(boolean collect) {
        var grants = new UserPermission();
        grants.setPermissionList(collect
                ? List.of("mps:order:close", "mps:cost:query", "mps:cost:collect", "supply:progress:query")
                : List.of("mps:order:close", "mps:cost:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        when(mps.authorized(anyString())).thenReturn(true);
        if (!collect) return;
        // 审核通过但尚未写结案状态的同一张制单。
        var doc = new MpsOrder();
        doc.id = 10L;
        doc.version = 4;
        doc.status = MpsService.APPROVED;
        doc.totalQuantity = BigDecimal.TEN;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(mps.get(10L, true)).thenReturn(doc);
    }

    /** 未授权归集时即使可结案和查成本也不得读取费用依据。 */
    @Test
    void collectRequiresSeparateGrant() {
        login(false);
        assertThrows(BusinessException.class, () -> service.collectOnClose(10L, 4));
        verifyNoInteractions(costs, supply, steps, cooperation);
    }

    /** 没有分摊的制单结案后也不能直接撤销原核算，解结只解除本层限制。 */
    @Test
    void closedRevisionBlocksRevokeUntilReopened() {
        when(costs.closureActive(10L, 2)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.requireOpenCost(10L, 2));
        assertDoesNotThrow(() -> service.requireOpenCost(10L, 2));
        verify(costs, times(2)).closureActive(10L, 2);
        verify(costs, never()).insert(any(MpsCostEntity.class));
    }

    /** 版本冲突或没有任何实际加工来源时拒绝结案归集。 */
    @Test
    void staleOrIncompleteSnapshotFails() {
        login(true);
        assertThrows(BusinessException.class, () -> service.collectOnClose(10L, 3));
        verifyNoInteractions(costs);
        assertThrows(BusinessException.class, () -> service.collectOnClose(10L, 4));
        verify(costs, never()).insert(any(MpsCostEntity.class));
    }

    /** 已确认时跳过重算，不会因撤销结案后再次结案冲销原确认。 */
    @Test
    void confirmedSnapshotIsPreserved() {
        login(true);
        var last = new MpsCostEntity();
        last.setConfirmed(true);
        last.setResult(new CostResultBO("10", "1", List.of()));
        when(costs.selectOne(any())).thenReturn(last);
        service.collectOnClose(10L, 4);
        verifyNoInteractions(supply, cooperation, steps);
        verify(costs, never()).insert(any(MpsCostEntity.class));
    }

    /** 实际报工 -> 按原工价归集未确认版本 -> 再次撤掉仓库授权时必须整笔拒绝。 */
    @Test
    void actualCostIsRecordedWithoutConfirmationAndRechecksWarehouse() {
        login(true);
        var last = new MpsCostEntity();
        last.setConfirmed(false);
        last.setRevision(2);
        when(costs.selectOne(any())).thenReturn(last);
        var rate = new MpsStep();
        rate.price = new BigDecimal("1.2");
        when(steps.selectList(any())).thenReturn(List.of(rate));
        var source = new CostSourceBO();
        source.setKind("Progress");
        source.setId(20L);
        source.setQuantity(BigDecimal.TEN);
        when(supply.costSources(10L)).thenReturn(List.of(source));
        var record = new SupplyRecord();
        record.id = 20L;
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        when(supply.selectList(any())).thenReturn(List.of(record));
        when(costs.insert(any(MpsCostEntity.class))).thenReturn(1);
        service.collectOnClose(10L, 4);
        // 带仓报工行缺少仓库查询授权时不得再次写入。
        record.warehouseId = 21L;
        assertThrows(BusinessException.class, () -> service.collectOnClose(10L, 4));
        var saved = ArgumentCaptor.forClass(MpsCostEntity.class);
        verify(costs).insert(saved.capture());
        assertTrue(saved.getValue().getCollected());
        assertFalse(saved.getValue().getConfirmed());
        assertEquals(3, saved.getValue().getRevision());
        assertEquals("1.2", saved.getValue().getResult().laborPrice());
        assertEquals(MpsCostService.fingerprint(saved.getValue().getResult()), saved.getValue().getFingerprint());
    }
}
