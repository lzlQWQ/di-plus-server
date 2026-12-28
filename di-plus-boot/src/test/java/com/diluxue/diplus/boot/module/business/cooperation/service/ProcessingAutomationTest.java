package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO.RawPick;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO.Raw;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static com.diluxue.diplus.boot.module.business.cooperation.service.ProcessingPolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 加工审核按实际配库出单。校验入口、转单、分批、分仓、联动状态及撤销保护。
 * @author DiPlus
 * @since 2026/12/28
 */
class ProcessingAutomationTest {
    private final AutomationService automation = mock(AutomationService.class);
    private final CooperationService service = mock(CooperationService.class);
    private final CooperationReferences refs = mock(CooperationReferences.class);
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    private final CooperationAllocationDao allocations = mock(CooperationAllocationDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProcessingService progress = mock(ProcessingService.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<ProcessingService> provider = mock(ObjectProvider.class);
    private final ProcessingAutomation processor = new ProcessingAutomation(automation, refs, documents, allocations, fields, provider);
    private final CooperationDocument process = new CooperationDocument();
    private final CooperationLine output = new CooperationLine();
    private final CooperationLine bom = new CooperationLine();
    private final RawPick first = new RawPick(12L, 7L, 200L, "1.5");

    /** 默认所有开关关闭 -> 公开当前测试用户可访问的原料和产出。 */
    @BeforeEach
    void setup() {
        process.id = 10L;
        process.status = "APPROVED";
        output.id = 11L;
        output.materialId = 101L;
        output.lineType = "OUTPUT";
        output.quantity = new BigDecimal("1.00");
        output.price = new BigDecimal("11.3");
        output.spec = "深蓝";
        bom.id = 12L;
        bom.materialId = 102L;
        bom.lineType = "BOM";
        bom.quantity = new BigDecimal("4");
        when(automation.get(any())).thenReturn(false);
        when(provider.getObject()).thenReturn(progress);
        when(service.children(process.id)).thenReturn(List.of(output, bom));
        when(service.authorized(any(), anyString())).thenReturn(true);
        when(refs.label(fabricissue, "materialId", bom.materialId)).thenReturn("原料");
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    /** 默认关闭 -> 普通审核无需额外权限 -> 禁止手动夹带下游参数。 */
    @Test
    void disabledDoesNotTouchBusinessOrAcceptPicks() {
        var policies = new ProcessingPolicies().keys();
        assertEquals(7, policies.size());
        assertTrue(policies.stream().allMatch(key -> "false".equals(key.defaultValue())));
        assertEquals(List.of(APPROVE_IN), POST_IN.dependencies());
        assertEquals(List.of(APPROVE_OUT), POST_OUT.dependencies());
        processor.generate(service, material, process, new Transition(process.id, 1));
        assertThrows(BusinessException.class, () -> processor.generate(service, material, process,
                new Transition(process.id, 1, 100L, null)));
        assertThrows(BusinessException.class, () -> processor.generate(service, material, process,
                new Transition(process.id, 1, null, List.of(first))));
        verifyNoInteractions(service, refs, documents, allocations);
    }

    /** 两个领料触发点可以二选一 -> 全关后不能保留审核或过账。 */
    @Test
    void automaticIssueActionsNeedAtLeastOneActiveTrigger() {
        var values = mock(AutomationService.Values.class);
        var policy = new ProcessingPolicies();
        when(values.get(any())).thenReturn(false);
        policy.validate(values);
        when(values.get(APPROVE_OUT)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validate(values));
        when(values.get(POST_OUT)).thenReturn(true);
        when(values.get(ISSUE)).thenReturn(true);
        policy.validate(values);
        when(values.get(ISSUE)).thenReturn(false);
        assertThrows(BusinessException.class, () -> policy.validate(values));
        when(values.get(ISSUE_ON_IN)).thenReturn(true);
        policy.validate(values);
    }

    /** 入库按加工单生成 -> 仅复制产出及有权单价 -> 默认不自动审核。 */
    @Test
    void receiptUsesOriginalOutputOnly() {
        var draft = ProcessingAutomation.receipt(process.id, 5L, List.of(output, bom));
        assertEquals(1, draft.getLines().size());
        var row = draft.getLines().getFirst().getValues();
        assertEquals("11", row.get("sourceLineId"));
        assertEquals("11.3", row.get("price"));
        assertEquals("1.00", row.get("quantity"));
        assertEquals("深蓝", row.get("spec"));
        when(automation.get(RECEIVE)).thenReturn(true);
        when(service.save(eq(fabricin), any(), eq(true), eq(10L))).thenReturn("22");
        processor.generate(service, material, process, new Transition(10L, 1, 5L, null));
        verify(service).require(material, "generate");
        verify(service).require(fabricin, "transfer");
        verify(service).require(fabricin, "add");
        verify(service, never()).transition(any(), anyString(), any());
    }

    /** 仅本次免入库 -> 下游入库审批不触发 -> 不得以此绕过加工审核的直接领料。 */
    @Test
    void exemptionNeedsFieldPermissionAndSkipsOnlyReceiptChain() {
        var skip = new Transition(10L, 1, null, null, true);
        assertThrows(BusinessException.class, () -> processor.generate(service, material, process, skip));
        when(automation.get(RECEIVE)).thenReturn(true);
        when(automation.get(APPROVE_IN)).thenReturn(true);
        when(automation.get(ISSUE_ON_IN)).thenReturn(true);
        when(fields.canEdit(material.resource, "noNeedIn")).thenReturn(false);
        assertThrows(BusinessException.class, () -> processor.generate(service, material, process, skip));
        when(fields.canEdit(material.resource, "noNeedIn")).thenReturn(true);
        processor.generate(service, material, process, skip);
        verify(service, never()).save(any(), any(), anyBoolean(), anyLong());
        when(automation.get(ISSUE)).thenReturn(true);
        assertThrows(BusinessException.class, () -> processor.generate(service, material, process, skip));
        when(service.save(eq(fabricissue), any(), eq(true), eq(10L))).thenReturn("22");
        processor.generate(service, material, process, new Transition(10L, 1, null, List.of(first), true));
        verify(service).save(eq(fabricissue), any(), eq(true), eq(10L));
        verify(service, never()).save(eq(fabricin), any(), anyBoolean(), anyLong());
    }

    /** 缺字段权或不同品类产出 -> 不允许自动入库。 */
    @Test
    void hiddenPriceAndMixedOutputsFailClosed() {
        when(automation.get(RECEIVE)).thenReturn(true);
        when(service.authorized(material, "price")).thenReturn(false);
        assertThrows(BusinessException.class, () -> processor.plan(service, material, process));
        when(service.authorized(material, "price")).thenReturn(true);
        bom.lineType = "OUTPUT";
        when(refs.accessory(bom.materialId)).thenReturn(true);
        assertThrows(BusinessException.class, () -> processor.plan(service, material, process));
    }

    /** 分仓拆批 -> 同仓不同类别分开 -> 合计不能超原料行。 */
    @Test
    void issuesSplitByWarehouseAndCategoryButShareOneLimit() {
        var raws = List.of(new Raw("12", "fabricissue", "102", "棉", null, "2"),
                new Raw("13", "accessoryissue", "103", "扣", "4mm", "3"));
        var second = new RawPick(12L, 8L, 201L, "0.5");
        var third = new RawPick(13L, 7L, 202L, "1");
        var groups = ProcessingAutomation.issues(process.id, raws, List.of(first, second, third));
        assertEquals(2, groups.size());
        assertEquals(2, groups.get(7L).size());
        assertEquals("202", groups.get(7L).get(accessoryissue).getLines().getFirst().getValues().get("stockId"));
        assertEquals("10", groups.get(8L).get(fabricissue).getValues().get("sourceId"));
        assertThrows(BusinessException.class, () -> ProcessingAutomation.issues(process.id, raws, List.of(first, second, second)));
        for (var bad : List.of(new RawPick(12L, 8L, 201L, "0"), new RawPick(11L, 8L, 201L, "1"))) {
            assertThrows(BusinessException.class, () -> ProcessingAutomation.issues(process.id, raws, List.of(bad)));
        }
    }

    /** 预占抵扣 -> 审核生成草稿或自动过账 -> 同时启用两个触发点仍只领一次。 */
    @Test
    void processIssueWinsAndPostingIsSeparate() {
        when(automation.get(ISSUE)).thenReturn(true);
        when(automation.get(ISSUE_ON_IN)).thenReturn(true);
        when(automation.get(APPROVE_OUT)).thenReturn(true);
        var used = new CooperationLine();
        used.id = bom.id;
        used.quantity = new BigDecimal("2.5");
        when(allocations.reserved(process.id, null)).thenReturn(List.of(used));
        var plan = processor.plan(service, material, process);
        assertEquals("1.5", plan.raws().getFirst().quantity());
        assertTrue(plan.approveOut());
        assertFalse(plan.postOut());
        assertFalse(plan.rawFromIn());
        assertTrue(processor.plan(service, fabricin, process).raws().isEmpty());
        when(automation.get(POST_OUT)).thenReturn(true);
        when(service.save(eq(fabricissue), any(), eq(true), eq(10L))).thenReturn("22");
        var issue = new CooperationDocument();
        issue.version = 3;
        when(service.read(fabricissue, 22L, false, false)).thenReturn(issue);
        processor.generate(service, material, process, new Transition(10L, 1, null, List.of(first)));
        var order = inOrder(service);
        order.verify(service).transition(fabricissue, "approve", new Transition(22L, 3));
        order.verify(service).transition(fabricissue, "post", new Transition(22L, 3));
    }

    /** 另一部门占量不可见 -> 即使已经占满也不能以空列表推断占量。 */
    @Test
    void hiddenOccupancyBlocksBothPreviewAndGeneration() {
        when(automation.get(ISSUE_ON_IN)).thenReturn(true);
        var receipt = new CooperationDocument();
        receipt.id = 22L;
        receipt.sourceId = process.id;
        when(service.read(material, process.id, false, false)).thenReturn(process);
        when(allocations.reserved(process.id, null)).thenReturn(List.of(bom));
        doThrow(BusinessException.class).when(progress).requireReservationAccess(fabricissue, java.util.Set.of(bom.id));
        assertThrows(BusinessException.class, () -> processor.plan(service, fabricin, receipt));
        assertThrows(BusinessException.class, () -> processor.generate(service, fabricin, receipt,
                new Transition(22L, 1, null, List.of(first))));
        verify(service, never()).save(any(), any(), anyBoolean(), anyLong());
    }

    /** 入库审核触发 -> 原料归属加工单 -> 反向绑定入库触发键。 */
    @Test
    void issueFromReceiptUsesProcessingSourceAndReceiptTrigger() {
        when(automation.get(ISSUE_ON_IN)).thenReturn(true);
        var receipt = new CooperationDocument();
        receipt.id = 22L;
        receipt.sourceId = process.id;
        when(service.read(material, process.id, false, false)).thenReturn(process);
        when(service.save(eq(fabricissue), any(), eq(true), eq(22L))).thenReturn("33");
        processor.generate(service, fabricin, receipt, new Transition(22L, 1, null, List.of(first)));
        verify(service).require(fabricin, "generate");
        verify(service).save(eq(fabricissue), argThat(input -> "10".equals(input.getValues().get("sourceId"))), eq(true), eq(22L));
    }

    /** 自动入库后联动领料 -> 配库参数只向下传递一次 -> 子单错误不吞掉。 */
    @Test
    void failureOfNestedApprovalIsPropagated() {
        when(automation.get(RECEIVE)).thenReturn(true);
        when(automation.get(APPROVE_IN)).thenReturn(true);
        when(automation.get(ISSUE_ON_IN)).thenReturn(true);
        when(service.save(eq(fabricin), any(), eq(true), eq(10L))).thenReturn("22");
        var receipt = new CooperationDocument();
        receipt.version = 2;
        when(service.read(fabricin, 22L, false, false)).thenReturn(receipt);
        var args = new Transition(22L, 2, null, List.of(first));
        when(service.transition(fabricin, "approve", args)).thenThrow(new IllegalStateException("库存不足"));
        assertThrows(IllegalStateException.class, () -> processor.generate(service, material, process,
                new Transition(10L, 1, 9L, List.of(first))));
        verify(service, never()).save(eq(fabricissue), any(CooperationUpdateDTO.class), anyBoolean(), anyLong());
        verify(service, never()).transition(any(), eq("post"), any());
    }

    /** 入库触发领料 -> 校验实际类别、范围和原仓 -> 停用策略后仍允许有权用户释放。 */
    @Test
    void issueChecksOriginalReceiptAccessEvenAfterCreation() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), CooperationDocument.class);
        var issue = new CooperationDocument();
        issue.autoTriggerId = 22L;
        issue.sourceId = process.id;
        var receipt = new CooperationDocument();
        receipt.sourceId = process.id;
        receipt.warehouseId = 79L;
        receipt.status = "APPROVED";
        var origin = Wrappers.lambdaQuery(CooperationDocument.class);
        when(service.criteria(accessoryin)).thenReturn(origin);
        when(service.scoped(accessoryin, origin, false)).thenReturn(origin);
        when(service.authorized(fabricin, "sourceId")).thenReturn(false);
        when(service.authorized(accessoryin, "sourceId")).thenReturn(false);
        for (var action : List.of("update", "export", "approve", "post", "unapprove", "reverse", "void")) {
            assertThrows(BusinessException.class, () -> processor.verifyTrigger(service, fabricissue, issue, action));
        }
        when(service.authorized(accessoryin, "sourceId")).thenReturn(true);
        assertThrows(BusinessException.class, () -> processor.verifyTrigger(service, fabricissue, issue, "post"));
        when(documents.exists(origin)).thenReturn(true);
        when(service.read(accessoryin, 22L, true, false)).thenReturn(receipt);
        processor.verifyTrigger(service, fabricissue, issue, "post");
        verify(service).warehouse(receipt.warehouseId);
        receipt.sourceId = 99L;
        assertThrows(BusinessException.class, () -> processor.verifyTrigger(service, fabricissue, issue, "void"));
        receipt.sourceId = process.id;
        receipt.status = "VOID";
        assertThrows(BusinessException.class, () -> processor.verifyTrigger(service, fabricissue, issue, "post"));
        processor.verifyTrigger(service, fabricissue, issue, "void");
        verify(service, never()).require(any(), eq("add"));
        verifyNoInteractions(automation);
    }

