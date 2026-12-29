package com.diluxue.diplus.boot.module.business.srm.bid.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.srm.bid.dao.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.*;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingAddDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.Answer;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.boot.module.business.srm.bid.controller.admin.SrmBidController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import java.nio.charset.StandardCharsets;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 评审稿第十二章及 T09 的定价、版本、审批与权限测试。
 * @author DiPlus
 * @since 2026/12/29
 */
class SrmBidServiceTest {
    /** 仅有截止日期拒绝推断到期状态 -> 已有字段权但公司关闭时返回可操作的筛选提示。 */
    @Test
    void urgentFilterRequiresFlagAndDoesNotMisreportDisabledReminder() {
        // 不触发真实查询，直接验证分页前置边界。
        var fields = mock(FieldAccess.class);
        var bids = mock(SrmBidDao.class);
        var rules = mock(SrmRuleService.class);
        var service = new SrmBidService(bids, null, null, null, null, fields, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, rules, null);
        // 可见日期不自动赋予到期标记权限。
        var input = new SrmBidQueryDTO();
        input.setUrgent(true);
        when(fields.canView("srmBid", "deadline")).thenReturn(true);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.queryPage(input)).getErrorCode());
        // 公司开关关闭时只需清除筛选，不能误导业务去申请权限。
        when(fields.canView("srmBid", "urgent")).thenReturn(true);
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class,
                () -> service.queryPage(input)).getErrorCode());
        verifyNoInteractions(bids);
    }

    /** 启用询价 -> 无范围或仅授权其他部门时，建单在查询来源及写入前返回无权。 */
    @Test
    void creationRejectsUnassignedDepartment() {
        // 保留真实建单入口，模拟开关、记录范围和写入边界。
        var resolver = mock(DataScopeResolver.class);
        var rules = mock(SrmRuleService.class);
        var bids = mock(SrmBidDao.class);
        var fields = mock(FieldAccess.class);
        // 启用询价使请求确实执行建档范围检查。
        when(rules.enabled("BID")).thenReturn(true);
        var service = new SrmBidService(bids, null, null, null, null, fields, null, resolver, null, null, null, null,
                null, null, null, null, null, null, null, null, rules, null);
        // 当前申请人归属部门 8，授权部门 9 不含本人。
        var actor = mock(RequestUser.class);
        when(actor.getDepartmentId()).thenReturn(8L);
        RequestUtil.setRequestUser(actor);
        try {
            // 区分记录范围拒绝与后续字段或业务校验。
            when(resolver.resolve(DataScopeTypeEnum.SRM_BID)).thenReturn(
                    new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()),
                    new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 7L, List.of(9L)));
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> service.create(new SrmBidAddDTO())).getErrorCode());
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> service.create(new SrmBidAddDTO())).getErrorCode());
            // 未进入业务校验和写入。
            verifyNoInteractions(fields, bids);
        } finally {
            // 不让模拟身份跨用例生效。
            RequestUtil.remove();
        }
    }

    /** 审批任务只能用于审批 -> 联动转价必须同时满足原始询价记录范围。 */
    @Test
    @SuppressWarnings("unchecked")
    void combinedApprovalNeedsOrdinaryScopeBeforeTransfer() {
        // 只授权本人任务，普通记录范围无权，模拟条件更新返回零行。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "bid-scope");
        mapper.setCurrentNamespace("bid-scope");
        if (TableInfoHelper.getTableInfo(SrmBidEntity.class) == null) TableInfoHelper.initTableInfo(mapper, SrmBidEntity.class);
        var scopes = mock(DataScopeOperations.class);
        var fields = mock(FieldAccess.class);
        var bids = mock(SrmBidDao.class);
        var rules = mock(SrmRuleService.class);
        var pricing = mock(MaterialPricingService.class);
        var service = new SrmBidService(bids, null, null, null, null, fields, scopes, null, null, null, null, null,
                null, null, null, null, pricing, null, null, null, rules, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(rules.enabled("BID")).thenReturn(true);
        var decision = new SrmBidDecisionDTO();
        decision.setId(3L);
        decision.setVersion(1);
        decision.setApproved(true);
        decision.setTransfer(new SrmBidTransferDTO());
        assertThrows(BusinessException.class, () -> service.decideRequest(decision));
        verify(scopes).update(any(LambdaUpdateWrapper.class), eq(DataScopeTypeEnum.SRM_BID), any());
        verifyNoInteractions(pricing);
    }

    /** 模拟两个相同的旧版本请求 -> 首次写入，第二次影响零行，不会再触发目标单据。 */
    @Test
    void transferClaimsVersionOnceAndPreservesUnitPrice() throws Exception {
        // 独立转价必须只调用一次目标服务。
        transferScenario(false);
    }

    /** 真实审批请求裁剪 -> 换标审批联动转价 -> 明确不含税时回滚，匹配原报价时才生成草稿。 */
    @Test
    void nestedTransferKeepsFalseTaxAndRollsBackApproval() throws Exception {
        // 覆盖 DTO 已有 transfer，但实际服务没有消费该属性的构建时序问题。
        transferScenario(true);
    }

    /** 通过字段裁剪和真实 Jackson 绑定 -> 验证显式 false 与数量 0 均不被移除。 */
    private SrmBidDecisionDTO decisionInput() throws Exception {
        var json = """
                {"id":"1","version":7,"requestId":"9","approved":true,
                 "transfer":{"id":"1","version":7,"lineId":"2","confirmed":true,"materialId":"7",
                 "spec":"S","minQty":"0","validFrom":"2026-12-29","validTo":"2027-01-28","taxIncluded":false}}
                """;
        var controller = SrmBidController.class.getMethod("updateRequestDecision", SrmBidDecisionDTO.class);
        var parameter = new MethodParameter(controller, 0);
        var mapper = new ObjectMapper().findAndRegisterModules();
        var advice = new FieldRequestAdvice(bidFields(), mapper);
        var body = new MockHttpInputMessage(json.getBytes(StandardCharsets.UTF_8));
        var converter = MappingJackson2HttpMessageConverter.class;
        assertTrue(advice.supports(parameter, SrmBidDecisionDTO.class, converter));
        var filtered = advice.beforeBodyRead(body, parameter, SrmBidDecisionDTO.class, converter);
        var input = mapper.readValue(filtered.getBody(), SrmBidDecisionDTO.class);
        advice.afterBodyRead(input, filtered, parameter, SrmBidDecisionDTO.class, converter);
        assertNotNull(input.getTransfer());
        assertEquals(false, input.getTransfer().getTaxIncluded());
        assertEquals(BigDecimal.ZERO, input.getTransfer().getMinQty());
        return input;
    }

    /** 按真实转价或审批联动入口 -> 模拟数据库边界 -> 核验访问、单价和目标草稿次数。 */
    @SuppressWarnings("unchecked")
    private void transferScenario(boolean nested) throws Exception {
        // 单测初始化本聚合的 MP 列引用，不建立数据库连接。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "bid-unit");
        mapper.setCurrentNamespace("bid-unit");
        for (var type : List.of(SrmBidEntity.class, SrmBidLineEntity.class, SrmBidEventEntity.class,
                SrmBidQuoteEntity.class, SrmBidAssignmentEntity.class, MaterialItemEntity.class, PartnerArchiveEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(mapper, type);
        }
        // 单独模拟持久化边界，审批版本、权限和转价逻辑使用真实服务。
        var bids = mock(SrmBidDao.class);
        var lines = mock(SrmBidLineDao.class);
        var events = mock(SrmBidEventDao.class);
        var quotes = mock(SrmBidQuoteDao.class);
        var fields = mock(FieldAccess.class);
        var scopes = mock(DataScopeOperations.class);
        var rules = mock(SrmRuleService.class);
        var partners = mock(PartnerArchiveDao.class);
        var materials = mock(MaterialItemDao.class);
        var pricing = mock(MaterialPricingService.class);
        var selection = mock(SrmSelectionService.class);
        var allocations = mock(SrmBidAssignmentDao.class);
        var service = new SrmBidService(bids, lines, allocations, quotes, events, fields, scopes, null, null, null, null,
                null, null, null, partners, null, pricing, materials, null, null, rules, selection);
        // 已核准报价归属与供货关系均匹配。
        var line = new SrmBidLineEntity();
        line.setId(2L);
        line.setBidId(1L);
        line.setStatus("AWARDED");
        line.setCategoryId(3L);
        line.setAwardId(4L);
        var quote = new SrmBidQuoteEntity();
        quote.setId(4L);
        quote.setLineId(2L);
        quote.setArchiveId(5L);
        quote.setPrice(new BigDecimal("2.00"));
        quote.setTaxIncluded(true);
        quote.setUnitName("件");
        quote.setCurrencyId(6L);
        quote.setMoldFee(new BigDecimal("500"));
        var supplier = new PartnerArchiveEntity();
        supplier.setId(5L);
        supplier.setArchiveType(1);
        supplier.setName("甲");
        var material = new MaterialItemEntity();
        material.setId(7L);
        material.setAccessoryFlag(true);
        material.setCategoryId(8L);
        var approved = new SrmBidEventEntity();
        approved.setRequestId(9L);
        var request = new SrmBidEventEntity();
        request.setConfirmed(true);
        request.setLineId(2L);
        request.setQuoteId(4L);
        request.setReason("交样日期满足");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(rules.enabled("BID")).thenReturn(true);
        when(bids.update(any(SrmBidEntity.class), any())).thenReturn(1, 0);
        when(lines.selectOne(any())).thenReturn(line);
        when(lines.update(any(SrmBidLineEntity.class), any())).thenReturn(1);
        when(quotes.selectOne(any())).thenReturn(quote);
        when(events.selectOne(any(), eq(false))).thenReturn(approved);
        when(events.selectById(9L)).thenReturn(request);
        when(events.insert(any(SrmBidEventEntity.class))).thenReturn(1);
        when(partners.selectList(any())).thenReturn(List.of(supplier));
        when(materials.selectOne(any())).thenReturn(material);
        when(materials.exists(nullable(Wrapper.class))).thenReturn(true);
        when(bids.mappings(3L, 8L)).thenReturn(1);
        when(pricing.create(any())).thenReturn(10L);
        // 调用方不能在转价请求中指定另一供方或覆盖报价单价。
        var input = new SrmBidTransferDTO();
        input.setId(1L);
        input.setLineId(2L);
        input.setVersion(7);
        input.setConfirmed(true);
        input.setMaterialId(7L);
        input.setSpec("S");
        input.setMinQty(BigDecimal.ZERO);
        input.setValidFrom(DateUtil.today());
        input.setValidTo(DateUtil.today().plusDays(30));
        input.setTaxIncluded(true);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getUserId()).thenReturn(11L);
        RequestUtil.setRequestUser(actor);
        try {
            if (nested) {
                // 两次尝试均从待审换标开始，模拟第一次事务回滚后数据库未发生变化。
                var decision = decisionInput();
                when(rules.enabled("BID_DRAFT")).thenReturn(true);
                when(bids.update(any(SrmBidEntity.class), any())).thenReturn(1);
                Answer<SrmBidLineEntity> pendingRow = call -> {
                    var pending = new SrmBidLineEntity();
                    pending.setId(2L);
                    pending.setBidId(1L);
                    pending.setCategoryId(3L);
                    pending.setStatus("PENDING");
                    pending.setPendingId(9L);
                    pending.setApproverId(11L);
                    pending.setAwardId(12L);
                    pending.setQuantity(BigDecimal.TEN);
                    pending.setUnitName("件");
                    return pending;
                };
                when(lines.selectOne(any())).thenAnswer(pendingRow).thenReturn(line).thenAnswer(pendingRow).thenReturn(line);
                request.setId(9L);
                request.setAction("CHANGE");
                request.setApplicantId(12L);
                request.setApproverId(11L);
                when(events.selectOne(any())).thenReturn(request);
                var assignment = new SrmBidAssignmentEntity();
                assignment.setArchiveId(5L);
                assignment.setId(15L);
                assignment.setWithdrawn(false);
                when(allocations.selectList(any())).thenReturn(List.of(assignment));
                quote.setAssignmentId(15L);
                quote.setQuantity(BigDecimal.TEN);
                quote.setRoundNo(1);
                quote.setAllocated(true);
                quote.setTotal(new BigDecimal("520"));
                when(quotes.selectList(any())).thenReturn(List.of(quote));
                // 通过 Spring 事务通知观察回滚，拒绝只返回成功和漏掉后半段的情况。
                var tx = mock(PlatformTransactionManager.class);
                var bad = mock(TransactionStatus.class);
                var good = mock(TransactionStatus.class);
                when(tx.getTransaction(any())).thenReturn(bad, good);
                var advice = new TransactionInterceptor();
                advice.setTransactionManager(tx);
                advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
                var proxy = new ProxyFactory(service);
                proxy.addAdvice(advice);
                var approvedService = (SrmBidService) proxy.getProxy();
                var error = assertThrows(BusinessException.class, () -> approvedService.decideRequest(decision));
                assertTrue(error.getMessage().contains("含税口径"), error.getMessage());
                verify(tx).rollback(bad);
                verifyNoInteractions(pricing);
                // 匹配税口径的同一申请才允许审批与转价一起提交。
                decision.getTransfer().setTaxIncluded(true);
                approvedService.decideRequest(decision);
                verify(tx).commit(good);
                verify(events).insert(argThat((SrmBidEventEntity e) -> "TRANSFER".equals(e.getAction())
                        && Long.valueOf(10L).equals(e.getPricingId())));
            } else {
                assertEquals(10L, service.createTransfer(input));
                assertThrows(BusinessException.class, () -> service.createTransfer(input));
            }
            var sent = ArgumentCaptor.forClass(MaterialPricingAddDTO.class);
            verify(pricing, times(1)).create(sent.capture());
            assertEquals(5L, sent.getValue().getSupplierId());
            assertEquals(new BigDecimal("2.00"), sent.getValue().getPrice());
            assertEquals("件", sent.getValue().getUnitName());
            verify(selection, times(nested ? 4 : 1)).bid(3L, 5L, true, "交样日期满足");
            verifyNoMoreInteractions(pricing);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 初始化独立字段目录 -> 排查未定义、只读与新增权限冲突。 */
    @Test
    void registersBidFields() {
        assertNotNull(bidFields());
    }

    /** 复用实际的询价字段清单 -> 供权限目录与请求绑定共同验证。 */
    private FieldAccess bidFields() {
        return new FieldAccess(SrmBidVO.class, SrmBidVO.Create.class, SrmBidQuoteVO.class,
                SrmBidLineVO.class, SrmBidAssignmentVO.class, SrmBidEventVO.class, SrmBidAddDTO.class,
                SrmBidAssignmentAddDTO.class, SrmBidLineAddDTO.class, SrmBidQuoteAddDTO.class, SrmBidClosureDTO.class,
                SrmBidDecisionDTO.class, SrmBidRequestDTO.class, SrmBidReopenDTO.class, SrmBidWithdrawalDTO.class);
    }

    /** 构造同一需求 -> 同币同税 1000 件。 */
    private SrmBidLineVO demand() {
        var line = new SrmBidLineVO();
        line.setUnitName("件");
        line.setQuantity(new BigDecimal("1000"));
        return line;
    }

    /** 按同币种和需求数量构造有效报价 -> 用单独分配键追溯。 */
    private SrmBidQuoteVO quote(long id, String total) {
        var q = new SrmBidQuoteVO();
        q.setId(id);
        q.setArchiveId(id);
        q.setAssignmentId(id);
        q.setRoundNo(1);
        q.setCurrent(true);
        q.setTotal(new BigDecimal(total));
        q.setCurrencyId(1L);
        q.setTaxIncluded(true);
        q.setMoldFee(BigDecimal.ZERO);
        q.setAllocated(true);
        q.setQuantity(demand().getQuantity());
        q.setUnitName(demand().getUnitName());
        return q;
    }

    /** 甲单价两元加五百开模费 -> 乙总价最低 -> 选甲必须说明。 */
    @Test
    void choosesTotalInsteadOfUnitPrice() {
        var line = demand();
        var input = new SrmBidQuoteAddDTO();
        input.setPrice(new BigDecimal("2"));
        input.setMoldFee(new BigDecimal("500"));
        input.setAllocated(true);
        input.setTaxIncluded(true);
        input.setTaxFee(new BigDecimal("50"));
        input.setQuantity(line.getQuantity());
        var first = quote(1L, "2500");
        first.setMoldFee(input.getMoldFee());
        assertEquals(first.getTotal(), SrmBidService.total(input));
        var second = quote(2L, "2300");
        SrmBidService.compare(line, List.of(first, second));
        assertEquals(2L, line.getLowestQuoteId());
        assertEquals(new BigDecimal("200"), first.getDelta());
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(first, false, " "));
        assertDoesNotThrow(() -> SrmBidService.reasonRequired(first, false, "交样日期满足需求"));
        assertDoesNotThrow(() -> SrmBidService.reasonRequired(second, false, null));
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(second, true, null));
        input.setAllocated(false);
        input.setTaxIncluded(false);
        assertEquals(new BigDecimal("2050"), SrmBidService.total(input));
    }

    /** 第一份报价免开模费 -> 另两份开模分摊口径不同，不可混为同组。 */
    @Test
    void freeMoldDoesNotMaskAllocationDifference() {
        var free = quote(1L, "2300");
        var billed = quote(2L, "2500");
        billed.setMoldFee(new BigDecimal("500"));
        var deferred = quote(3L, "2000");
        deferred.setMoldFee(new BigDecimal("500"));
        deferred.setAllocated(false);
        var line = demand();
        SrmBidService.compare(line, List.of(free, billed, deferred));
        assertEquals(1L, line.getLowestQuoteId());
        assertEquals("开模费分摊不同", deferred.getDifference());
        assertNull(deferred.getDelta());
    }

    /** 数量、单位、税、币不同 -> 不参加最低总价。 */
    @Test
    void marksUnmatchedPrices() {
        var line = demand();
        var other = quote(2L, "1");
        other.setQuantity(BigDecimal.TEN);
        other.setUnitName("包");
        other.setCurrencyId(7L);
        other.setTaxIncluded(false);
        SrmBidService.compare(line, List.of(quote(1L, "2300"), other));
        assertEquals(1L, line.getLowestQuoteId());
        assertNull(other.getDelta());
        assertEquals("单位、数量、币种、含税口径不同", other.getDifference());
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(other, false, null));
    }

    /** 新轮已报 -> 取新版本 -> 新轮撤回仍能追溯旧有效报价。 */
    @Test
    void restoresPriorVersionWhenLatestWithdrawn() {
        var old = quote(1L, "2500");
        var newer = quote(2L, "2400");
        newer.setRoundNo(2);
        newer.setArchiveId(old.getArchiveId());
        var prices = List.of(old, newer);
        SrmBidService.latest(prices, Set.of());
        assertFalse(old.getCurrent());
        assertTrue(newer.getCurrent());
        SrmBidService.latest(prices, Set.of(2L));
        assertTrue(old.getCurrent());
        assertFalse(newer.getCurrent());
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(newer, false, "旧价"));
    }

    /** 空报价 -> 不能定标。 */
    @Test
    void cannotAwardEmptyLine() {
        var line = demand();
        SrmBidService.compare(line, List.of());
        assertNull(line.getLowestQuoteId());
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(null, false, "无报价"));
    }

    /** 换标退回 -> 原中标与负责人原样保留，审批通过才更新。 */
    @Test
    void rejectedChangeKeepsOriginalWinner() {
        var row = new SrmBidLineEntity();
        row.setAwardId(20L);
        row.setApproverId(3L);
        row.setPendingId(51L);
        var request = new SrmBidEventEntity();
        request.setAction("CHANGE");
        request.setPreviousStatus("AWARDED");
        request.setQuoteId(21L);
        assertEquals(SrmBidEnum.AWARDED, SrmBidService.decide(row, request, false));
        assertNull(row.getPendingId());
        assertEquals(20L, row.getAwardId());
        assertEquals(3L, row.getApproverId());
        assertEquals(SrmBidEnum.AWARDED, SrmBidService.decide(row, request, true));
        assertEquals(21L, row.getAwardId());
    }

    /** 重报退回保持原轮次，审批通过后开放新轮，截止后禁止代录。 */
    @Test
    void onlyApprovedReopeningMovesRound() {
        var row = new SrmBidLineEntity();
        row.setStatus("QUOTED");
        row.setRoundNo(1);
        row.setDeadline(DateUtil.now().minusHours(1));
        assertThrows(BusinessException.class, () -> SrmBidService.available(row, true));
        var request = new SrmBidEventEntity();
        request.setPreviousStatus("QUOTED");
        request.setAction("REOPEN");
        request.setDeadline(DateUtil.now().plusDays(1));
        assertEquals(SrmBidEnum.QUOTED, SrmBidService.decide(row, request, false));
        assertEquals(1, row.getRoundNo());
        assertEquals(SrmBidEnum.OPEN, SrmBidService.decide(row, request, true));
        assertEquals(2, row.getRoundNo());
        assertEquals(request.getDeadline(), row.getDeadline());
        assertDoesNotThrow(() -> SrmBidService.available(row, true));
        request.setDeadline(DateUtil.now().minusMinutes(1));
        assertThrows(BusinessException.class, () -> SrmBidService.decide(row, request, true));
    }

    /** 待审及已执行 -> 不允许直接再报或分配。 */
    @Test
    void preventsChangingLockedLines() {
        var row = new SrmBidLineEntity();
        for (var state : List.of("PENDING", "TRANSFERRED", "AWARDED")) {
            row.setStatus(state);
            assertThrows(BusinessException.class, () -> SrmBidService.available(row, false));
        }
    }

    /** 三类模板 -> 缺必要项和混入其他模板都拒绝。 */
    @Test
    void validatesTemplatesIndependently() {
        var metal = new SrmBidLineAddDTO();
        metal.setKind("METAL");
        metal.setSpec("25mm");
        metal.setMaterial("铜");
        assertThrows(BusinessException.class, () -> SrmBidService.validateLine(metal));
        metal.setMold("圆形");
        assertDoesNotThrow(() -> SrmBidService.validateLine(metal));
        metal.setPart("胸口");
        assertThrows(BusinessException.class, () -> SrmBidService.validateLine(metal));
        var embroidery = new SrmBidLineAddDTO();
        embroidery.setKind("EMBROIDERY");
        embroidery.setPart("前胸");
        embroidery.setStitches(1000);
        assertThrows(BusinessException.class, () -> SrmBidService.validateLine(embroidery));
        embroidery.setArtworkId(1L);
        assertDoesNotThrow(() -> SrmBidService.validateLine(embroidery));
        var trim = new SrmBidLineAddDTO();
        trim.setKind("TRIM");
        trim.setTechnique("热压");
        assertThrows(BusinessException.class, () -> SrmBidService.validateLine(trim));
        trim.setWidth(BigDecimal.TEN);
        assertDoesNotThrow(() -> SrmBidService.validateLine(trim));
    }
}
