package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.contract.dao.BasicAgreementDao;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.*;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 分期、有效期及采购审核前置校验，无数据库及外部连接。 */
class ContractServiceTest {
    /** 同日允许，缺失或反序拒绝。 */
    @Test
    void datesIncludeBothEnds() {
        var day = LocalDate.of(2028, 2, 29);
        assertTrue(BasicAgreementService.validDates(day, day));
        assertFalse(BasicAgreementService.validDates(day.plusDays(1), day));
        assertFalse(BasicAgreementService.validDates(null, day));
    }

    /** 按标准分钟折算 -> 尾数向下取整，零出勤按零产能。 */
    @Test
    void monthlyQuantityIsWholeAndExact() {
        var row = new BasicCapacityEntity();
        row.setPeopleQty(8);
        row.setHours(new BigDecimal("7.5"));
        row.setDays(new BigDecimal("22"));
        row.setAttendance(new BigDecimal("90"));
        row.setEfficiency(new BigDecimal("85"));
        row.setSmv(new BigDecimal("23"));
        assertEquals(new BigDecimal("2634"), BasicCapacityService.calculate(row));
        row.setAttendance(BigDecimal.ZERO);
        assertEquals(BigDecimal.ZERO, BasicCapacityService.calculate(row));
    }

    /** 起始月跨年 -> 不改原始输入，不跳过闰月。 */
    @Test
    void generationMovesByCalendarMonth() {
        var service = mock(BasicCapacityService.class, CALLS_REAL_METHODS);
        var periods = new ArrayList<LocalDate>();
        doAnswer(call -> {
            BasicCapacityAddDTO dto = call.getArgument(0);
            periods.add(dto.getPeriodStart());
            return "ok";
        }).when(service).create(any());
        var request = new BasicCapacityAddDTO();
        request.setPeriodStart(LocalDate.of(2027, 12, 1));
        assertEquals(4, service.generate(request, 4).size());
        assertEquals(List.of(LocalDate.of(2027, 12, 1), LocalDate.of(2028, 1, 1),
                LocalDate.of(2028, 2, 1), LocalDate.of(2028, 3, 1)), periods);
        assertEquals(periods.getFirst(), request.getPeriodStart());
    }

    /** 协议开关关闭且无抬头 -> 旧采购单不触发来源查询。 */
    @Test
    void defaultDoesNotRequireAgreement() {
        var service = mock(BasicAgreementService.class, CALLS_REAL_METHODS);
        var settings = mock(AutomationService.class);
        ReflectionTestUtils.setField(service, "settings", settings);
        when(settings.get(ContractPolicies.REQUIRED)).thenReturn(false);
        service.purchase(new TradeOrderEntity(), "fabricPurchase", true);
        verify(settings).get(ContractPolicies.REQUIRED);
        when(settings.get(ContractPolicies.REQUIRED)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.purchase(new TradeOrderEntity(), "fabricPurchase", true));
    }

    /** 撤审只看审核时的原键 -> 即使开关停用也要查引用。 */
    @Test
    void releaseUsesOriginalReference() {
        var service = mock(BasicAgreementService.class, CALLS_REAL_METHODS);
        var dao = mock(BasicAgreementDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var row = new TradeOrderEntity();
        row.setId(55L);
        when(dao.linked("accessoryPurchase", 55L)).thenReturn(null);
        service.purchase(row, "accessoryPurchase", false);
        verify(dao).linked("accessoryPurchase", 55L);
        verifyNoMoreInteractions(dao);
    }

    /** 两个身份均有或均缺失 -> 不使用名称推断。 */
    @Test
    void partnerMustHaveOneRole() {
        var service = mock(BasicAgreementService.class, CALLS_REAL_METHODS);
        assertThrows(BusinessException.class, () -> service.requirePartner(null, null));
        assertThrows(BusinessException.class, () -> service.requirePartner(1L, 2L));
    }

    /** 在隔离目录重建本域字段表，检查只读计算列、新增权及受控动作分离。 */
    @Test
    void modelCatalogSeparatesNewAndReadOnlyFields() {
        var access = new FieldAccess(
                BasicContractPartyVO.class, BasicContractPartyVO.Creation.class, BasicContractPartyAddDTO.class, BasicContractPartyUpdateDTO.class,
                BasicContractTitleVO.class, BasicContractTitleVO.Creation.class, BasicContractTitleAddDTO.class, BasicContractTitleUpdateDTO.class,
                BasicAgreementVO.class, BasicAgreementVO.Creation.class, BasicAgreementAddDTO.class, BasicAgreementUpdateDTO.class,
                BasicCapacityVO.class, BasicCapacityVO.Creation.class, BasicCapacityAddDTO.class, BasicCapacityUpdateDTO.class);
        assertFalse(access.definition("basicAgreement", "approved").editable());
        assertFalse(access.definition("basicCapacity", "capacityQty").editable());
        assertNull(access.definition("basicContractPartyCreate", "sharedIds"));
        assertTrue(access.definition("basicContractTitleCreate", "bankAccount").editable());
        assertTrue(access.definition("basicContractParty", "sharedIds").editable());
        assertFalse(access.definition("basicContractParty", "number").editable());
    }
}
