package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleProcessingDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleProcessingVO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.process;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 样单转外协独立授权、版本与受控生成。使用真实表单解析、行归属、数价及持久化入口。 */
class SampleProcessingGuardTest {
    private final CooperationDocumentDao documents=mock(CooperationDocumentDao.class);
    private final CooperationLineDao lines=mock(CooperationLineDao.class);
    private final SampleService samples=mock(SampleService.class);
    private final FieldAccess fields=mock(FieldAccess.class);
    private final PageDesignService design=mock(PageDesignService.class);
    private final CooperationAudit audit=mock(CooperationAudit.class);
    private final DataScopeResolver scopes=mock(DataScopeResolver.class);
    private final CooperationReferences archives=mock(CooperationReferences.class);
    private final BizNoUtil numbers=mock(BizNoUtil.class);
    private final SnowflakeIdGenerator ids=mock(SnowflakeIdGenerator.class);
    private final CooperationService service=new CooperationService(documents,null,lines,fields,design,null,scopes,
            ids,archives,mock(CooperationAllocation.class),mock(CooperationStock.class),null,audit,null,numbers,
            mock(ProcessingAutomation.class));
    private final SampleProcessingVO source=new SampleProcessingVO(111L,2,"YP","2027-01-20",
            51L,"示例款",61L,"示例厂",List.of(new SampleProcessingVO.Line(21L,1,"灰","M","2"),
            new SampleProcessingVO.Line(22L,0,"灰","M","3")));

