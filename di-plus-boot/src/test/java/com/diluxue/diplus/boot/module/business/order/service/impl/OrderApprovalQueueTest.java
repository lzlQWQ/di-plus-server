package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Locale;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 五类审批待办按控制器绑定的原单独立授权。 */
class OrderApprovalQueueTest {
    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "approval");
        assistant.setCurrentNamespace(TradeOrderDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 仅原单可写范围，无法借用生产单或面料采购的字段和操作权限。 */
    @ParameterizedTest
    @EnumSource(OrderKind.class)
    void limitsQueueToWritableDrafts(OrderKind kind) {
        var orders = mock(TradeOrderDao.class);
        var fields = mock(FieldAccess.class);
        var scopes = mock(DataScopeOperations.class, invocation -> {
            assertEquals("query", invocation.getMethod().getName());
            assertSame(kind.scope, invocation.getArgument(1));
            return invocation.getArgument(0);
        });
        var service = new TradeOrderServiceImpl(null, orders, null, null, null, null, null,
                scopes, null, fields, null, mock(OrderReferences.class), mock(UserService.class), null, null, null, null);
        ReflectionTestUtils.setField(service, "pageFields", mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "purchaseReview", mock(PurchaseReview.class));
        ReflectionTestUtils.setField(service, "purchases", mock(PurchaseAutomation.class));
        var wrapper = Wrappers.lambdaQuery(TradeOrderEntity.class);
        var query = mock(TradeOrderQueryDTO.class);
        when(query.getPartyId()).thenReturn(null);
        when(query.getPageNum()).thenReturn(1L);
        when(query.getPageSize()).thenReturn(20L);
        when(query.getApprovalOnly()).thenReturn(true);
        // 本组只授予订单查询与审批，不开放排产周期的名称或数据范围。
        when(query.toWrapper(anyList(), isNull(), isNull(), eq(false))).thenReturn(wrapper);
        when(orders.selectPage(any(), any())).thenReturn(new Page<TradeOrderEntity>());
        var permission = new UserPermission();
        String prefix = "order:" + kind.resource.toLowerCase(Locale.ROOT) + ":";
        permission.setPermissionList(List.of(prefix + "query"));
        RequestUtil.setPermissionSource(() -> permission);
        when(fields.canView(kind.resource, "status")).thenReturn(true);
        assertThrows(BusinessException.class, () -> kind.withTarget(() -> service.queryPage(query)));
        permission.setPermissionList(List.of(prefix + "query", prefix + "approve"));
        assertThrows(BusinessException.class, () -> kind.withTarget(() -> service.queryPage(query)));
        verifyNoInteractions(orders);
        when(fields.canView(kind.resource, "orderNo")).thenReturn(true);
        kind.withTarget(() -> service.queryPage(query));
        assertTrue(wrapper.getSqlSegment().contains("status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("DRAFT"));
    }
}
