package com.diluxue.diplus.boot.module.business.workpay.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleWageBatchDTO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.workpay.domain.vo.WorkpayVO;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayDao;
import com.diluxue.diplus.boot.module.business.workpay.domain.dto.WorkpayQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEntity;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayItemEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.boot.module.business.workpay.service.WorkpayStatus.*;

/** 工资金额、工时及状态机回归。 */
class WorkpayServiceTest {
    /** 整表导出复用查询限制，只附加可见主表列，人员不导出 ID，空值和井号不丢失。 */
    @Test void exportsVisibleHeaderColumnsWithLabels() {
        var design=mock(PageDesignService.class);
        var fields=mock(FieldAccess.class);
        var sheets=mock(WorkpayDao.class);
        var staff=mock(PersonnelService.class);
        var scopes=mock(DataScopeOperations.class);
        var service=new WorkpayService(sheets,null,null,null,null,null,null,null,staff,fields,scopes,null,null,design,null, null);
        var user=mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        try {
            // 明细、停用、不上表和公司隐藏字段必须排除。
            var text=new Visible(new Field("ext_101","说明",Kind.TEXT,null,"record",true,true,true,false,true),false,false,List.of());
            var person=new Visible(new Field("ext_102","复核",Kind.USER,null,"record",true,true,true,false,true),false,false,
                    List.of(new Choice("11","员工甲",null)));
            var item=new Visible(new Field("ext_103","明细",Kind.TEXT,null,"rows.items",true,true,true,false,true),false,false,List.of());
            var hidden=new Visible(new Field("ext_104","隐藏",Kind.TEXT,null,"record",true,true,true,false,true),false,false,List.of());
            var disabled=new Visible(new Field("ext_105","停用",Kind.TEXT,null,"record",true,true,false,false,true),false,false,List.of());
            var detail=new Visible(new Field("ext_106","不展示",Kind.TEXT,null,"record",true,false,true,false,true),false,false,List.of());
            var layout=mock(Appearance.class);
            when(layout.hidden()).thenReturn(List.of("ext_104","remark"));
            when(design.schema("workpaySheet")).thenReturn(new Schema(1,List.of(text,person,item,hidden,disabled,detail),List.of(),layout));
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            when(fields.canView("workpaySheet","amount")).thenReturn(false);
            when(staff.visibleEmployeeIds()).thenReturn(List.of(9L));
            when(staff.employeeNames(anyCollection(),eq(false))).thenReturn(Map.of(9L,"员工乙"));
            var row=new WorkpayEntity();
            row.employeeId=9L;
            row.includeReward=false;
            row.status="APPROVED";
            row.extensions=Map.of("ext_101",List.of("#甲"),"ext_102",List.of("11"));
            var blank=new WorkpayEntity();
            blank.employeeId=9L;
            blank.includeReward=false;
            blank.status="APPROVED";
            when(sheets.selectList(any())).thenReturn(List.of(row,blank));
            var query=new WorkpayQueryDTO();
            query.setExtensionFilter("authorized");
            query.setMonth("2026-12");
            query.setPageSize(1L);
            // 无权先拒绝，之后验证导出不按页面截断。
            assertThrows(BusinessException.class,()->service.export(query));
            when(user.getAdministratorFlag()).thenReturn(true);
            var book=service.export(query);
            verify(design).restrict(any(LambdaQueryWrapper.class),eq("workpaySheet"),eq("authorized"));
            assertEquals(2,book.rows().size());
            assertEquals(List.of("工资单号","单据状态","工资月份","工资归属","工票小计","计入绩效","绩效金额","创建时间","修改时间",
                    "说明 [ext_101]","复核 [ext_102]"),book.columns().stream().map(c -> c.title()).toList());
            assertEquals(List.of("#甲",""),book.columns().get(9).values());
            assertEquals(List.of("员工甲",""),book.columns().get(10).values());
            assertEquals(List.of("否","否"),book.columns().get(5).values());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 批量转单先核金额与来源类别，样品计划不能直接变成实际产量。 */
    @Test void batchRejectsPlannedOrdersAndMissingAmount() {
        var fields=mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var service=new SampleService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 计划单即使有查询权限也不允许绕过工作记录。
            var date=LocalDate.of(2026,12,29);
            var planned=new SampleWageBatchDTO.Source(SampleKind.order,1L,0,BigDecimal.TEN);
            assertThrows(BusinessException.class,() -> service.wageBatch(new SampleWageBatchDTO(date,List.of(planned))));
            // 合法生产记录缺少工资金额查看权时，在查询明细前拒绝。
            when(fields.canView("sampleWage","amount")).thenReturn(false);
            var capacity=new SampleWageBatchDTO.Source(SampleKind.capacity,1L,0,BigDecimal.TEN);
            assertThrows(BusinessException.class,() -> service.wageBatch(new SampleWageBatchDTO(date,List.of(capacity))));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 按正式注册顺序构造字段目录 -> 计算值只读，调价原因只允许专用修改。 */
    @Test void salaryPermissions() {
        var fields=new FieldAccess(WorkpayVO.class,WorkpayVO.Create.class);
        assertFalse(fields.definition("workpaySheet","amount").editable());
        assertTrue(fields.definition("workpaySheet","reason").editable());
        assertNull(fields.definition("workpaySheetCreate","reason"));
        assertTrue(fields.definition("workpaySheetCreate","price").editable());
    }

    /** 按财核工单计时与旧手工计时不能在一张工资内混用。 */
    @Test void noDoublePayThroughLegacyHours() {
        var doc=new WorkpayEntity();
        doc.month="2026-02";
        doc.reward=BigDecimal.ZERO;
        var source=new WorkpayItemEntity();
        source.kind=WorkpayKind.TIMED.name();
        source.quantity=BigDecimal.ONE;
        source.itemAmount=BigDecimal.TEN;
        var old=new WorkpayItemEntity();
        old.kind=WorkpayKind.HOURS.name();
        old.quantity=BigDecimal.ONE;
        old.itemAmount=BigDecimal.ONE;
        assertThrows(BusinessException.class,() -> WorkpayService.total(doc,List.of(source,old)));
        WorkpayService.total(doc,List.of(source));
        assertEquals(BigDecimal.TEN,doc.amount);
        source.quantity=new BigDecimal("672.0001");
        assertThrows(BusinessException.class,() -> WorkpayService.total(doc,List.of(source)));
        WorkpayService.total(doc,List.of(old));
        assertEquals(BigDecimal.ONE,doc.amount);
    }

    /** 逐行取分 -> 累加绩效，禁止按合计取整造成少计。 */
    @Test void roundsEachTicketBeforeMonthlyTotal() {
        var row=new WorkpayItemEntity();
        row.kind=WorkpayKind.HOURS.name();
        row.quantity=BigDecimal.ONE;
        row.itemAmount=WorkpayService.subtotal(row.quantity,new BigDecimal("1.005"));
        var sheet=new WorkpayEntity();
        sheet.month="2026-12";
        sheet.reward=new BigDecimal("-0.50");
        WorkpayService.total(sheet,List.of(row,row));
        assertEquals(new BigDecimal("2.02"),sheet.baseAmount);
        assertEquals(new BigDecimal("1.52"),sheet.amount);
    }

    /** 负工价、超额小时、有效月份变更分别验证。 */
    @Test void rejectsImpossibleWork() {
        assertThrows(BusinessException.class,() -> WorkpayService.subtotal(BigDecimal.ONE,BigDecimal.ONE.negate()));
        assertThrows(BusinessException.class,() -> WorkpayService.subtotal(BigDecimal.ONE,new BigDecimal("0.00000001")));
        var row=new WorkpayItemEntity();
        row.kind=WorkpayKind.HOURS.name();
        row.quantity=new BigDecimal("673");
        row.itemAmount=BigDecimal.TEN;
        var sheet=new WorkpayEntity();
        sheet.month="2026-02";
        sheet.reward=BigDecimal.ZERO;
        assertThrows(BusinessException.class,() -> WorkpayService.total(sheet,List.of(row)));
        sheet.month="2028-02";
        assertDoesNotThrow(() -> WorkpayService.total(sheet,List.of(row)));
    }

    /** 未审核不得过账 -> 已过账仅允许冲销 -> 冲销后方可撤审或按新版本重结。 */
    @Test void protectsPostedWages() {
        assertThrows(BusinessException.class,() -> WorkpayService.target(DRAFT,WorkpayAction.POST));
        assertEquals(APPROVED,WorkpayService.target(DRAFT,WorkpayAction.APPROVE));
        assertEquals(POSTED,WorkpayService.target(APPROVED,WorkpayAction.POST));
        assertThrows(BusinessException.class,() -> WorkpayService.target(POSTED,WorkpayAction.POST));
        assertThrows(BusinessException.class,() -> WorkpayService.target(POSTED,WorkpayAction.REVOKE));
        assertThrows(BusinessException.class,() -> WorkpayService.target(POSTED,WorkpayAction.VOID));
        assertEquals(APPROVED,WorkpayService.target(POSTED,WorkpayAction.REVERSE));
        assertEquals(DRAFT,WorkpayService.target(APPROVED,WorkpayAction.REVOKE));
        assertEquals(VOID,WorkpayService.target(DRAFT,WorkpayAction.VOID));
        assertThrows(BusinessException.class,() -> WorkpayService.target(VOID,WorkpayAction.APPROVE));
    }
}
