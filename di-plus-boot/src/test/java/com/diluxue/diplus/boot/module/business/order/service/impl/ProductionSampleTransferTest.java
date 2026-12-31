package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import java.math.BigDecimal;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证转产顺序、失败中断和按目标释放，真实数据库事务由隔离环境另验。
 * @author Codex
 * @since 2026/12/29
 */
class ProductionSampleTransferTest {
    private final TradeOrderServiceImpl service = mock(TradeOrderServiceImpl.class, CALLS_REAL_METHODS);
    private final SampleService samples = mock(SampleService.class);
    private final TradeOrderService target = mock(TradeOrderService.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final PageDesignService pages = mock(PageDesignService.class);
    private final TradeOrderAddDTO input = new TradeOrderAddDTO();

    /** 模拟已取得操作权限的用户，目标保存仍经由原服务代理。 */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(9L);
        RequestUtil.setRequestUser(user);
        ObjectProvider<TradeOrderService> proxy = mock(ObjectProvider.class);
        when(proxy.getObject()).thenReturn(target);
        when(target.create(input)).thenReturn("7001");
        ReflectionTestUtils.setField(service,"self",proxy);
        ReflectionTestUtils.setField(service,"sampleService",samples);
        ReflectionTestUtils.setField(service,"orders",orders);
        ReflectionTestUtils.setField(service,"pageFields",pages);
    }

    /** 释放当前身份，避免影响其他模块测试。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 先锁定授权来源和版本，再保存目标，建占用成功才允许触发后续动作。 */
    @Test
    void locksBeforeSavingAndClaimsOnce() {
        when(orders.claimSample(eq(7001L),eq(15L),eq(0),eq(9L),any())).thenReturn(1);
        String result = OrderKind.PRODUCTION_ORDER.withTarget(() -> service.createFromSample(15L,0,input));
        assertEquals("7001",result);
        var sequence = inOrder(samples,target,orders,pages);
        sequence.verify(samples).lockForProduction(15L,0,input);
        sequence.verify(target).create(input);
        sequence.verify(orders).claimSample(eq(7001L),eq(15L),eq(0),eq(9L),any());
        sequence.verify(pages).notifySuccess("productionOrder","create",List.of(7001L));
    }

    /** 勾选技术资料时先复核整组，部分不可用必须在新增、占用和通知之前失败。 */
    @Test
    void chosenSectionsAreVerifiedBeforeCreation() {
        var sections = "productionBom,measurements";
        doThrow(new IllegalStateException("技术资料已变化")).when(samples).lockForProduction(15L,0,input,sections);
        assertThrows(IllegalStateException.class, () -> OrderKind.PRODUCTION_ORDER.withTarget(
                () -> service.createFromSample(15L,0,input,sections)));
        verify(samples).lockForProduction(15L,0,input,sections);
        verifyNoInteractions(target,orders,pages);
    }

    /** 保存后用实际阶梯损耗复核，在建立关联与通知之前发生异常会回滚。 */
    @Test
    void checksActualLossBeforeClaimingSource() {
        var snapshots = mock(ProductionSnapshots.class);
        ReflectionTestUtils.setField(service, "snapshots", snapshots);
        when(samples.lockForProduction(15L, 0, input, "productionBom")).thenReturn(true);
        doThrow(new IllegalStateException("用量超限")).when(snapshots).checkSampleDemand(7001L, input);
        assertThrows(IllegalStateException.class, () -> OrderKind.PRODUCTION_ORDER.withTarget(
                () -> service.createFromSample(15L, 0, input, "productionBom")));
        var sequence = inOrder(samples, target, snapshots);
        sequence.verify(samples).lockForProduction(15L, 0, input, "productionBom");
        sequence.verify(target).create(input);
        sequence.verify(snapshots).checkSampleDemand(7001L, input);
        verifyNoInteractions(orders, pages);
    }

    /** 两个相同配码合计 6 千亿件，原单耗和 0% 可保存，生效阶梯 70% 后超过 12 位。 */
    @Test
    void validatesAllPiecesUsingEffectiveTierWithoutChangingUnitConsumption() {
        var line = new OrderLineAddDTO();
        line.setQuantity(new BigDecimal("300000000000"));
        input.setLines(List.of(line, line));
        var original = new ProductionBomAddDTO();
        original.setItemId(5L);
        original.setMaterialId(7L);
        original.setQuantity(BigDecimal.ONE);
        original.setLossRate(BigDecimal.ZERO);
        input.setProductionBom(List.of(original));
        var row = new ProductionBomEntity();
        row.setItemId(5L);
        row.setMaterialId(7L);
        row.setQuantity(new BigDecimal("1.00000000"));
        assertDoesNotThrow(() -> ProductionSnapshots.verifySampleDemand(input, List.of(row)));
        row.setLossRate(new BigDecimal("70"));
        assertThrows(BusinessException.class, () -> ProductionSnapshots.verifySampleDemand(input, List.of(row)));
        row.setLossRate(new BigDecimal("10"));
        assertDoesNotThrow(() -> ProductionSnapshots.verifySampleDemand(input, List.of(row)));
        assertEquals(BigDecimal.ONE, original.getQuantity());
        row.setMaterialId(8L);
        assertThrows(BusinessException.class, () -> ProductionSnapshots.verifySampleDemand(input, List.of(row)));
    }

    /** 来源异常不能落单，唯一占用失败不得产生成功通知。 */
    @Test
    void noNotificationAfterConflictAndNoCreationAfterLostAccess() {
        assertThrows(BusinessException.class, () -> OrderKind.PRODUCTION_ORDER.withTarget(
                () -> service.createFromSample(15L,0,input)));
        verifyNoInteractions(pages);
        doThrow(new IllegalStateException("版本已变更")).when(samples).lockForProduction(15L,0,input);
        assertThrows(IllegalStateException.class, () -> OrderKind.PRODUCTION_ORDER.withTarget(
                () -> service.createFromSample(15L,0,input)));
        verify(target,times(1)).create(input);
    }

    /** 释放动作重查来源权，精确按生产订单主键更新，重复释放必须失败。 */
    @Test
    void releaseRequiresOriginalAccessAndExactlyOneActiveLink() {
        when(orders.sampleOrigin(7001L)).thenReturn(15L);
        when(orders.releaseSample(eq(7001L),eq(9L),any())).thenReturn(1,0);
        OrderKind.PRODUCTION_ORDER.withTarget(() -> {
            ReflectionTestUtils.invokeMethod(service,"guardSample",7001L,true);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,"guardSample",7001L,true));
            verify(samples,times(2)).requireProductionSource(15L);
            doThrow(new IllegalStateException("来源已撤权")).when(samples).requireProductionSource(15L);
            assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(service,"guardSample",7001L,true));
            verify(orders,times(2)).releaseSample(eq(7001L),eq(9L),any());
            return null;
        });
    }
}
