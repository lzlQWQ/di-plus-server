package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.dto.FinishedHoldAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.FinishedHoldDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.FinishedHoldEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.stock.service.FinishedLotService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;

/** 生产配码、实物及订单额度必须同时满足。 */
class FinishedHoldServiceTest {
    private final OrderLineEntity line = new OrderLineEntity();
    private final Lot lot = new Lot();

    FinishedHoldServiceTest() {
        line.setColor("红");
        line.setSizeName("M");
        line.setItemId(1L);
        lot.batch = "R01";
        lot.styleId = 1L;
        lot.size = "M";
        lot.color = "红";
        lot.available = BigDecimal.TEN;
    }

    @Test
    void bothCapacitiesMustCoverTheWholeRequest() {
        assertDoesNotThrow(() -> FinishedHoldService.verify(line, lot, BigDecimal.TEN, BigDecimal.TEN));
        assertThrows(BusinessException.class, () -> FinishedHoldService.verify(line, lot, BigDecimal.ONE, BigDecimal.TEN));
        lot.available = new BigDecimal("9.999");
        assertThrows(BusinessException.class, () -> FinishedHoldService.verify(line, lot, BigDecimal.TEN, BigDecimal.TEN));
    }

    @Test
    void sameTextCannotOverrideItemIdentityOrEmptyDimensions() {
        lot.styleId = 2L;
        assertFalse(FinishedHoldService.matches(line, lot));
        lot.styleId = 1L;
        lot.color = "绿";
        assertFalse(FinishedHoldService.matches(line, lot));
        lot.color = "红";
        lot.size = "S";
        assertFalse(FinishedHoldService.matches(line, lot));
        lot.size = "";
        line.setSizeName("");
        assertFalse(FinishedHoldService.matches(line, lot));
    }

    @Test
    void onlyPositiveIntegerPiecesWithVersionAndKeys() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var input = new FinishedHoldAddDTO();
            input.setId(1L);
            input.setVersion(0);
            input.setLineId(2L);
            input.setLotId(3L);
            var validator = factory.getValidator();
            input.setQuantity(BigDecimal.ONE);
            assertTrue(validator.validate(input).isEmpty());
            input.setQuantity(new BigDecimal("1.5"));
            assertFalse(validator.validate(input).isEmpty());
            input.setQuantity(BigDecimal.ZERO);
            assertFalse(validator.validate(input).isEmpty());
            assertFalse(validator.validate(new FinishedHoldAddDTO.Release()).isEmpty());
        }
    }

    @Nested
    class Transitions {
        private final FinishedHoldDao records = mock(FinishedHoldDao.class);
        private final TradeOrderDao orders = mock(TradeOrderDao.class);
        private final OrderLineDao lines = mock(OrderLineDao.class);
        private final FieldAccess fields = mock(FieldAccess.class);
        private final FinishedLotService stock = mock(FinishedLotService.class);
        private final SupplyDao supply = mock(SupplyDao.class);
        private final ObjectProvider<FinishedLotService> provider = new ObjectProvider<>() {
            @Override
            public FinishedLotService getObject() { return stock; }
        };
        private final DataScopeOperations scopes = mock(DataScopeOperations.class, invocation -> invocation.getArgument(0));
        private final FinishedHoldService service = new FinishedHoldService(records, orders, lines, scopes, fields, supply, null, provider);
        private final FinishedHoldAddDTO input = new FinishedHoldAddDTO();

        @BeforeEach
        void setup() {
            var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "hold");
            TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
            TableInfoHelper.initTableInfo(assistant, OrderLineEntity.class);
            TableInfoHelper.initTableInfo(assistant, FinishedHoldEntity.class);
            var user = mock(RequestUser.class);
            when(user.getAdministratorFlag()).thenReturn(true);
            when(user.getUserId()).thenReturn(5L);
            RequestUtil.setRequestUser(user);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var order = new TradeOrderEntity();
            order.setId(10L);
            order.setVersion(3);
            order.setStatus("APPROVED");
            when(orders.selectOne(any())).thenReturn(order);
            when(orders.update(isNull(), any())).thenReturn(1);
            line.setId(20L);
            line.setQuantity(BigDecimal.TEN);
            when(lines.selectOne(any())).thenReturn(line);
            lot.id = 30L;
            when(stock.lockHold(eq(30L), anyBoolean())).thenReturn(lot);
            input.setId(10L);
            input.setVersion(3);
            input.setLineId(20L);
            input.setLotId(30L);
            input.setQuantity(BigDecimal.ONE);
        }

        @AfterEach
        void clear() {
            RequestUtil.remove();
        }

        @Test
        void versionGuardPrecedesAnyReservationAndNeverWritesAnIncompleteHeader() {
            when(records.insert(any(FinishedHoldEntity.class))).thenReturn(1);
            service.create(input);
            var sequence = inOrder(stock, orders, records);
            sequence.verify(stock).lockHold(30L, false);
            sequence.verify(orders).update(isNull(), any());
            sequence.verify(records).insert(argThat((FinishedHoldEntity row) ->
                    row.getOrderId() == 10 && row.getOrderVersion() == 3 && row.getLineId() == 20
                            && row.getLotId() == 30 && BigDecimal.ONE.equals(row.getQuantity())));
            input.setVersion(2);
            assertThrows(BusinessException.class, () -> service.create(input));
            verify(records, times(1)).insert(any(FinishedHoldEntity.class));
        }

        @Test
        void releaseRequiresTheOriginalHoldAndCannotBeReplayed() {
            var request = new FinishedHoldAddDTO.Release();
            request.setId(10L);
            request.setVersion(3);
            request.setHoldId(40L);
            var original = new FinishedHoldEntity();
            original.setId(40L);
            original.setVersion(0);
            original.setLineId(20L);
            original.setLotId(30L);
            when(records.selectOne(any())).thenReturn(original).thenReturn(null);
            when(records.update(any(), any())).thenReturn(1);
            service.release(request);
            assertThrows(BusinessException.class, () -> service.release(request));
            verify(stock, times(1)).lockHold(30L, true);
            verify(records).update(argThat(row -> row.getReleased() && row.getVersion() == 0), any());
        }

        @Test
        void hiddenQuantitySuppressesClaimsAndStopsWritesBeforeLockingStock() {
            when(fields.canView("productionFinishedHold", "quantity")).thenReturn(false);
            assertTrue(service.finishedClaims(30L).isEmpty());
            assertThrows(BusinessException.class, () -> service.create(input));
            verifyNoInteractions(stock, orders, records);
        }
    }
}