    /** 单测仅模拟已通过鉴权的会话和档案，真实业务校验由服务执行。 */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() throws ReflectiveOperationException {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getDepartmentId()).thenReturn(11L);
        RequestUtil.setRequestUser(user);
        when(scopes.resolve(process.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,1L,List.of()));
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        when(archives.visible(eq(process),anyString())).thenReturn(true);
        when(numbers.generateOrderNo(process.number)).thenReturn("JG");
        when(ids.nextLongId()).thenReturn(200L,201L,202L);
        var provider=mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(samples);
        var link=CooperationService.class.getDeclaredField("sampleOrders");
        link.setAccessible(true);
        link.set(service,provider);
        when(samples.processingSource(111L,true,true)).thenReturn(source);
        when(samples.processingSource(111L,false,false)).thenReturn(source);
        when(samples.processingSource(111L,true,false)).thenReturn(source);
        when(documents.insert(any(CooperationDocument.class))).thenReturn(1);
        when(lines.insert(any(CooperationLine.class))).thenReturn(1);
    }

    /** 清除线程身份，避免影响原有外协测试。 */
    @AfterEach void clear() { RequestUtil.remove(); }

    /** 产出行使用原款号和原数量，用户单独填加工价与动态列。 */
    private static CooperationUpdateDTO.Item item(String quantity) {
        var row=new CooperationUpdateDTO.Item();
        row.put("lineType","OUTPUT");
        row.put("styleId","51");
        row.put("color","灰");
        row.put("size","M");
        row.put("quantity",quantity);
        row.put("price","2.50");
        row.setRowExtensions(Map.of("colorNote",List.of("灰")));
        return row;
    }

    /** 两条同色同码的独立样单行，首行故意带小数尾零。 */
    private static SampleProcessingDTO draft() {
        var value=new CooperationUpdateDTO();
        value.put("date","2027-01-02");
        value.put("dueDate","2027-01-20");
        value.put("processId","71");
        value.put("factoryId","61");
        value.setExtensions(Map.of("task",List.of("演示")));
        value.setLines(List.of(item("2.00"),item("3")));
        return new SampleProcessingDTO(111L,2,List.of(new SampleProcessingDTO.Line(21L,1),
                new SampleProcessingDTO.Line(22L,0)),value);
    }

    /** 一次转单一张真实草稿，单号、金额、扩展字段和审计走原路径。 */
    @Test void savesActualDraftWithExactSourceRows() {
        var input=draft();
        assertSame(source,service.sampleSource(111L));
        verifyNoInteractions(documents,lines,numbers,audit);
        assertEquals("200",service.transferSample(input));
        var doc=ArgumentCaptor.forClass(CooperationDocument.class);
        verify(documents).insert(doc.capture());
        assertEquals("DRAFT",doc.getValue().status);
        assertEquals("JG",doc.getValue().number);
        assertEquals(111L,doc.getValue().sampleOrderId);
        assertEquals(2,doc.getValue().sampleOrderVersion);
        assertNull(doc.getValue().productionId);
        assertEquals(0,new BigDecimal("12.5").compareTo(doc.getValue().totalAmount));
        var row=ArgumentCaptor.forClass(CooperationLine.class);
        verify(lines,times(2)).insert(row.capture());
        assertEquals(List.of(21L,22L),row.getAllValues().stream().map(CooperationLine::getSampleLineId).toList());
        assertEquals(List.of(1,0),row.getAllValues().stream().map(CooperationLine::getSampleLineVersion).toList());
        verify(design).save(eq(process.resource),eq(200L),eq(input.draft().getExtensions()),eq(true));
        verify(design).saveRows(eq(process.resource),eq(200L),eq("lines"),anyList(),anyList(),eq(List.of(201L,202L)),eq(true));
        verify(audit).record(same(doc.getValue()),eq("add"),isNull());
        verify(samples).processingSource(111L,true,true);
    }

    /** 套用旧预览、漏行、重复行、错误版本、改量、改厂或挂接生产单都在发号前拒绝。 */
    @Test void staleOrForgedSourcesNeverPersist() {
        var in=draft();
        assertThrows(BusinessException.class,()->service.transferSample(new SampleProcessingDTO(111L,1,in.lines(),in.draft())));
        for (var refs:List.of(List.of(in.lines().getFirst()),List.of(in.lines().getFirst(),in.lines().getFirst()),
                List.of(new SampleProcessingDTO.Line(21L,0),in.lines().getLast()),in.lines().reversed())) {
            assertThrows(BusinessException.class,()->service.transferSample(new SampleProcessingDTO(111L,2,refs,in.draft())));
        }
        for (var key:List.of("factoryId","productionId","mpsId","sampleOrderId","sampleOrderVersion")) {
            var bad=draft();
            bad.draft().put(key,"99");
            assertThrows(BusinessException.class,()->service.transferSample(bad));
        }
        for (var key:List.of("color","size","styleId","quantity","sampleLineId","productionLineId")) {
            var bad=draft();
            bad.draft().getLines().getFirst().put(key,"99");
            assertThrows(BusinessException.class,()->service.transferSample(bad));
        }
        verifyNoInteractions(documents,lines,numbers,audit);
    }

    /** 目标授权和来源字段都要在读单前判断，普通新增不接受服务端来源字段。 */
    @Test void hiddenFieldsAndOrdinaryCreationCannotAttachSource() {
        when(fields.canView(process.resource,"sampleOrderId")).thenReturn(false);
        assertThrows(BusinessException.class,()->service.sampleSource(111L));
        when(fields.canView(process.resource,"sampleOrderId")).thenReturn(true);
        when(fields.canEdit(process.resource+"Create","size")).thenReturn(false);
        assertThrows(BusinessException.class,()->service.transferSample(draft()));
        var plain=draft().draft();
        plain.put("sampleOrderId","111");
        assertThrows(BusinessException.class,()->service.save(process,plain,true));
        verifyNoInteractions(samples,documents,lines,numbers,audit);
    }

    /** 同一事务包含原单复核和目标主从保存，扩展校验失败不得登记成功审计。 */
    @Test void extensionFailureIsNotAcknowledged() throws ReflectiveOperationException {
        var tx=CooperationService.class.getMethod("transferSample",SampleProcessingDTO.class)
                .getAnnotation(Transactional.class);
        assertEquals(Isolation.READ_COMMITTED,tx.isolation());
        assertTrue(List.of(tx.rollbackFor()).contains(Exception.class));
        when(design.save(eq(process.resource),eq(200L),anyMap(),eq(true))).thenThrow(new IllegalStateException());
        assertThrows(IllegalStateException.class,()->service.transferSample(draft()));
        verifyNoInteractions(audit);
    }

    /** 已审调整、普通更新及扩展更新走同一验证，能改价和另加原料，不能交换产出或把配码改成原料。 */
    @Test void approvalAndAdjustmentsRetainOriginalProduction() {
        var doc=new CooperationDocument();
        doc.kind=process.name();
        doc.processId=71L;
        doc.factoryId=61L;
        var rows=List.of(new CooperationLine(),new CooperationLine(),new CooperationLine());
        var raw=rows.get(1);
        raw.lineType="BOM";
        raw.materialId=12L;
        raw.quantity=BigDecimal.ONE;
        for (var row:List.of(rows.getFirst(),rows.getLast())) {
            row.lineType="OUTPUT";
            row.styleId=51L;
            row.color="灰";
            row.size="M";
            row.quantity=BigDecimal.valueOf(row==rows.getFirst()?2:3);
        }
        SampleProcessingGuard.bind(source,draft(),doc,rows);
        assertNull(raw.sampleLineId);
        rows.getFirst().price=BigDecimal.TEN;
        SampleProcessingGuard.verify(source,doc,rows);
        var changed=new CooperationDocument();
        changed.sampleOrderId=doc.sampleOrderId;
        changed.sampleOrderVersion=doc.sampleOrderVersion;
        changed.processId=72L;
        changed.factoryId=61L;
        assertThrows(BusinessException.class,()->SampleProcessingGuard.protect(doc,changed));
        changed.processId=71L;
        changed.factoryId=62L;
        assertThrows(BusinessException.class,()->SampleProcessingGuard.protect(doc,changed));
        rows.getFirst().quantity=BigDecimal.ONE;
        for (var action:List.of("update","approve")) {
            assertThrows(BusinessException.class,()->service.verify(process,doc,rows,action));
        }
        rows.getFirst().lineType="BOM";
        assertThrows(BusinessException.class,()->SampleProcessingGuard.verify(source,doc,rows));
        assertThrows(BusinessException.class,()->SampleProcessingGuard.verify(source,doc,List.of(rows.getLast())));
    }
}
