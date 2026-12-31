package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.test.util.ReflectionTestUtils;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.io.ByteArrayInputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

    /** 附表不混入配码，全部列可映射，必填只作用于本组。 */
    @Test void independentGroupsAndNumericBoundaries() {
        var bean=new org.springframework.beans.BeanWrapperImpl(new SampleDetail());
        var input=new org.springframework.beans.BeanWrapperImpl(new SampleUpdateDTO());
        var doc=new org.springframework.beans.BeanWrapperImpl(new SampleDocument());
        for (var kind:List.of(order,review)) kind.sections().forEach((name,columns) -> {
            assertTrue(input.isWritableProperty(name));
            assertTrue(doc.isWritableProperty(name));
            assertTrue(columns.containsAll(kind.requiredIn(name)));
            assertTrue(columns.stream().allMatch(bean::isWritableProperty));
        });
        var row=new SampleDetail();
        row.packQuantity=new BigDecimal("1.5");
        assertThrows(BusinessException.class,() -> SampleService.checkDetail(row));
        row.packQuantity=new BigDecimal("2");
        row.lossRate=new BigDecimal("100.01");
        assertThrows(BusinessException.class,() -> SampleService.checkDetail(row));
        row.lossRate=new BigDecimal("100");
        row.verifyFrequency=BigDecimal.ZERO;
        assertThrows(BusinessException.class,() -> SampleService.checkDetail(row));
        row.verifyFrequency=BigDecimal.ONE;
        assertDoesNotThrow(() -> SampleService.checkDetail(row));
    }

    /** 按实际逐件序号展开，表内图片不依赖链接，用户输入始终是文本。 */
    @Test void evidenceSheetsRespectProjectionAndShareImageBytes() throws Exception {
        var sample=new SampleLine();
        sample.quantity=BigDecimal.valueOf(2);
        sample.color="藏青";
        sample.size="M";
        var opinion=new SampleLine();
        opinion.documentId=10L;
        opinion.issue="=2+1";
        opinion.reviewImageId=9L;
        opinion.reviewImage2Id=10L;
        opinion.reviewImage3Id=9L;
        opinion.reviewImage4Id=9L;
        opinion.annotation="不可见";
        var keys=new LinkedHashMap<String,String>();
        keys.put("issue","问题");
        keys.put("reviewImageId","图片");
        keys.put("reviewImage3Id","第三图");
        keys.put("reviewImage4Id","第四图");
        assertEquals(java.util.Set.of(9L),SampleService.pictureIds(List.of(opinion),keys.keySet()));
        assertEquals(java.util.Set.of(10L),SampleService.pictureIds(List.of(opinion),List.of("reviewImage2Id")));
        var picture=java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/w8AAgMBAp6lmV8AAAAASUVORK5CYII=");
        var bytes=SampleService.evidenceBook(Map.of("YP-A-2",sample),List.of(opinion,opinion),keys,Map.of(9L,picture),Map.of(10L,Map.of("评审单号","PS01")));
        try (var book=new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertEquals(2,book.getNumberOfSheets());
            assertEquals("YP-A-2-2",book.getSheet("样品条码").getRow(2).getCell(0).getStringCellValue());
            var reviews=book.getSheet("评审意见");
            assertEquals(5,reviews.getRow(0).getLastCellNum());
            assertEquals("PS01",reviews.getRow(1).getCell(0).getStringCellValue());
            assertEquals("=2+1",reviews.getRow(1).getCell(1).getStringCellValue());
            assertEquals(6,reviews.getDrawingPatriarch().getShapes().size());
            assertEquals(1,book.getAllPictures().size());
            assertArrayEquals(picture,book.getAllPictures().getFirst().getData());
        }
        assertThrows(BusinessException.class,() -> SampleService.evidenceBook(Map.of(),List.of(opinion),keys,Map.of(9L,new byte[0]),Map.of(10L,Map.of())));
    }

    /** 缺少来源关键字段或目标新增权限时，在访问任何单据之前拒绝。 */
    @Test void noEvidenceOrReferenceBypass() {
        var service=service();
        assertTrue(service.authorized(order,"pieceCode"));
        assertTrue(service.authorized(loan,"pieceCode"));
        when(fields.canView("sampleOrder","pieceCode")).thenReturn(false);
        assertFalse(service.authorized(loan,"pieceCode"));
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,8L,0,false));
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,8L,0,true));
        assertThrows(BusinessException.class,() -> service.exportEvidence(order,8L,0,false));
        assertThrows(BusinessException.class,() -> service.transferSource(order,8L));
        assertThrows(BusinessException.class,() -> service.transferSource(schedule,8L));
        verifyNoInteractions(documents,lines);
    }

    /** 真实投影只显示授权列，隐藏图片时既不下载也不输出坐标和批注。 */
    @Test void exportDoesNotLoadHiddenFiles() throws Exception {
        var service=service();
        var styles=mock(ProductItemDao.class);
        var files=mock(FileService.class);
        ReflectionTestUtils.setField(service,"styles",styles);
        ReflectionTestUtils.setField(service,"files",files);
        var item=new ProductItemEntity();
        item.setId(55L);
        item.setCode("KH01");
        item.setName("试样");
        when(styles.selectPage(any(),any())).thenReturn(new Page<ProductItemEntity>().setRecords(List.of(item)));
        var assessment=new SampleDocument();
        assessment.id=10L;
        assessment.version=0;
        assessment.sourceId=11L;
        var sample=new SampleDocument();
        sample.id=11L;
        sample.styleId=55L;
        sample.number="YP";
        sample.status="APPROVED";
        when(documents.selectOne(any())).thenReturn(assessment,sample);
        var sku=new SampleLine();
        sku.seq=1;
        sku.quantity=BigDecimal.ONE;
        var issue=new SampleLine();
        issue.documentId=10L;
        issue.issue="左袖过长";
        issue.reviewImageId=9L;
        issue.reviewImage2Id=10L;
        issue.reviewImage3Id=11L;
        issue.reviewImage4Id=12L;
        issue.annotation="越权文字";
        when(lines.selectList(any())).thenReturn(List.of(sku),List.of(issue));
        when(fields.canView("sampleReview","reviewImageId")).thenReturn(false);
        when(fields.canView("sampleReview","reviewImage2Id")).thenReturn(false);
        when(fields.canView("sampleReview","reviewImage3Id")).thenReturn(false);
        when(fields.canView("sampleReview","reviewImage4Id")).thenReturn(false);
        var data=service.exportEvidence(review,10L,0,false);
        try (var book=new XSSFWorkbook(new ByteArrayInputStream(data))) {
            assertEquals("YP-1-1",book.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            assertTrue(book.getAllPictures().isEmpty());
            assertFalse(book.getSheetAt(1).getRow(0).toString().contains("评审图片"));
            assertFalse(book.getSheetAt(1).getRow(1).toString().contains("越权文字"));
        }
        verifyNoInteractions(files);
        verify(documents,never()).selectList(any());
    }

    /** 同一订单的多次评审只展开一次条码，意见按授权表头顺序导出，不混用其他评审单的人员和结果。 */
    @Test void orderEvidenceMatchesRowsToScopedReviews() throws Exception {
        // 单独运行评审意见导出也需要 Lambda 查询所用的实体元数据。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sample-evidence"),
                SampleDocument.class);
        // 使用真实导出，仅模拟样衣、款号和评审读取。
        var service=service();
        var styles=mock(ProductItemDao.class);
        ReflectionTestUtils.setField(service,"styles",styles);
        var item=new ProductItemEntity();
        item.setId(55L);
        item.setCode("KH01");
        item.setName("试样");
        when(styles.selectPage(any(),any())).thenReturn(new Page<ProductItemEntity>().setRecords(List.of(item)));
        // 模拟同一来源样单的初审与复审。
        var sample=new SampleDocument();
        sample.id=11L;
        sample.styleId=55L;
        sample.number="YP";
        sample.status="APPROVED";
        var first=new SampleDocument();
        first.id=10L;
        first.sourceId=sample.id;
        first.number="PS01";
        first.employeeId=23L;
        first.status="APPROVED";
        first.version=0;
        first.result="返修";
        var second=new SampleDocument();
        second.id=12L;
        second.sourceId=sample.id;
        second.number="PS02";
        second.status="DRAFT";
        second.revisionCount=2;
        second.version=3;
        second.result="通过";
        // 创建时间倒序，与明细主键顺序相反。人员不可见时也不得回显主键。
        when(fields.canView("sampleReview","employeeId")).thenReturn(false);
        when(fields.canView("sampleReview","date")).thenReturn(false);
        when(documents.selectOne(any())).thenReturn(first,sample);
        when(documents.selectList(any())).thenReturn(List.of(second,first));
        var sku=new SampleLine();
        sku.seq=1;
        sku.quantity=BigDecimal.ONE;
        var left=new SampleLine();
        left.documentId=first.id;
        left.issue="左袖过长";
        var right=new SampleLine();
        right.documentId=second.id;
        right.issue="已改短";
        when(lines.selectList(any())).thenReturn(List.of(sku),List.of(left,right));
        // 复读生成的工作簿，校验逐件码、表头、意见位置与权限。
        var data=service.exportEvidence(review,first.id,first.version,true);
        try (var book=new XSSFWorkbook(new ByteArrayInputStream(data))) {
            assertEquals(1,book.getSheet("样品条码").getLastRowNum());
            var sheet=book.getSheet("评审意见");
            assertEquals(2,sheet.getLastRowNum());
            assertFalse(sheet.getRow(0).toString().contains("评审人"));
            assertEquals("PS02",sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals("草稿",sheet.getRow(1).getCell(2).getStringCellValue());
            assertEquals("2",sheet.getRow(1).getCell(3).getStringCellValue());
            assertEquals("通过",sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("已改短",sheet.getRow(1).getCell(7).getStringCellValue());
            assertEquals("PS01",sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals("已审核",sheet.getRow(2).getCell(2).getStringCellValue());
            assertEquals("左袖过长",sheet.getRow(2).getCell(7).getStringCellValue());
        }
    }

    /** 锚点版本过期时禁止扫描该样单的评审单和图片。 */
    @Test void staleReviewCannotExportSiblings() {
        // 旧版本请求应在读取来源之前被拦截。
        var service=service();
        var current=new SampleDocument();
        current.version=3;
        when(documents.selectOne(any())).thenReturn(current);
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,10L,2,true));
        verify(documents,never()).selectList(any());
        verifyNoInteractions(lines);
    }

    /** 汇总需额外可见单号和状态；原生产单撤权时，两种下载均不得暴露样衣码。 */
    @Test void reviewSummaryChecksGroupingFieldsAndProductionAccess() {
        // 未授权分组字段时，不发起跨单查询。
        var service=service();
        var selected=new SampleDocument();
        selected.id=10L;
        var styles=mock(ProductItemDao.class);
        ReflectionTestUtils.setField(service,"styles",styles);
        var style=new ProductItemEntity();
        style.setId(55L);
        style.setCode("KH01");
        style.setName("试样");
        when(styles.selectPage(any(),any())).thenReturn(new Page<ProductItemEntity>().setRecords(List.of(style)));
        selected.status="APPROVED";
        selected.version=0;
        selected.sourceId=11L;
        var source=new SampleDocument();
        source.id=11L;
        source.kind="order";
        source.status="APPROVED";
        source.styleId=55L;
        when(documents.selectOne(any())).thenReturn(selected,source,selected,source,selected,source,selected,source,selected,source);
        when(fields.canView("sampleReview","number")).thenReturn(false);
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,selected.id,0,true));
        when(fields.canView("sampleReview","number")).thenReturn(true);
        when(fields.canView("sampleReview","status")).thenReturn(false);
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,selected.id,0,true));
        when(fields.canView("sampleReview","status")).thenReturn(true);
        selected.status="VOID";
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,selected.id,0,true));

        // 评审与样单可见，生产来源的款号字段已经撤权。
        selected.status="APPROVED";
        source.productionOrderId=21L;
        when(fields.canView("productionOrderLine","itemId")).thenReturn(false);
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,selected.id,0,false));
        assertThrows(BusinessException.class,() -> service.exportEvidence(review,selected.id,0,true));
        verify(documents,never()).selectList(any());
        verifyNoInteractions(lines);
    }

    /** 评审扫码后每条意见对应一件，允许同件多条意见，删除条码时不留虚构数量。 */
    @Test void reviewPieceQuantityTracksCodeWithoutBorrowingThePiece() {
        // 新增意见的数量由服务端生成，评审界面没有数量输入。
        var assessment=new SampleDocument();
        assessment.result="返修";
        var first=new SampleLine();
        first.pieceCode="YP-1-1";
        var second=new SampleLine();
        second.pieceCode=first.pieceCode;
        SampleService.calculate(review,assessment,List.of(first,second));
        assertEquals(BigDecimal.ONE,first.quantity);
        assertEquals(BigDecimal.ONE,second.quantity);
        // 只有取消了逐件码的意见才清空派生数量。
        first.pieceCode=null;
        SampleService.calculate(review,assessment,List.of(first,second));
        assertNull(first.quantity);
        assertEquals(BigDecimal.ONE,second.quantity);
    }

    /** 补充照片不能替代主图承载坐标或文字。 */
    @Test void supplementalPicturesCannotReceivePrimaryAnnotation() {
        var line=new SampleLine();
        line.reviewImage4Id=8L;
        SampleService.validateAnnotation(line);
        line.annotation="副图没有主图点位";
        assertThrows(BusinessException.class,() -> SampleService.validateAnnotation(line));
    }

    /** 模拟外层事务仅在提交后发布一次，提交前修改实体不会污染日志。 */
    @Test void auditFreezesFieldsAndWaitsForCommit() {
        var service=service();
        var publisher=mock(AuditEventPublisher.class);
        ReflectionTestUtils.setField(service,"publisher",publisher);
        var doc=new SampleDocument();
        doc.id=91L;
        doc.kind="review";
        doc.status="DRAFT";
        doc.version=4;
        doc.remark="不应出现在审计内容";
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.audit(doc,"revoke","APPROVED");
            doc.status="VOID";
            verifyNoInteractions(publisher);
            var callbacks=TransactionSynchronizationManager.getSynchronizations();
            assertEquals(1,callbacks.size());
            callbacks.getFirst().afterCommit();
            var captured=org.mockito.ArgumentCaptor.forClass(DataChangeAuditEventCommand.class);
            verify(publisher).publish(captured.capture());
            var event=captured.getValue();
            assertEquals(DataChangeLogBusinessTypeEnum.SAMPLE_VALUE,event.businessType());
            assertEquals("撤审样衣评审",event.operation());
            assertEquals(2,event.fields().size());
            assertFalse(event.toString().contains(doc.remark));
            assertTrue(event.toString().contains("DRAFT"));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /** 已发生的归还、占用和派工均不允许被撤审抹掉。 */
    @Test void referencedSourcesCannotReturnToDraft() {
        var service=service();
        ReflectionTestUtils.setField(service,"projects",mock(com.diluxue.diplus.boot.module.business.project.dao.ProjectDao.class));
        ReflectionTestUtils.setField(service,"stock",mock(SampleStockService.class));
        var doc=new SampleDocument();
        doc.id=99L;
        doc.version=3;
        doc.status="APPROVED";
        when(documents.lock(99L)).thenReturn(99L);
        when(documents.selectOne(any())).thenReturn(doc);
        when(documents.repairOwner(99L)).thenReturn(91L);
        when(documents.referenced(99L)).thenReturn(true);
        when(lines.usedInWage(99L)).thenReturn(true);
        when(lines.returned(99L)).thenReturn(List.of(new SampleLine()));
        var input=new SampleUpdateDTO.Transition(99L,3);
        for (var kind:List.of(order,review,progress,capacity,loan)) {
            assertTrue(kind.transitions().contains("revoke"));
            assertThrows(BusinessException.class,() -> service.transition(kind,"revoke",input));
            assertEquals("APPROVED",doc.status);
        }
        verify(documents).repairOwner(99L);
        verify(documents).referenced(99L);
        verify(lines,times(2)).usedInWage(99L);
        verify(lines).returned(99L);
        verify(lines,never()).releaseWork(anyLong());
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
