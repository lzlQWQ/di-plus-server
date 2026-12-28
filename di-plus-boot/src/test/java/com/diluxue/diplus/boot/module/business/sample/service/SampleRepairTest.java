package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 样衣评审、派工来源和自然日试排回归。 */
class SampleRepairTest {
    private final FieldAccess fields=mock(FieldAccess.class);
    private final SampleDocumentDao documents=mock(SampleDocumentDao.class);
    private final SampleLineDao lines=mock(SampleLineDao.class);

    /** 用真实业务校验和模拟数据访问检查越权拒绝顺序。 */
    private SampleService service() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        return new SampleService(documents,lines,fields,null,mock(DataScopeOperations.class),null,null,null,null,null,null,null,null,null);
    }

    @AfterEach void clearUser() {
        RequestUtil.remove();
    }

    /** 历史无图、单图和图文位置的边界。 */
    @Test void annotationNeedsImageAndPositionIsOptional() {
        var row=new SampleLine();
        SampleService.validateAnnotation(row);
        row.annotation="右袖收短";
        assertThrows(BusinessException.class,()->SampleService.validateAnnotation(row));
        row.reviewImageId=1L;
        SampleService.validateAnnotation(row);
        row.pointX=BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->SampleService.validateAnnotation(row));
        row.pointY=new BigDecimal("100.00");
        SampleService.validateAnnotation(row);
        row.annotation=null;
        assertThrows(BusinessException.class,()->SampleService.validateAnnotation(row));
    }

    /** 用户提交非法坐标时不能依赖数据库隐式截断。 */
    @Test void noRoundingOfInvalidPositions() {
        var row=new SampleLine();
        row.reviewImageId=2L;
        row.annotation="领口";
        row.pointY=new BigDecimal("50.75");
        for (var invalid:List.of("-0.01","100.01","12.345")) {
            row.pointX=new BigDecimal(invalid);
            assertThrows(BusinessException.class,()->SampleService.validateAnnotation(row));
        }
        assertThrows(BusinessException.class,()->SampleService.parse(String.class,"袖".repeat(301),"annotation"));
    }

    /** 旧结论、跨单和作废评审不得进入返修排期。 */
    @Test void onlyApprovedRepairForSameOrder() {
        var src=new SampleDocument();
        src.sourceId=21L;
        src.status="APPROVED";
        src.result="返修";
        SampleService.checkReview(src,21L);
        assertThrows(BusinessException.class,()->SampleService.checkReview(src,20L));
        src.result="通过";
        assertThrows(BusinessException.class,()->SampleService.checkReview(src,21L));
        src.result="返修";
        src.status="VOID";
        assertThrows(BusinessException.class,()->SampleService.checkReview(src,21L));
    }

    /** 已被占用的评审不允许作废，不能无条件删除他人占用。 */
    @Test void rejectVoidWithActiveSchedule() {
        var service=service();
        var doc=new SampleDocument();
        doc.id=11L;
        doc.status="APPROVED";
        doc.version=2;
        when(documents.lock(11L)).thenReturn(11L);
        when(documents.selectOne(any())).thenReturn(doc);
        when(documents.repairOwner(11L)).thenReturn(13L);
        assertThrows(BusinessException.class,()->service.transition(review,"void",new SampleUpdateDTO.Transition(11L,2)));
        verify(documents).repairOwner(11L);
        verify(documents,never()).unlinkRepair(any(),any());
    }

    /** 评审查看不代表排期派工权，丢失来源字段后不能通过标签泄露。 */
    @Test void checkBothEndsAndRejectBeforeReading() {
        var service=service();
        assertTrue(service.authorized(schedule,"repairLineId"));
        assertTrue(service.authorized(review,"pointX"));
        when(fields.canView("sampleReview","reviewImageId")).thenReturn(false);
        assertFalse(service.authorized(review,"annotation"));
        assertFalse(service.authorized(review,"pointX"));
        assertThrows(BusinessException.class,()->service.transferSource(review,11L));
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        when(fields.canView("sampleReview","issue")).thenReturn(false);
        assertFalse(service.authorized(schedule,"repairLineId"));
        assertThrows(BusinessException.class,()->service.transferSource(review,11L));
        when(fields.canView("sampleOrder","number")).thenReturn(false);
        assertFalse(service.authorized(schedule,"repairReviewId"));
        verifyNoInteractions(documents);
    }

    /** 候选不允许混用两种操作权，无问题行写权的试排不能猜测外部问题主键。 */
    @Test void cannotCombineCreateAndEditOrIntroduceUnauthorizedIssue() {
        var service=service();
        when(fields.canEdit("sampleScheduleCreate","lines")).thenReturn(true);
        when(fields.canEdit("sampleSchedule","repairLineId")).thenReturn(true);
        assertThrows(BusinessException.class,()->service.options(schedule,"repairLineId",null,123L));
        assertThrows(BusinessException.class,()->service.options(schedule,"repairReviewId",null,123L));
        verifyNoInteractions(documents);
        when(fields.canEdit(eq("sampleSchedule"),anyString())).thenReturn(true);
        when(fields.canEdit("sampleSchedule","repairLineId")).thenReturn(false);
        var draft=new SampleDocument();
        draft.status="DRAFT";
        draft.id=1L;
        draft.sourceId=11L;
        draft.repairReviewId=20L;
        var assigned=new SampleLine();
        assigned.repairLineId=31L;
        var orderDoc=new SampleDocument();
        orderDoc.status="APPROVED";
        when(documents.selectOne(any())).thenReturn(draft,orderDoc);
        when(lines.selectList(any())).thenReturn(List.of(assigned));
        var input=new SamplePlanDTO(1L,11L,20L,LocalDate.of(2028,1,1),
                List.of(new SamplePlanDTO.Task(1L,2L,1,30L)));
        assertThrows(BusinessException.class,()->service.plan(input));
        verify(documents,times(2)).selectOne(any());
        verify(lines).selectList(any());
        verify(documents,never()).repairOwner(any());
    }

    /** 首尾均计入自然日，支持跨月、闰年和独立一天工期。 */
    @Test void estimatedDatesAreInclusive() {
        var start=LocalDate.of(2028,2,28);
        var tasks=List.of(new SamplePlanDTO.Task(1L,2L,2,null),new SamplePlanDTO.Task(2L,2L,1,null));
        assertEquals(List.of(new SampleService.PlannedDates(start,LocalDate.of(2028,2,29)),
                new SampleService.PlannedDates(LocalDate.of(2028,3,1),LocalDate.of(2028,3,1))),
                SampleService.plannedDates(start,tasks));
        assertThrows(BusinessException.class,()->SampleService.plannedDates(LocalDate.of(9999,12,31),tasks));
        assertThrows(BusinessException.class,()->SampleService.plannedDates(start,List.of(new SamplePlanDTO.Task(1L,2L,0,null))));
    }
}
