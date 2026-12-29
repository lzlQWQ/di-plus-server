package com.diluxue.diplus.boot.module.business.project.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.project.dao.ProjectDao;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectQueryDTO;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectExcelVO;
import com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static com.diluxue.diplus.boot.module.business.project.service.ProjectKind.*;
import static com.diluxue.diplus.boot.module.business.project.service.ProjectKind.Stage.*;
import static com.diluxue.diplus.boot.module.business.project.service.ProjectService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 复核两条独立流转路径、重放、撤回与下游占用。 */
class ProjectServiceTest {
    /** 两个导出模型都只包含列表允许的固定查询列，禁止意见、附件地址或人员主键混入。 */
    @Test
    void fixedColumnsMatchListHeaders() {
        var allowed=ProjectQueryDTO.class.getAnnotation(PageParam.Headers.class).value();
        for (var model:List.of(ProjectExcelVO.Design.class,ProjectExcelVO.Bid.class)) {
            var keys=Arrays.stream(model.getDeclaredFields()).filter(f -> f.isAnnotationPresent(FieldProperty.class))
                    .map(java.lang.reflect.Field::getName).sorted().toList();
            assertEquals(Arrays.stream(allowed).sorted().toList(),keys);
        }
    }

    /** 已隐藏、停用、详情和行字段不得导出，缺值不改变行序，不泄漏不可见人员键。 */
    @Test
    void dynamicColumnsRespectLayoutAndAuthorizedLabels() {
        var visible=List.of(
                new Visible(new Field("note","说明",Kind.TEXT,null,"main",true,true,true,false,true),false,false,List.of()),
                new Visible(new Field("staff","人员",Kind.USER,null,"main",false,true,true,false,true),false,false,
                        List.of(new Choice("1","可见员工","A"))),
                new Visible(new Field("dict","类别",Kind.SINGLE,"d","main",true,true,true,false,true),false,false,
                        List.of(new Choice("3","衬衣","S"))),
                new Visible(new Field("hide","隐藏",Kind.TEXT,null,"main",true,true,true,false,true),false,false,List.of()),
                new Visible(new Field("detail","行",Kind.TEXT,null,"rows.lines",true,true,true,false,true),false,false,List.of()),
                new Visible(new Field("off","停用",Kind.TEXT,null,"main",true,true,false,false,true),false,false,List.of()),
                new Visible(new Field("form","表单",Kind.TEXT,null,"main",true,false,true,false,true),false,false,List.of()));
        var schema=new Schema(1,visible,List.of(),new Appearance(List.of(),List.of("hide"),List.of(),List.of(),List.of(),List.of()));
        var first=new ProjectEntity();
        first.extensions=Map.of("note",List.of("#原文"),"staff",List.of("1"),"dict",List.of("3"),"hide",List.of("敏感信息"));
        var last=new ProjectEntity();
        last.extensions=Map.of("staff",List.of("999"));
        var columns=reportColumns(schema,List.of(first,new ProjectEntity(),last));
        assertEquals(3,columns.size());
        assertEquals("说明 [note]",columns.getFirst().title());
        assertEquals(List.of("#原文","",""),columns.getFirst().values());
        assertEquals(List.of("可见员工","","不可见"),columns.get(1).values());
        assertEquals(List.of("衬衣 [S]","",""),columns.getLast().values());
    }

    /** 实际构建权限目录，两个新增资源不可出现只读状态和金额。 */
    @Test
    void registerFieldsAndExcelMappings() {
        var access=new FieldAccess(ProjectVO.Design.class,ProjectVO.DesignCreate.class,ProjectVO.Bid.class,
                ProjectVO.BidCreate.class,ProjectExcelVO.Design.class,ProjectExcelVO.Bid.class);
        var keys=access.catalog().stream().map(d -> d.resourceCode()+"."+d.fieldCode()).toList();
        assertTrue(keys.contains("designTaskCreate.color"));
        assertTrue(keys.contains("bidProjectCreate.materialId"));
        assertTrue(keys.contains("bidProject.amount"));
        assertFalse(keys.contains("bidProjectCreate.amount"));
        assertFalse(keys.contains("designTaskCreate.status"));
        assertFalse(keys.contains("designTask.price"));
    }