    /** 历史单据保留 -> 关停后仍保护 -> 允许原处理链时先冲销再作废。 */
    @Test
    void releaseGuardsHistoricalLinksIndependentlyOfConfiguration() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), CooperationDocument.class);
        var child = new CooperationDocument();
        child.id = 33L;
        child.autoTriggerId = process.id;
        child.kind = "fabricissue";
        child.status = "POSTED";
        child.version = 5;
        when(documents.selectList(any())).thenReturn(List.of(child));
        when(service.read(eq(fabricissue), eq(33L), anyBoolean(), eq(false))).thenReturn(child);
        assertThrows(BusinessException.class, () -> processor.beforeRelease(service, fabricissue, child, "delete"));
        assertThrows(BusinessException.class, () -> processor.beforeRelease(service, material, process, "delete"));
        assertThrows(BusinessException.class, () -> processor.beforeRelease(service, material, process, "void"));
        when(automation.get(ISSUE)).thenReturn(true);
        assertThrows(BusinessException.class, () -> processor.beforeRelease(service, material, process, "void"));
        when(automation.get(POST_OUT)).thenReturn(true);
        processor.beforeRelease(service, material, process, "void");
        var order = inOrder(service);
        order.verify(service).transition(eq(fabricissue), eq("reverse"), any());
        order.verify(service).transition(eq(fabricissue), eq("void"), any());
    }
}
