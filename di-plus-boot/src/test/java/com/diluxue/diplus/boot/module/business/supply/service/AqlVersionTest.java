package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 核对样例 51 至 90 件在不同送检日的档位与来源权限。
 * @author Codex
 * @since 2026/12/28
 */
class AqlVersionTest {
    private static final LocalDate CHANGE = LocalDate.of(2028, 1, 1);
    private final InspectionDetailDao dao = mock(InspectionDetailDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final InspectionDetailService service = new InspectionDetailService(dao, fields, new ObjectMapper());

    /** 前一天依旧按字码 E，生效日只改判定阈值。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.matchRule(51, "II", "2.5")).thenReturn(List.of(new AqlVO(13, 0, 1)));
        when(dao.versionRule(51, "II", "2.5", CHANGE)).thenReturn(new AqlVO(13, 1, 2));
    }

    @AfterEach
    void logout() {
        RequestUtil.remove();
    }

    /** 只修改送检日，覆盖批量、实抽量和不合格量保持不变。 */
    @Test
    void rerateOnlyWhenDateOrSampleBasisChanges() {
        var row = new SupplyRecord();
        row.inspectionType = "SAMPLE";
        row.samplingLevel = "II";
        row.qualityLevel = "2.5";
        row.quantity = BigDecimal.valueOf(51);
        row.sampleQuantity = BigDecimal.valueOf(13);
        row.rejected = BigDecimal.ONE;
        row.bizDate = CHANGE.minusDays(1);
        service.configure(SupplyKind.AccessoryQuality, row, null);
        assertEquals("拒收", InspectionDetailService.result(row));
        var previous = new SupplyRecord();
        previous.samplingLevel = row.samplingLevel;
        previous.qualityLevel = row.qualityLevel;
        previous.quantity = row.quantity;
        previous.bizDate = row.bizDate;
        service.configure(SupplyKind.AccessoryQuality, row, previous);
        verify(dao).matchRule(51, "II", "2.5");
        row.bizDate = CHANGE;
        service.configure(SupplyKind.AccessoryQuality, row, previous);
        assertEquals("接收", InspectionDetailService.result(row));
        verify(dao).versionRule(51, "II", "2.5", CHANGE);
        verify(dao).matchRule(51, "II", "2.5");
    }

    /** 外发路径引用了不可见的既有抽样阈值或判定时不得发送。 */
    @Test
    void webhookRejectsHiddenSnapshotIncludingDerivedDecision() {
        var row = new SupplyRecord();
        row.aqlSample = 13;
        for (var path : List.of("aqlSample", "aqlAc", "aqlRe", "aqlResult")) {
            assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row,
                    java.util.Map.of(), java.util.Set.of(path)));
        }
    }

    /** 无档位查看权限时不得回退到较早的基准版本。 */
    @Test
    void forbiddenNewTierMustNotFallBack() {
        when(fields.canView("qualityPlan", "rejectLimit")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.rule(BigDecimal.valueOf(51), "II", "2.5", CHANGE));
        verify(dao, never()).matchRule(anyInt(), anyString(), anyString());
    }
}