    /** 打样及评审必须按顺序，撤销亦按逆序。 */
    @Test
    void designReview() {
        assertEquals(PENDING,next(design,DRAFT,"submit"));
        assertEquals(APPROVED,next(design,PENDING,"approve"));
        assertEquals(APPROVED,next(design,APPROVED,"item"));
        assertEquals(TRANSFERRED,next(design,APPROVED,"transfer"));
        assertEquals(FINISHED,next(design,TRANSFERRED,"finish"));
        assertEquals(REVIEWED,next(design,FINISHED,"review"));
        assertEquals(FINISHED,next(design,REVIEWED,"revoke"));
        assertEquals(TRANSFERRED,next(design,FINISHED,"revoke"));
        assertEquals(APPROVED,next(design,TRANSFERRED,"reverse"));
        assertEquals(DRAFT,next(design,APPROVED,"revoke"));
    }

    /** 只有登记结果后才能归档，撤销归档仍保留中标结论。 */
    @Test
    void bidArchive() {
        assertEquals(SUBMITTED,next(bid,TRANSFERRED,"confirm"));
        assertEquals(AWARDED,next(bid,SUBMITTED,"award"));
        assertEquals(ARCHIVED,next(bid,AWARDED,"archive"));
        assertEquals(AWARDED,next(bid,ARCHIVED,"unarchive"));
        assertEquals(SUBMITTED,next(bid,AWARDED,"revoke"));
        assertEquals(TRANSFERRED,next(bid,SUBMITTED,"revoke"));
        assertEquals(APPROVED,next(bid,TRANSFERRED,"reverse"));
        assertThrows(BusinessException.class,()->next(bid,ARCHIVED,"revoke"));
    }

    /** 拦截越级、串单及重放。 */
    @Test
    void preventReplay() {
        for (var kind:ProjectKind.values()) {
            assertThrows(BusinessException.class,()->next(kind,TRANSFERRED,"transfer"));
            assertThrows(BusinessException.class,()->next(kind,DRAFT,"approve"));
            assertThrows(BusinessException.class,()->next(kind,APPROVED,"reverse"));
            for (var action:java.util.List.of("submit","cancel","revoke","transfer","archive","unarchive","confirm","approve")) {
                assertThrows(BusinessException.class,()->next(kind,CANCELLED,action));
            }
        }
        assertThrows(BusinessException.class,()->next(design,TRANSFERRED,"confirm"));
        assertThrows(BusinessException.class,()->next(bid,TRANSFERRED,"finish"));
        assertThrows(BusinessException.class,()->next(bid,FINISHED,"review"));
        assertThrows(BusinessException.class,()->next(design,AWARDED,"archive"));
        assertEquals(CANCELLED,next(design,DRAFT,"cancel"));
        assertEquals(DRAFT,next(bid,PENDING,"reject"));
        assertEquals(DRAFT,next(design,PENDING,"withdraw"));
    }

    /** 金额和数量按十进制完整精度处理，主键不经浮点。 */
    @Test
    void exactNumbers() {
        assertEquals(9223372036854775806L,parse("styleId","9223372036854775806"));
        assertEquals(new BigDecimal("0.000001"),parse("price","0.000001"));
        assertEquals(BigDecimal.ZERO,parse("price","0"));
        assertNull(parse("remark","  "));
        assertThrows(BusinessException.class,()->parse("quantity","1.2"));
        assertThrows(BusinessException.class,()->parse("quantity","0"));
        assertThrows(BusinessException.class,()->parse("bidPrice","-1"));
        assertThrows(BusinessException.class,()->parse("price","0.0000001"));
        assertThrows(BusinessException.class,()->parse("dueDate","2027-02-29"));
        assertThrows(BusinessException.class,()->parse("materialId","0"));
    }

    /** 核对两组登记，避免权限和业务编号混用。 */
    @Test
    void distinctResources() {
        assertEquals(1087,design.audit);
        assertEquals(1187,bid.audit);
        assertNotEquals(design.number,bid.number);
        assertFalse(design.columns.contains("price"));
        assertFalse(bid.columns.contains("targetId"));
        assertFalse(design.headers.contains("status"));
        assertFalse(bid.headers.contains("number"));
    }

    /** 目标单据反查冲突即拒绝，不返回项目资料。 */
    @Test
    void occupiedTarget() {
        var dao=mock(ProjectDao.class,CALLS_REAL_METHODS);
        when(dao.conflicts(10L,2L,3L,"void")).thenReturn(1);
        assertThrows(BusinessException.class,()->dao.checkTarget(10L,2L,3L,"void"));
        assertDoesNotThrow(()->dao.checkTarget(11L,2L,3L,"void"));
    }
}
