package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleReturnEntry;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 覆盖入口、字段、借还占用及高精度计薪与报价。 */
class SampleServiceTest {
    /** 执行流程：过滤报价及历史同款维护 -> 新订单和更换表头款号必须按样单检查许可。 */
    @Test
    void sampleOrderChecksOnlyNewOrReplacedHeaderStyle() {
        // 只检查保存阶段取得授权款号后的分支，其他依赖不参与。
        var service = new SampleService(null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        // 记录实际提交给款号策略的单据类型与主键。
        var policy = mock(ProductItemPolicyService.class);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "itemPolicy", policy);
        // 同款维护和独立报价均不能被新增下单条件阻断。
        var original = new SampleDocument();
        original.styleId = 31L;
        var current = new SampleDocument();
        current.styleId = 31L;
        service.checkOrderStyle(quote, null, current);
        service.checkOrderStyle(order, original, current);
        verifyNoInteractions(policy);
        // 新建样品订单即使款号曾被其他单据使用，仍须单独核验。
        service.checkOrderStyle(order, null, current);
        verify(policy).requireOrderable(BizOrderTypeEnum.SAMPLE_ORDER, Set.of(31L));
        // 换款以新主键为准，许可失败必须终止保存。
        current.styleId = 32L;
        doThrow(new BusinessException("款号未允许下单")).when(policy)
                .requireOrderable(BizOrderTypeEnum.SAMPLE_ORDER, Set.of(32L));
        assertThrows(BusinessException.class, () -> service.checkOrderStyle(order, original, current));
    }

    /** 每类单据须有独立范围和单号、可复用的明细授权。 */
    @Test void eachDocumentHasItsOwnScope() {
        Set<Object> scopes=new HashSet<>(), numbers=new HashSet<>();
        for (var kind:SampleKind.values()) {
            var page=PageModule.valueOf(kind.resource);
            assertEquals(kind.permission,page.prefix);
            assertEquals(kind.scope,page.scope());
            assertTrue(scopes.add(kind.scope));
            assertTrue(numbers.add(kind.number));
            assertTrue(DetailColumn.sections(kind.resource).containsKey("lines"));
            assertEquals(kind==loan,kind.transitions().contains("return"));
            assertTrue(kind.required.stream().allMatch(v -> kind.headers.contains(v) || kind.columns.contains(v)));
            assertFalse(kind.headers.contains("amount"));
            assertFalse(kind.columns.contains("lineAmount"));
        }
        assertEquals(8,scopes.size());
    }

