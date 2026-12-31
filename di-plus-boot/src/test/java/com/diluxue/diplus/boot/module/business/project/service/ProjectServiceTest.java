package com.diluxue.diplus.boot.module.business.project.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.project.dao.ProjectDao;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectQueryDTO;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.Action;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.AwardLine;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.Assignment;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.Contract;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.ContractLine;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO.Deposit;
import java.time.LocalDate;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectLineEntity;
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
        assertTrue(keys.contains("bidProject.specialReason"));
        assertFalse(keys.contains("bidProjectCreate.specialReason"));
        assertFalse(keys.contains("designTask.specialReason"));
        assertTrue(keys.contains("designTask.designerId"));
        assertTrue(keys.contains("designTask.series"));
        assertFalse(keys.contains("designTaskCreate.designerId"));
        assertFalse(keys.contains("bidProject.series"));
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

    /** 草稿可以分批分配，送审时只能全分配或按旧单负责人办理。 */
    @Test
    void allocationsPreserveIdentityAndCompleteness() {
        var first=new ProjectLineEntity();
        first.id=11L;
        var second=new ProjectLineEntity();
        second.id=12L;
        var rows=List.of(first,second);
        assertTrue(allocationUsers(rows,true).isEmpty());
        var assigned=new Assignment(11L," 春夏 ",Long.MAX_VALUE);
        var empty=new Assignment(12L,null,null);
        assignDesigners(rows,List.of(empty,assigned));
        assertEquals("春夏",first.series);
        assertEquals(Long.MAX_VALUE,first.designerId);
        assertEquals(1,allocationUsers(rows,false).size());
        assertThrows(BusinessException.class,()->allocationUsers(rows,true));
        assertThrows(BusinessException.class,()->assignDesigners(rows,List.of(assigned,assigned)));
        assertThrows(BusinessException.class,()->assignDesigners(rows,List.of(assigned,new Assignment(13L,null,null))));
        assertThrows(BusinessException.class,()->assignDesigners(rows,List.of(assigned,new Assignment(12L,"缺人",null))));
        assignDesigners(rows,List.of(assigned,new Assignment(12L,"春夏",9L)));
        assertEquals(2,allocationUsers(rows,true).size());
        assignDesigners(rows,List.of(new Assignment(11L,null,null),empty));
        assertTrue(allocationUsers(rows,true).isEmpty());
        assertNull(first.series);
        assertNull(first.designerId);
    }

    /** 只有投标待审时可特批，状态落定后不得再次放行。 */
    @Test
    void specialApproval() {
        assertEquals(APPROVED,next(bid,PENDING,"special"));
        assertThrows(BusinessException.class,()->next(design,PENDING,"special"));
        assertThrows(BusinessException.class,()->next(bid,DRAFT,"special"));
        assertThrows(BusinessException.class,()->next(bid,APPROVED,"special"));
        assertThrows(BusinessException.class,()->next(bid,ARCHIVED,"special"));
    }

    /** 构造原单 -> 验证驳回保留空结论 -> 对照评审不通过及按标段中标，防止混淆三类意见。 */
    @Test
    void rejectionKeepsDecisionNull() {
        // 同一项目模拟三种动作的意见写入，借原单行识别意外的标段变化。
        var doc = new ProjectEntity();
        // 仅在投标登记时才可修改该行的中标标记。
        var line = new ProjectLineEntity();
        line.id = 11L;
        // 保留稳定行号供投标结果关联。
        doc.lines = List.of(line);
        // 驳回只传意见，不能把缺省结论拆箱或默认为不通过。
        recordOpinion(doc, new Action(1L, 0, " 补充资料 ", null), false, null);
        assertEquals("补充资料", doc.opinion);
        assertNull(doc.passed);
        assertNull(line.awarded);
        // 明确评审不通过应保留 false，不能改变标段结果。
        recordOpinion(doc, new Action(1L, 1, "修改样衣", false), false, null);
        assertEquals(Boolean.FALSE, doc.passed);
        assertNull(line.awarded);
        // 逐标段投标结果同样不传整单结论，须按项目原行汇总。
        recordOpinion(doc, new Action(1L, 2, "中标", null), true, List.of(new AwardLine(line.id, true, null)));
        assertEquals(Boolean.TRUE, doc.passed);
        assertEquals(Boolean.TRUE, line.awarded);
    }

    /** 用行键而非显示顺序匹配，未中标行不可借整单中标送检，历史整单保持兼容。 */
    @Test
    void partialAwardAndInspection() {
        var doc=new ProjectEntity();
        var first=new ProjectLineEntity();
        var last=new ProjectLineEntity();
        first.id=Long.MAX_VALUE;
        last.id=12L;
        doc.lines=List.of(first,last);
        doc.passed=true;
        assertTrue(won(doc,first));
        doc.passed=assignAwards(doc.lines,null,List.of(new AwardLine(last.id,true,null),new AwardLine(first.id,false,"  未入选  ")));
        assertTrue(doc.passed);
        assertEquals("未入选",first.awardOpinion);
        assertNull(last.awardOpinion);
        assertFalse(won(doc,first));
        assertTrue(won(doc,last));
        doc.passed=assignAwards(doc.lines,false,null);
        assertFalse(doc.passed);
        assertNull(first.awardOpinion);
        assertFalse(won(doc,last));
        doc.passed=assignAwards(doc.lines,true,null);
        assertTrue(won(doc,first));
        assertTrue(won(doc,last));
    }

    /** 明细必须完整属于当前项目，禁止套用别单结果、重复行或混合整单结论。 */
    @Test
    void rejectMismatchedAwards() {
        var first=new ProjectLineEntity();
        var last=new ProjectLineEntity();
        first.id=1L;
        last.id=2L;
        var rows=List.of(first,last);
        var win=new AwardLine(1L,true,null);
        var other=new AwardLine(3L,false,null);
        assertThrows(BusinessException.class,()->assignAwards(rows,null,List.of(win)));
        assertThrows(BusinessException.class,()->assignAwards(rows,null,List.of(win,win)));
        assertThrows(BusinessException.class,()->assignAwards(rows,null,List.of(win,other)));
        assertThrows(BusinessException.class,()->assignAwards(rows,true,List.of(win)));
        assertThrows(BusinessException.class,()->assignAwards(rows,null,null));
        assertNull(first.awarded);
        assertNull(last.awarded);
    }

    /** 合同只收中标行，原件数乘成交价逐行四舍五入，不能将落标行替换进去。 */
    @Test
    void contractsOnlyUseWinningLots() {
        var doc=new ProjectEntity();
        doc.passed=true;
        var first=new ProjectLineEntity();
        var last=new ProjectLineEntity();
        first.id=11L;
        first.quantity=3;
        first.styleId=17L;
        first.awarded=true;
        last.id=12L;
        last.awarded=false;
        doc.lines=List.of(first,last);
        assertDoesNotThrow(()->validateClosing(doc));
        doc.closingRequired=true;
        assertThrows(BusinessException.class,()->validateClosing(doc));
        var delivery=LocalDate.of(2027,3,15);
        var invalid=new Contract(1L,7,"HT",delivery,List.of(new ContractLine(12L,BigDecimal.ONE)));
        assertThrows(BusinessException.class,()->setContract(doc,invalid));
        var contract=new Contract(1L,7," HT ",delivery,List.of(new ContractLine(11L,new BigDecimal("3.335"))));
        setContract(doc,contract);
        assertEquals("HT",doc.contractNo);
        assertEquals(new BigDecimal("10.01"),contractTotal(doc));
        assertNull(last.orderPrice);
        assertDoesNotThrow(()->validateClosing(doc));
    }

    /** 未中标时必须退清保证金，冲销后可重新登记，不得超额或重复使用同一凭据。 */
    @Test
    void returnsRespectOpenBalanceAndReversal() {
        var doc=new ProjectEntity();
        doc.passed=false;
        doc.depositAmount=(BigDecimal)parse("depositAmount","50.00");
        var date=LocalDate.of(2026,12,29);
        var first=new Deposit(1L,1,new BigDecimal("10.00"),date,2L);
        appendReturn(doc,first);
        assertThrows(BusinessException.class,()->appendReturn(doc,first));
        assertThrows(BusinessException.class,()->appendReturn(doc,new Deposit(1L,2,new BigDecimal("40.01"),date,3L)));
        assertThrows(BusinessException.class,()->validateClosing(doc));
        appendReturn(doc,new Deposit(1L,2,new BigDecimal("40"),date,3L));
        assertDoesNotThrow(()->validateClosing(doc));
        reverseReturn(doc,1);
        assertThrows(BusinessException.class,()->reverseReturn(doc,1));
        assertThrows(BusinessException.class,()->reverseReturn(doc,3));
        assertThrows(BusinessException.class,()->validateClosing(doc));
        appendReturn(doc,first);
        assertEquals(3,doc.depositReturns.size());
        assertEquals(doc.depositAmount,returned(doc));
        assertThrows(BusinessException.class,()->parse("depositAmount","0.009"));
        assertThrows(BusinessException.class,()->parse("depositAmount","-1"));
        assertThrows(BusinessException.class,()->parse("closingRequired","yes"));
    }

    /** 明细 JSON 回读必须保留精度、长主键和撤销状态。 */
    @Test
    void typedReturnHistory() throws ReflectiveOperationException {
        var handler=new JacksonTypeHandler(List.class,ProjectEntity.class.getField("depositReturns"));
        var events=List.of(new ProjectEntity.DepositReturn(new BigDecimal("1234567890123456.01"),
                "2026-12-29",Long.MAX_VALUE,true));
        assertEquals(events,handler.parse(handler.toJson(events)));
    }

    /** 不传沿用原值，显式清空需允许 MP 写入 NULL。 */
    @Test
    void closingPolicyMayBeCleared() throws ReflectiveOperationException {
        assertEquals(Boolean.TRUE,parse("closingRequired","true"));
        assertEquals(Boolean.FALSE,parse("closingRequired","false"));
        assertNull(parse("closingRequired",null));
        assertEquals(FieldStrategy.ALWAYS,ProjectEntity.class.getField("closingRequired").getAnnotation(TableField.class).updateStrategy());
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

    /** 解析项目来源锁 -> 复核正式款、套装归属和无阶段三类边界。 */
    @Test
    void projectLocksOnlyVisibleIndependentStyles() throws Exception {
        var config = new MybatisConfiguration();
        // 只读取生产映射及其公用款号片段，其他领域语句无需解析。
        for (String xml : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/project/ProjectDao.xml")) {
            try (var stream = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
            }
        }
        var statement = config.getMappedStatement(ProjectDao.class.getName() + ".lockStyles", false);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of());
        var formal = scope.withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        var ids = List.of(9L, 11L);
        var sql = statement.getBoundSql(Map.of("ids", ids, "scope", formal)).getSql();
        assertTrue(sql.contains("p.owner_set_id IS NULL") && sql.contains("p.disabled_flag=0"));
        assertTrue(sql.contains("p.create_by = ?") && sql.contains("p.design_flag = 0"));
        assertTrue(sql.contains("ORDER BY p.id FOR SHARE"));
        // 原本有归属但尚未解析阶段同样拒绝。
        assertTrue(statement.getBoundSql(Map.of("ids", ids, "scope", scope)).getSql().contains("AND 1 = 0"));
    }
}
