package com.diluxue.diplus.boot.module.business.srm.bid.service;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import java.util.Map;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.system.design.PageModule;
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
    /** 核验查询点和空集 -> 检查普通范围 -> 授审批权后仅追加本人未结任务，仍受候选主键约束。 */
    @Test
    @SuppressWarnings("unchecked")
    void referencesUseBidScopeAndPendingApprovalWithinRequestedKeys() {
        // 注册真实表映射以验证数据库条件，无须连接开发库。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "bid-references");
        TableInfoHelper.initTableInfo(assistant, SrmBidEntity.class);
        // 两个权限场景均绑定同一经办人和同一部门范围。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.SRM_BID)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 7L, List.of(8L)));
        // 只提供主单查询依赖，防止误查明细或报价。
        var bids = mock(SrmBidDao.class);
        var service = new SrmBidService(bids, null, null, null, null, null, new DataScopeOperations(resolver),
                resolver, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        // 主单扩展值只归属询价资源。
        assertEquals(Set.of(PageModule.srmBid), service.referenceModules());
        // 权限源绑定当前模拟请求。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(actor);
        try {
            // 单独审批权不能探测询价字段和可见行。
            var rights = new UserPermission();
            rights.setPermissionList(List.of("srm:bid:approve"));
            RequestUtil.setPermissionSource(() -> rights);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmBid, List.of()));
            // 已授查询权的空集和错误来源均不查询业务表。
            rights.setPermissionList(List.of("srm:bid:query"));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmMigration, List.of(21L)));
            assertTrue(service.referenceIds(PageModule.srmBid, List.of()).isEmpty());
            verifyNoInteractions(bids, resolver);
            // 批量查询只返回范围内的真实主键，不把未返回候选键交给动态字段服务。
            var head = new SrmBidEntity();
            head.setId(21L);
            when(bids.selectList(any())).thenReturn(List.of(head));
            assertEquals(List.of(21L), service.referenceIds(PageModule.srmBid, List.of(21L, 22L)));
            // 拥有审批权时，与部门范围求并的仅为本人待审且未关闭的询价。
            rights.setPermissionList(List.of("srm:bid:query", "srm:bid:approve"));
            assertEquals(List.of(21L), service.referenceIds(PageModule.srmBid, List.of(21L, 22L)));
            // 每个权限场景仅查询一次，两个主键均作为绑定参数传入。
            var queries = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
            verify(bids, times(2)).selectList(queries.capture());
            for (var query : queries.getAllValues()) {
                // 两种情况都必须保留候选主键和部门条件，且只投影主键。
                assertEquals("id", query.getSqlSelect());
                assertTrue(query.getSqlSegment().contains("id IN"));
                assertTrue(query.getSqlSegment().contains("department_id"));
                assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(21L, 22L, 8L)));
            }
            // 不允许没有审批权的查询额外放开任何待办。
            assertFalse(queries.getAllValues().getFirst().getSqlSegment().contains("approver_id"));
            // 验证本人待审批支路，排除无待审记录及其他经办人。
            var sql = queries.getValue().getSqlSegment();
            assertTrue(sql.contains("AND (status='OPEN'") && sql.contains("pending_id IS NOT NULL")
                    && sql.contains("approver_id=") && sql.contains(" OR "));
            assertTrue(queries.getValue().getParamNameValuePairs().containsValue(7L));
        } finally {
            // 清理模拟经办人和权限，避免污染下一条测试。
            RequestUtil.remove();
        }
    }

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
                // 实现引用来源接口后仍按 DiPlusApplication 的类代理测试本域审批事务。
                var proxy = new ProxyFactory(service);
                proxy.setProxyTargetClass(true);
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
                // 人工构造外协主键也不能把供应商中标误当成加工厂，拒绝后仍可按原路径转价。
                when(bids.update(any(SrmBidEntity.class), any())).thenReturn(1, 1, 1, 0);
                input.setMaterialId(null);
                input.setCooperationId(18L);
                var rejected = assertThrows(BusinessException.class, () -> service.createTransfer(input));
                assertEquals("只有加工厂中标时才能关联外协加工单", rejected.getMessage());
                input.setMaterialId(7L);
                input.setCooperationId(null);
                // 当中标档案为加工厂时，即使请求给齐采购价参数也不能写入供应商价格。
                supplier.setArchiveType(2);
                // 确认在调用采购价服务之前就拒绝，供方身份恢复后仍可正常转价。
                assertEquals("只有供应商中标时才能生成采购价草稿",
                        assertThrows(BusinessException.class, () -> service.createTransfer(input)).getMessage());
                verifyNoInteractions(pricing);
                supplier.setArchiveType(1);
                assertEquals(10L, service.createTransfer(input));
                assertThrows(BusinessException.class, () -> service.createTransfer(input));
            }
            var sent = ArgumentCaptor.forClass(MaterialPricingAddDTO.class);
            verify(pricing, times(1)).create(sent.capture());
            assertEquals(5L, sent.getValue().getSupplierId());
            assertEquals(new BigDecimal("2.00"), sent.getValue().getPrice());
            assertEquals("件", sent.getValue().getUnitName());
            verify(selection, times(nested ? 4 : 3)).bid(3L, 5L, true, "交样日期满足");
            verifyNoMoreInteractions(pricing);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 供应商中标不显示关联操作，工厂中标仍须检查业务类型、目标字段和编辑权限。 */
    @Test
    void onlyAuthorizedFactoryWinnersOfferCooperation() {
        var fields = mock(FieldAccess.class);
        var service = new SrmBidService(null, null, null, null, null, fields, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            var row = new SrmBidLineVO();
            row.setKind("EMBROIDERY");
            var winner = new PartnerArchiveEntity();
            winner.setArchiveType(1);
            service.markCooperation(row, winner);
            assertNull(row.getCanLinkCooperation());
            winner.setArchiveType(2);
            when(fields.canView("processOutsource", "businessType")).thenReturn(false);
            service.markCooperation(row, winner);
            assertNull(row.getCanLinkCooperation());
            when(fields.canView("processOutsource", "businessType")).thenReturn(true);
            when(fields.canEdit("srmBid", "cooperationId")).thenReturn(false);
            // 采购价权限与外协关联权限独立，供方写入和询价价格引用可见性均不可缺少。
            assertTrue(service.pricingSourceAccess());
            when(fields.canEdit("materialPricingCreate", "supplierId")).thenReturn(false);
            assertFalse(service.pricingSourceAccess());
            when(fields.canEdit("materialPricingCreate", "supplierId")).thenReturn(true);
            when(fields.canView("srmBid", "pricingId")).thenReturn(false);
            assertFalse(service.pricingSourceAccess());
            service.markCooperation(row, winner);
            assertNull(row.getCanLinkCooperation());
            when(fields.canEdit("srmBid", "cooperationId")).thenReturn(true);
            service.markCooperation(row, winner);
            assertEquals(Boolean.TRUE, row.getCanLinkCooperation());
            var metal = new SrmBidLineVO();
            metal.setKind("METAL");
            when(fields.canView("processOutsource", "businessType")).thenReturn(false);
            service.markCooperation(metal, winner);
            assertEquals(Boolean.TRUE, metal.getCanLinkCooperation());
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

    /** 甲金属件单价乘用量 -> 税费和开模费不叠加 -> 绣花和压条按整行报价。 */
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
        var first = quote(1L, "2000");
        first.setMoldFee(input.getMoldFee());
        assertEquals(first.getTotal(), SrmBidService.total(input, "METAL"));
        var second = quote(2L, "1800");
        SrmBidService.compare(line, List.of(first, second));
        assertEquals(2L, line.getLowestQuoteId());
        assertEquals(new BigDecimal("200.00"), first.getDelta());
        assertFalse(SrmBidService.lowest(line, first, List.of(first, second)));
        assertTrue(SrmBidService.lowest(line, second, List.of(first, second)));
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(first, false, " "));
        assertDoesNotThrow(() -> SrmBidService.reasonRequired(first, false, "交样日期满足需求"));
        assertDoesNotThrow(() -> SrmBidService.reasonRequired(second, false, null));
        assertThrows(BusinessException.class, () -> SrmBidService.reasonRequired(second, true, null));
        input.setAllocated(false);
        input.setTaxIncluded(false);
        assertEquals(new BigDecimal("2000"), SrmBidService.total(input, "METAL"));
        assertThrows(BusinessException.class, () -> SrmBidService.total(input, "TRIM"));
        input.setMoldFee(BigDecimal.ZERO);
        assertEquals(new BigDecimal("2"), SrmBidService.total(input, "TRIM"));
        assertEquals(new BigDecimal("2"), SrmBidService.total(input, "EMBROIDERY"));
    }

    /** 两位总价相同 -> 开模费低者优先 -> 同价同开模费按稳定主键只允许一条直达。 */
    @Test
    void tiesUseMoldFeeThenOneStableRecord() {
        var free = quote(5L, "2000.003");
        var billed = quote(2L, "2000.001");
        billed.setMoldFee(new BigDecimal("500"));
        var deferred = quote(3L, "2000.004");
        deferred.setMoldFee(new BigDecimal("0.004"));
        deferred.setAllocated(false);
        var line = demand();
        var entries = List.of(free, billed, deferred);
        SrmBidService.compare(line, entries);
        assertEquals(3L, line.getLowestQuoteId());
        assertFalse(SrmBidService.lowest(line, free, entries));
        assertFalse(SrmBidService.lowest(line, billed, entries));
        assertTrue(SrmBidService.lowest(line, deferred, entries));
        assertEquals(new BigDecimal("0.00"), deferred.getDelta());
    }

    /** 原版总价包含开模费，新版单列 -> 已发生费用不回写，混合报价转人工。 */
    @Test
    void includedLegacyCostsNeverAutoAward() {
        // 旧版的实际报价为 2000，其总价包含 500 开模费。
        var legacy = quote(7L, "2500");
        legacy.setSource("INTERNAL");
        legacy.setMoldFee(new BigDecimal("500"));
        // 新版总价虽然低于旧版总价，但两个费用口径不可直接比较。
        var next = quote(8L, "2100");
        next.setSource("PROCESS_QUOTE");
        var line = demand();
        var entries = List.of(legacy, next);
        SrmBidService.compare(line, entries);
        assertEquals("历史费用口径不同", legacy.getDifference());
        assertEquals(new BigDecimal("2500"), legacy.getTotal());
        assertFalse(SrmBidService.lowest(line, next, entries));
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
        // 另一家口径不同，组内最低价也必须送审；已撤回的报价不参与判断。
        var base = quote(1L, "2300");
        SrmBidService.compare(line, List.of(base, other));
        assertEquals(1L, line.getLowestQuoteId());
        assertFalse(SrmBidService.lowest(line, base, List.of(base, other)));
        other.setCurrent(false);
        assertTrue(SrmBidService.lowest(line, base, List.of(base, other)));
        other.setCurrent(true);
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

    /** 同一需求两家报价 -> 最低价直接落两条事件 -> 改选其他供方仍送开发中心副总监。 */
    @Test
    void awardArchivesLowestAndRoutesChangeToDeputy() {
        // 初始化本聚合的列引用，不建立数据库连接。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "bid-route");
        mapper.setCurrentNamespace("bid-route");
        for (var type : List.of(SrmBidEntity.class, SrmBidLineEntity.class, SrmBidEventEntity.class,
                SrmBidQuoteEntity.class, SrmBidAssignmentEntity.class, PartnerArchiveEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(mapper, type);
        }
        // 只替换外部边界，使用真实审批路由和费用排名。
        var bids = mock(SrmBidDao.class);
        var lines = mock(SrmBidLineDao.class);
        var allocations = mock(SrmBidAssignmentDao.class);
        var quotes = mock(SrmBidQuoteDao.class);
        var events = mock(SrmBidEventDao.class);
        var fields = mock(FieldAccess.class);
        var rules = mock(SrmRuleService.class);
        var partners = mock(PartnerArchiveDao.class);
        var service = new SrmBidService(bids, lines, allocations, quotes, events, fields, mock(DataScopeOperations.class),
                null, null, null, null, null, null, null, partners, null, null, null, null, null, rules, mock(SrmSelectionService.class));
        // 未中标的完整需求行。
        var line = new SrmBidLineEntity();
        line.setId(2L);
        line.setBidId(1L);
        line.setStatus("QUOTED");
        line.setCategoryId(8L);
        line.setQuantity(BigDecimal.TEN);
        line.setUnitName("件");
        when(lines.selectOne(any())).thenReturn(line);
        when(lines.update(any(SrmBidLineEntity.class), any())).thenReturn(1);
        when(bids.update(any(SrmBidEntity.class), any())).thenReturn(1);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(rules.enabled("BID")).thenReturn(true);
        // 两家总价相同，仅开模费不同。
        var offers = new java.util.ArrayList<SrmBidQuoteEntity>();
        var vendors = new java.util.ArrayList<PartnerArchiveEntity>();
        var assigned = new java.util.ArrayList<SrmBidAssignmentEntity>();
        for (long id : List.of(3L, 4L)) {
            // 每家均有本轮有效报价和授权供方。
            var supplier = new PartnerArchiveEntity();
            supplier.setId(id);
            supplier.setArchiveType(1);
            supplier.setName("供方" + id);
            vendors.add(supplier);
            var allocation = new SrmBidAssignmentEntity();
            allocation.setId(id);
            allocation.setArchiveId(id);
            allocation.setWithdrawn(false);
            assigned.add(allocation);
            var offer = new SrmBidQuoteEntity();
            offer.setId(id);
            offer.setLineId(line.getId());
            offer.setArchiveId(id);
            offer.setAssignmentId(id);
            offer.setRoundNo(1);
            offer.setTotal(BigDecimal.TEN);
            offer.setTaxIncluded(true);
            offer.setQuantity(line.getQuantity());
            offer.setCurrencyId(1L);
            offer.setUnitName("件");
            offer.setMoldFee(id == 3L ? BigDecimal.ONE : BigDecimal.ZERO);
            offers.add(offer);
        }
        when(partners.selectList(any())).thenReturn(vendors);
        when(allocations.selectList(any())).thenReturn(assigned);
        when(quotes.selectList(any())).thenReturn(offers);
        when(quotes.selectOne(any())).thenReturn(offers.getLast(), offers.getFirst());
        // 捕获按真实顺序写入的申请、直达归档和换标申请。
        var history = new java.util.ArrayList<SrmBidEventEntity>();
        when(events.insert(any(SrmBidEventEntity.class))).thenAnswer(call -> {
            SrmBidEventEntity event = call.getArgument(0);
            event.setId(11L + history.size());
            history.add(event);
            return 1;
        });
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(6L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            // 直达流程不核对人工节点，也不会为申请人伪造审批身份。
            var input = new SrmBidRequestDTO();
            input.setId(1L);
            input.setVersion(0);
            input.setQuoteId(4L);
            input.setConfirmed(true);
            assertEquals(11L, service.requestAward(input, false));
            assertEquals(4L, line.getAwardId());
            assertNull(line.getPendingId());
            assertEquals("AWARD", history.getFirst().getAction());
            assertEquals("APPROVE", history.getLast().getAction());
            assertEquals(11L, history.getLast().getRequestId());
            assertNull(history.getLast().getApproverId());
            verify(rules, never()).bidApprover(anyLong());
            // 无原人工审批人时，换标仍能发给指定副总监。
            when(rules.bidApprover(6L)).thenReturn(9L);
            line.setStatus("AWARDED");
            input.setVersion(1);
            input.setQuoteId(3L);
            input.setReason("交期更早");
            assertEquals(13L, service.requestAward(input, true));
            assertEquals(13L, line.getPendingId());
            assertEquals(9L, line.getApproverId());
            assertEquals(4L, history.getLast().getOldQuoteId());
            assertEquals("CHANGE", history.getLast().getAction());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 开发演练提交重报 -> 核对本人待办及独立审批 -> 退回演练换标时还原原中标负责人。 */
    @Test
    void trialRequiresCurrentAssignmentAndRestoresPreviousOwner() {
        // 单测只使用本聚合的列元数据，不建立数据库连接。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "bid-trial");
        mapper.setCurrentNamespace("bid-trial");
        for (var type : List.of(SrmBidEntity.class, SrmBidLineEntity.class, SrmBidEventEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(mapper, type);
        }
        // 复用生产的申请、审批及状态校验，模拟数据库和登录上下文。
        var bids = mock(SrmBidDao.class);
        var lines = mock(SrmBidLineDao.class);
        var events = mock(SrmBidEventDao.class);
        var fields = mock(FieldAccess.class);
        var rules = mock(SrmRuleService.class);
        var service = new SrmBidService(bids, lines, null, null, events, fields, mock(DataScopeOperations.class),
                null, null, null, null, null, null, null, null, null, null, null, null, null, rules, null);
        // 主单仍按普通条件更新，具体申请须复核当前登录人及行上的待办编号。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(rules.enabled("BID")).thenReturn(true);
        when(rules.adminTrial()).thenReturn(true);
        when(bids.update(any(SrmBidEntity.class), any())).thenReturn(1);
        when(lines.update(any(SrmBidLineEntity.class), any())).thenReturn(1);
        // 以第一轮已有报价为起点，重报须另行批准才递增轮次。
        var line = new SrmBidLineEntity();
        line.setId(2L);
        line.setBidId(1L);
        line.setRoundNo(1);
        line.setStatus("QUOTED");
        when(lines.selectOne(any())).thenReturn(line);
        // 模拟数据库为申请与审批记录分配不同主键。
        when(events.insert(any(SrmBidEventEntity.class))).thenAnswer(call -> {
            SrmBidEventEntity record = call.getArgument(0);
            record.setId(record.getRequestId() == null ? 3L : 4L);
            return 1;
        });
        // 当前申请人没有实际部门主管，演练仍必须本人另行审批。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(10L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            // 发起重报只写申请，不自动批准。
            var reopen = new SrmBidReopenDTO();
            reopen.setId(1L);
            reopen.setLineId(2L);
            reopen.setVersion(0);
            reopen.setDeadline(DateUtil.now().plusDays(1));
            reopen.setReason("重新核实交期");
            assertEquals(3L, service.requestReopening(reopen));
            assertEquals(1, line.getRoundNo());
            assertEquals(3L, line.getPendingId());
            // 从真实写入事件中读取审批人，不使用请求参数模拟授权。
            var written = ArgumentCaptor.forClass(SrmBidEventEntity.class);
            verify(events).insert(written.capture());
            var request = written.getValue();
            assertEquals(10L, request.getApplicantId());
            assertEquals(10L, request.getApproverId());
            line.setStatus("PENDING");
            when(events.selectOne(any())).thenReturn(request);
            // 演练授权撤回和非本人指派均需拒绝。
            var decision = new SrmBidDecisionDTO();
            decision.setId(1L);
            decision.setRequestId(3L);
            decision.setVersion(1);
            decision.setApproved(true);
            when(rules.adminTrial()).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.decideRequest(decision));
            when(rules.adminTrial()).thenReturn(true);
            when(actor.getUserId()).thenReturn(20L);
            assertThrows(BusinessException.class, () -> service.decideRequest(decision));
            when(actor.getUserId()).thenReturn(10L);
            assertEquals(4L, service.decideRequest(decision));
            assertEquals(2, line.getRoundNo());
            assertNull(line.getPendingId());
            verify(rules, never()).manager(anyLong());
            verify(rules, never()).bidApprover(anyLong());
            // 另一个换标申请已分配给演练者；退回后仍由原中标审批人负责。
            line.setAwardId(30L);
            line.setApproverId(10L);
            line.setPendingId(5L);
            request.setId(5L);
            request.setAction("CHANGE");
            request.setPreviousStatus("AWARDED");
            request.setQuoteId(31L);
            var original = new SrmBidEventEntity();
            original.setApproverId(40L);
            when(events.selectOne(any(), eq(false))).thenReturn(original);
            decision.setVersion(3);
            decision.setRequestId(5L);
            decision.setApproved(false);
            decision.setReason("仍使用原中标报价");
            service.decideRequest(decision);
            assertEquals(30L, line.getAwardId());
            assertEquals(40L, line.getApproverId());
            assertNull(line.getPendingId());
        } finally {
            // 防止身份串入其他用例。
            RequestUtil.remove();
        }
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

    /** 复核样单原状态、所属款和两个来源范围 -> 检查实际提交锁的交集。 */
    @Test
    void bidLocksApprovedSampleAndItsCurrentStageTogether() throws Exception {
        var config = new MybatisConfiguration();
        // 只读取生产映射及其公用款号片段，其他领域语句无需解析。
        for (String xml : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/srm/bid/SrmBidDao.xml")) {
            try (var stream = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
            }
        }
        var statement = config.getMappedStatement(SrmBidDao.class.getName() + ".lockApprovedSample", false);
        var sample = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(12L));
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of());
        var item = all.withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        var sql = statement.getBoundSql(Map.of("sampleId", 1L, "styleId", 5L, "sampleScope", sample, "scope", item)).getSql();
        // 规格归属来自样单原值，不能把其他已授权的款号冒充样单当前来源。
        assertTrue(sql.contains("p.id = s.style_id") && sql.contains("s.style_id = ?"));
        assertTrue(sql.contains("s.kind = 'order'") && sql.contains("s.status = 'APPROVED'"));
        assertTrue(sql.contains("s.department_id IN") && sql.contains("OR s.create_by = ?"));
        assertTrue(sql.contains("p.design_flag = 1") && sql.contains("FOR SHARE"));
        // 缺少样单范围或款号阶段分别拒绝，不能只靠另一侧放行。
        assertTrue(statement.getBoundSql(Map.of("sampleId", 1L, "styleId", 5L, "scope", item))
                .getSql().contains("AND 1 = 0"));
        assertTrue(statement.getBoundSql(Map.of("sampleId", 1L, "styleId", 5L, "sampleScope", sample, "scope", all))
                .getSql().contains("AND 1 = 0"));
    }
}