    /** 列表状态按中文显示筛选，原文经参数绑定，关联排序只按授权来源标签。 */
    @Test void headersUseVisibleLabelsAndBoundTerms() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"sample-list"), SampleDocument.class);
        var input=new SampleQueryDTO();
        var status=new PageParam.HeaderFilter();
        status.setField("status");
        status.setValue("已审核");
        var color=new PageParam.HeaderFilter();
        color.setField("color");
        color.setValue("12%_");
        input.setHeaderFilters(List.of(status,color));
        var sort=new PageParam.HeaderSort();
        sort.setField("styleId");
        sort.setAsc(false);
        input.setHeaderSort(sort);
        var query=Wrappers.lambdaQuery(SampleDocument.class);
        input.applyHeaders(query,input.requestedHeaders(),kind ->
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS,11L,List.of(12L))
                        .withProductStage(ResolvedDataScope.ProductStage.DESIGN));
        var sql=query.orderByDesc(SampleDocument::getId).getSqlSegment();
        assertTrue(sql.contains("WHEN 'APPROVED' THEN '已审核'"));
        assertTrue(sql.contains("sample_document.quote_color"));
        assertTrue(sql.contains("s.create_by=11 OR s.department_id IN (12)"));
        assertTrue(sql.contains("AND s.design_flag=1"));
        assertTrue(sql.contains("ORDER BY (SELECT CONCAT(s.code,' · ',s.name)"));
        assertFalse(sql.contains(color.getValue()));
        assertTrue(query.getParamNameValuePairs().containsValue("%12\\%\\_%"));
        input.setHeaderFilters(List.of(color,color));
        assertThrows(BusinessException.class,input::requestedHeaders);
        input.setHeaderFilters(null);
        sort.setField("departmentId");
        assertThrows(BusinessException.class,input::requestedHeaders);
    }

    /** 样单按款号排序时，全部部门也只使用可见款类的标签，未解析或无授权均不投影。 */
    @Test void sampleStyleHeaderRespectsStageEvenWithAllDepartments() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"sample-stage"), SampleDocument.class);
        // 模拟表头按款号升序排列。
        var input = new SampleQueryDTO();
        var sort = new PageParam.HeaderSort();
        sort.setField("styleId");
        sort.setAsc(true);
        input.setHeaderSort(sort);
        for (var stage : ResolvedDataScope.ProductStage.values()) {
            // 逐档检查相同范围下的款号子查询，不能依赖前端筛选参数。
            var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 11L, List.of()).withProductStage(stage);
            var query = Wrappers.lambdaQuery(SampleDocument.class);
            input.applyHeaders(query, input.requestedHeaders(), kind -> scope);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains(switch (stage) {
                case FORMAL -> "AND s.design_flag=0";
                case DESIGN -> "AND s.design_flag=1";
                case BOTH -> "AND s.design_flag IN (0,1)";
                default -> "AND 1=0";
            }), sql);
        }
    }

    /** 单据间不共享列权限，隐藏金额和失权来源禁止用排序、筛选和工作簿旁路读取。 */
    @Test void hiddenColumnsAndUnregisteredSheetsAreRejectedBeforeReading() {
        var fields=mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var service=new SampleService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var input=new SampleQueryDTO();
            var sort=new PageParam.HeaderSort();
            sort.setAsc(true);
            sort.setField("amount");
            input.setHeaderSort(sort);
            assertThrows(BusinessException.class,()->service.page(order,input));
            when(fields.canView("sampleWage","amount")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(wage,input));
            sort.setField("sourceId");
            assertThrows(BusinessException.class,()->service.page(wage,input));
            when(fields.canView("sampleOrder","number")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(loan,input));
            assertThrows(BusinessException.class,()->service.workbook(loan,18L,"returns",true));
            when(fields.canView("sampleLoan","lines")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.workbook(loan,18L,"lines",false));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 归还记录按事件主键追加，客户端乱序不影响扩展值归属，整单还清也经过必填校验。 */
    @Test void returnFieldsFollowNewEventKeys() {
        assertEquals("归还记录",DetailColumn.sections("sampleLoan").get("returns"));
        assertEquals("returnQuantity",DetailColumn.permission("returns"));
        var design=mock(PageDesignService.class);
        var service=new SampleService(null,null,null,design,null,null,null,null,null,null,null,null,null,null);
        var first=Map.of("ext_20",List.of("完整"));
        var second=Map.of("ext_20",List.of("待清洗"));
        var entries=List.of(new SampleReturnEntry(100L,1L,BigDecimal.ONE),new SampleReturnEntry(101L,2L,BigDecimal.ONE));
        service.saveReturnFields(17L,entries,List.of(new SampleReturnDTO.Item(2L,"1",null,second),
                new SampleReturnDTO.Item(1L,"1",null,first)));
        verify(design).saveRowChanges(eq("sampleLoan"),eq(17L),eq("returns"),
                argThat(rows -> rows.size()==2 && first.equals(rows.get(0).getRowExtensions()) && second.equals(rows.get(1).getRowExtensions())),
                eq(Collections.nCopies(2,null)),eq(List.of(100L,101L)),eq(Set.of()));
        service.saveReturnFields(17L,List.of(new SampleReturnEntry(102L,1L,BigDecimal.ONE)),null);
        verify(design).saveRowChanges(eq("sampleLoan"),eq(17L),eq("returns"),
                argThat(rows -> rows.size()==1 && rows.getFirst().getRowExtensions()==null),
                eq(Collections.nCopies(1,null)),eq(List.of(102L)),eq(Set.of()));
    }

    /** 字段合并保留空值与缺键区别，行 id 不转为浮点。 */
    @Test void readExplicitFields() throws Exception {
        String json="""
            {"id":"9223372036854775800","version":0,"remark":null,"laborCost":2.05,
             "lines":[{"id":"101","price":"0.00000011","rowExtensions":{"x":["a"]}}]}
            """;
        var dto=new ObjectMapper().readValue(json,SampleUpdateDTO.class);
        assertEquals(9223372036854775800L,dto.getId());
        assertTrue(dto.getValues().containsKey("remark"));
        assertFalse(dto.getValues().containsKey("date"));
        assertEquals("2.05",dto.getValues().get("laborCost"));
        assertEquals(101L,dto.getLines().getFirst().getId());
        assertEquals(List.of("a"),dto.getLines().getFirst().getRowExtensions().get("x"));
    }

    /** 报价执行八位精度及利润率换算。 */
    @Test void quoteAddsChargesBeforeMarkup() {
        var doc=new SampleDocument();
        doc.laborCost=new BigDecimal("20");
        doc.otherCost=new BigDecimal("5");
        doc.profitRate=new BigDecimal("10");
        var row=sample("蓝","S","1.95");
        row.price=new BigDecimal("30");
        SampleService.calculate(quote,doc,List.of(row));
        assertEquals(new BigDecimal("58.50000000"),row.lineAmount);
        assertEquals(new BigDecimal("91.85000000"),doc.amount);
    }

    /** 工资不会套用报价成本或利润。 */
    @Test void wageUsesOnlyWorkRate() {
        var doc=new SampleDocument();
        doc.laborCost=BigDecimal.TEN;
        var row=sample("蓝","S","3");
        row.price=new BigDecimal("0.00000011");
        SampleService.calculate(wage,doc,List.of(row));
        assertEquals(new BigDecimal("0.00000033"),doc.amount);
        row.price=new BigDecimal("999999999999999999");
        assertThrows(BusinessException.class,()->SampleService.calculate(wage,doc,List.of(row)));
    }

    /** 无来源权限或错误的业务维度必须在读取分页和总数前拒绝。 */
    @Test void filtersCannotProbeHiddenSourcesOrUseLineIdsAsHeaderFilters() {
        var fields=mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var service=new SampleService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var byItem=new SampleQueryDTO();
            byItem.setStyleId(15L);
            var byOrder=new SampleQueryDTO();
            byOrder.setSourceId(25L);
            var byWorker=new SampleQueryDTO();
            byWorker.setEmployeeId(35L);
            when(fields.canView("sampleWage","lines")).thenReturn(false);
            when(fields.canView("sampleProgress","lines")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(progress,byWorker));
            assertThrows(BusinessException.class,()->service.page(quote,byWorker));
            when(fields.canView("systemUser","realName")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(wage,byWorker));
            assertThrows(BusinessException.class,()->service.page(wage,byOrder));
            assertThrows(BusinessException.class,()->service.page(quote,byOrder));
            assertThrows(BusinessException.class,()->service.page(schedule,byItem));
            when(fields.canView("productItem","materials")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.options(quote,"materialId",null,15L));
            when(fields.canView("productItem","code")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(order,byItem));
            when(fields.canView("sampleQuote","styleId")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(quote,byItem));
            when(fields.canView("sampleOrder","number")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.page(review,byOrder));
        } finally { RequestUtil.remove(); }
    }

    /** 行字段不能绕过所属明细组，借单也不能绕过来源样品订单和款号。 */
    @Test void selectionAndLoanFollowSourceRights() {
        var granted=mock(FieldAccess.class);
        when(granted.canView(anyString(),anyString())).thenReturn(true);
        var service=new SampleService(null,null,granted,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            assertTrue(service.authorized(loan,"color"));
            when(granted.canView("sampleOrder","lines")).thenReturn(false);
            assertFalse(service.authorized(order,"size"));
            assertFalse(service.authorized(loan,"color"));
            when(granted.canView("sampleOrder","lines")).thenReturn(true);
            when(granted.canView("productItem","colors")).thenReturn(false);
            assertFalse(service.authorized(loan,"color"));
            assertTrue(service.authorized(loan,"size"));
            when(granted.canView("sampleWage","lines")).thenReturn(false);
            assertFalse(service.authorized(wage,"lineAmount"));
            assertFalse(service.authorized(wage,"sourceId"));
            assertTrue(service.authorized(wage,"employeeId"));
        } finally { RequestUtil.remove(); }
    }

    /** 样衣计件必须原行、原员工、原订单、原数量，不能重复占用，手工核价保留。 */
    @Test void workRowsMustMatchAndBeUnique() {
        var sheet=new SampleDocument();
        sheet.employeeId=11L;
        var header=new SampleDocument();
        header.sourceId=9L;
        var work=sample(null,null,"8");
        work.employeeId=11L;
        var row=sample(null,null,"8.0");
        row.sourceId=9L;
        row.workName="车缝";
        row.workLineId=22L;
        var source=Map.of(22L,new SampleService.WorkSource(header,work,"车缝"));
        var batch=List.of(row,new SampleLine());
        SampleService.checkWork(sheet,batch,source,Set.of());
        assertEquals(22L,row.activeWorkLineId);
        assertNull(row.price);
        assertNull(batch.getLast().activeWorkLineId);
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,batch,source,Set.of(22L)));
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(row,row),source,Set.of()));
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,batch,Map.of(),Set.of()));
        row.sourceId=12L;
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,batch,source,Set.of()));
        row.sourceId=9L;
        sheet.employeeId=14L;
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,batch,source,Set.of()));
        sheet.employeeId=11L;
        row.quantity=BigDecimal.ONE;
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,batch,source,Set.of()));
    }

    /** 同一排期从进度、产能或手工计薪时共享工作占用，不同任务批次分别核算。 */
    @Test void oneWorkAcrossProgressCapacityAndManualWage() {
        var sheet=new SampleDocument();
        sheet.employeeId=11L;
        var header=new SampleDocument();
        header.sourceId=9L;
        var progressLine=sample(null,null,"8");
        progressLine.employeeId=11L;
        progressLine.workCode="YP-1";
        var capacityLine=sample(null,null,"8");
        capacityLine.employeeId=11L;
        capacityLine.workCode="YP-1";
        var sources=Map.of(22L,new SampleService.WorkSource(header,progressLine,"车缝"),
                23L,new SampleService.WorkSource(header,capacityLine,"产能登记"));
        var first=sample(null,null,"8");
        first.sourceId=9L;
        first.workName="车缝";
        first.workLineId=22L;
        var second=sample(null,null,"8");
        second.sourceId=9L;
        second.workName="产能登记";
        second.workLineId=23L;
        var manual=sample(null,null,"8");
        manual.workCode="YP-1";
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(manual),Map.of(),Set.of()));
        manual.sourceId=9L;
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(first,second),sources,Set.of()));
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(manual,second),sources,Set.of()));
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(first,manual),sources,Set.of()));
        // 分次完工使用不同后缀。同名任务可在另一张样品单独立核算。
        capacityLine.workCode="YP-2";
        manual.sourceId=10L;
        SampleService.checkWork(sheet,List.of(first,second,manual),sources,Set.of());
        assertEquals("9:11:YP-1",first.activeWorkKey);
        assertEquals("9:11:YP-2",second.activeWorkKey);
        assertEquals("10:11:YP-1",manual.activeWorkKey);
        first.workCode="伪造来源";
        assertThrows(BusinessException.class,()->SampleService.checkWork(sheet,List.of(first),sources,Set.of()));
        manual.workCode=null;
        SampleService.checkWork(sheet,List.of(manual),Map.of(),Set.of());
        assertNull(manual.activeWorkKey);
    }

    /** 来源权限消失、来源不一致时，不能通过筛选记录数反查工资。 */
    @Test void wageFilterMatchesOnlyVisibleSourceRows() {
        var source=new SampleDocument();
        source.sourceId=9L;
        var visible=new SampleLine();
        visible.documentId=18L;
        visible.workLineId=22L;
        var hidden=new SampleLine();
        hidden.documentId=19L;
        hidden.workLineId=23L;
        var work=Map.of(22L,new SampleService.WorkSource(source,new SampleLine(),"车缝"));
        var rows=List.of(visible,visible,hidden);
        assertEquals(Set.of(18L),SampleService.visibleWageDocuments(rows,work,9L));
        assertTrue(SampleService.visibleWageDocuments(rows,Map.of(),9L).isEmpty());
        assertTrue(SampleService.visibleWageDocuments(rows,work,10L).isEmpty());
    }

    /** 开放金额字段但没有工资金额操作点，依旧不能导出工资信息。 */
    @Test void wageNeedsBothGrants() {
        var granted=mock(FieldAccess.class);
        when(granted.canView(anyString(),anyString())).thenReturn(true);
        var service=new SampleService(null,null,granted,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        try {
            assertFalse(service.authorized(wage,"price"));
            assertFalse(service.authorized(wage,"amount"));
            assertTrue(service.authorized(quote,"price"));
            assertFalse(service.authorized(quote,"materialId"));
            when(user.getAdministratorFlag()).thenReturn(true);
            assertTrue(service.authorized(wage,"amount"));
            when(granted.canView("sampleWage","amount")).thenReturn(false);
            assertFalse(service.authorized(wage,"amount"));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 借出按颜色和尺码累计，不能通过拆行或换色突破额度。 */
    @Test void reserveBorrowedQuantity() {
        var source=List.of(sample("蓝","M","2"),sample("蓝","M","1"));
        var other=List.of(sample("蓝","M","1"));
        var request=List.of(sample("蓝","M","1"),sample("蓝","M","1"));
        assertDoesNotThrow(()->SampleService.checkLoan(source,other,request));
        assertThrows(BusinessException.class,()->SampleService.checkLoan(source,request,request));
        assertThrows(BusinessException.class,()->SampleService.checkLoan(source,other,List.of(sample("黑","M","1"))));
        assertThrows(BusinessException.class,()->SampleService.checkLoan(source,other,List.of(sample("蓝","S","1"))));
    }

    /** 防止非法日期、数量和百分比。 */
    @Test void checkNumericsAndDates() {
        var doc=new SampleDocument();
        var row=sample("蓝","S","2.5");
        assertThrows(BusinessException.class,()->SampleService.calculate(order,doc,List.of(row)));
        row.quantity=BigDecimal.ONE;
        row.progress=new BigDecimal("100.1");
        assertThrows(BusinessException.class,()->SampleService.calculate(progress,doc,List.of(row)));
        row.hours=new BigDecimal("24.1");
        assertThrows(BusinessException.class,()->SampleService.calculate(capacity,doc,List.of(row)));
        row.endDate=LocalDate.of(2026,12,21);
        row.startDate=row.endDate.plusDays(1);
        assertThrows(BusinessException.class,()->SampleService.calculate(schedule,doc,List.of(row)));
        assertThrows(BusinessException.class,()->SampleService.parse(BigDecimal.class,"1.000000009","quantity"));
        assertThrows(BusinessException.class,()->SampleService.parse(LocalDate.class,"2026-02-29","date"));
    }

    /** 构造独立的款色尺码数量。 */
    private SampleLine sample(String color,String size,String qty) {
        var line=new SampleLine();
        line.color=color;
        line.size=size;
        line.quantity=new BigDecimal(qty);
        return line;
    }
}
