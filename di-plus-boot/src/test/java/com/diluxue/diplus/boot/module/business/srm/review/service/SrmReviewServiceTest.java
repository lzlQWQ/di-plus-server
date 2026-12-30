package com.diluxue.diplus.boot.module.business.srm.review.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewRetryDTO;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums.Status;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewDao;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewResultDao;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewEntity;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewResultEntity;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.domain.bo.ScoreApproved;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Validator;
import org.springframework.beans.factory.ObjectProvider;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * T06 评估日历、中心隔离、组合状态和重复补扫回归，不连接业务库。
 * @author Codex
 * @since 2026/12/29
 */
class SrmReviewServiceTest {

    private final SrmReviewDao tasks = mock(SrmReviewDao.class);
    private final SrmReviewResultDao results = mock(SrmReviewResultDao.class);
    private final SrmRuleService rules = mock(SrmRuleService.class);
    private final BusinessMessageService messages = mock(BusinessMessageService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final SrmReviewService service = new SrmReviewService(tasks, results, rules, null,
            mock(PageDesignService.class), null, messages, transactions, null, null);

    /** 测试组合统一指向一家、一个分类。 */
    private final SrmReviewEntity source = new SrmReviewEntity();
    /** 同一组合状态变更重复发送用于验证幂等。 */
    private final RelationEvent event = new RelationEvent(7L, 2L, "ADD", null, "FORMAL", 3L, 1);

    /** 注册实体元数据 -> 准备有效正式合作组合。 */
    @BeforeEach
    void before() {
        // 使用真实 MP Lambda 元数据，DAO 留在测试边界。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "review"), SrmReviewEntity.class);
        source.setEnabled(true);
        source.setRelationId(7L);
        source.setFormalRound(1);
        source.setFormalTime(DateUtil.today().minusDays(365).atStartOfDay());
        source.setCooperationState("FORMAL");
        source.setOwnerId(3L);
        source.setReceiverId(3L);
        source.setDevVersion(1);
        source.setSupplyVersion(1);
        source.setDevValid(true);
        source.setSupplyValid(true);
        // 组合先锁定再读取，不依赖登录态。
        when(tasks.lockRelation(7L)).thenReturn(7L);
        when(tasks.source(7L)).thenReturn(source);
        when(tasks.insert(any(SrmReviewEntity.class))).thenReturn(1);
        when(tasks.update(any(SrmReviewEntity.class), any())).thenReturn(1);
        when(results.insert(any(SrmReviewResultEntity.class))).thenReturn(1);
        when(rules.reviewMode()).thenReturn("HALF_YEAR");
        when(rules.reviewDueDays()).thenReturn(null);
    }

    /** 清理测试上下文 -> 不影响同线程后续授权用例。 */
    @AfterEach
    void after() {
        // 同时释放测试绑定的身份与会话复核器，避免污染后续调度线程。
        RequestUtil.remove();
    }

    /** 选择自然半年 -> 核对元旦与七月分界、未配置时不派周期单。 */
    @Test
    void naturalHalfYear() {
        // 进入正式合作同一期只办理首评。
        LocalDate start = LocalDate.of(2025, 12, 31);
        assertNull(SrmReviewService.period("HALF_YEAR", start, start));
        assertNull(SrmReviewService.period(null, start, start.plusYears(1)));
        assertEquals(LocalDate.of(2026, 1, 1), SrmReviewService.period("HALF_YEAR", start, start.plusDays(1)));
        assertEquals(LocalDate.of(2026, 1, 1), SrmReviewService.period("HALF_YEAR", start, LocalDate.of(2026, 6, 30)));
        assertEquals(LocalDate.of(2026, 7, 1), SrmReviewService.period("HALF_YEAR", start, LocalDate.of(2026, 7, 1)));
    }

    /** 选择满天计时 -> 跨七月不提前，跨多期只取当前期。 */
    @Test
    void rollingInterval() {
        // 180 天模式不混用自然年。
        LocalDate start = LocalDate.of(2026, 6, 30);
        assertNull(SrmReviewService.period("DAYS_180", start, start.plusDays(179)));
        assertEquals(start.plusDays(180), SrmReviewService.period("DAYS_180", start, start.plusDays(180)));
        assertEquals(start.plusDays(360), SrmReviewService.period("DAYS_180", start, start.plusDays(505)));
    }

    /** 初始化有分无人工 -> 两中心首评 -> 重复补扫不再新建。 */
    @Test
    void initializedScoresNeverCompleteFirstReview() {
        // 首次没有未结和已生成任务，第二次已有未结任务。
        var open = task("DEV");
        when(tasks.selectList(any())).thenReturn(List.of(), List.of(), List.of(open));
        service.onRelation(event);
        service.onRelation(event);
        // 记录两条中心任务，与既有任务的数量无关。
        var capture = ArgumentCaptor.forClass(SrmReviewEntity.class);
        verify(tasks, times(2)).insert(capture.capture());
        assertEquals(List.of("DEV", "SUPPLY"), capture.getAllValues().stream().map(SrmReviewEntity::getCenter).toList());
        assertTrue(capture.getAllValues().stream().allMatch(row -> "FIRST".equals(row.getKind()) && row.getDueDate() == null));
        verifyNoInteractions(results);
    }

    /** 已有开发结论 -> 只派给供应链。 */
    @Test
    void firstReviewOnlyCreatesMissingCenter() {
        // 人工标志及分值须同时存在。
        source.setDevManual(true);
        service.onRelation(event);
        var capture = ArgumentCaptor.forClass(SrmReviewEntity.class);
        verify(tasks).insert(capture.capture());
        assertEquals("SUPPLY", capture.getValue().getCenter());
        assertEquals("FIRST", capture.getValue().getKind());
    }

    /** 当期完成后补扫 -> 已有任务键阻止再次创建。 */
    @Test
    void completedPeriodNotReopened() {
        source.setDevManual(true);
        source.setSupplyManual(true);
        // 无未结任务，已存在当期记录。
        when(tasks.selectList(any())).thenReturn(List.of(), List.of(task("DEV")));
        service.onRelation(event);
        verify(tasks, never()).insert(any(SrmReviewEntity.class));
    }

    /** 仅一方获批 -> 写一张凭据，未办方阻止新一期出现。 */
    @Test
    void oneApprovalDoesNotClosePeer() {
        source.setDevManual(true);
        source.setDevVersion(2);
        when(tasks.selectOne(any())).thenReturn(task("DEV"));
        when(tasks.selectList(any())).thenReturn(List.of(task("SUPPLY")));
        service.onScore(new ScoreApproved(7L, "DEV", 31L, 2));
        // 只写真实批准来源。
        var proof = ArgumentCaptor.forClass(SrmReviewResultEntity.class);
        verify(results).insert(proof.capture());
        assertEquals(31L, proof.getValue().getApplicationId());
        verify(tasks, never()).insert(any(SrmReviewEntity.class));
    }

    /** 跨期补办 -> 原期结一次 -> 新一期仍须两中心各自办理。 */
    @Test
    void replayNeverClosesNewPeriod() {
        source.setDevManual(true);
        source.setSupplyManual(true);
        source.setDevVersion(2);
        // 原任务来源版本 1，新期来源版本 2，重复审批仍携带版本 2。
        var next = task("DEV");
        next.setScoreVersion(2);
        when(tasks.selectOne(any())).thenReturn(task("DEV"), next);
        when(tasks.selectList(any())).thenReturn(List.of(), List.of(), List.of(next));
        var approval = new ScoreApproved(7L, "DEV", 32L, 2);
        service.onScore(approval);
        service.onScore(approval);
        verify(results, times(1)).insert(any(SrmReviewResultEntity.class));
        verify(tasks, times(2)).insert(any(SrmReviewEntity.class));
    }

    /** 已有历史 -> 检查首评、在审、原分变更、无历史分和版本冲突。 */
    @Test
    void keepRequiresVerifiedUnchangedScore() {
        var line = task("DEV");
        source.setDevManual(true);
        assertDoesNotThrow(() -> SrmReviewService.validateKeep(line, source, 0, false));
        assertThrows(BusinessException.class, () -> SrmReviewService.validateKeep(line, source, 0, true));
        assertThrows(BusinessException.class, () -> SrmReviewService.validateKeep(line, source, 1, false));
        line.setKind("FIRST");
        assertThrows(BusinessException.class, () -> SrmReviewService.validateKeep(line, source, 0, false));
        line.setKind("PERIOD");
        source.setDevValid(false);
        assertThrows(BusinessException.class, () -> SrmReviewService.validateKeep(line, source, 0, false));
        source.setDevValid(true);
        source.setDevVersion(2);
        assertThrows(BusinessException.class, () -> SrmReviewService.validateKeep(line, source, 0, false));
    }

    /** 截止当日 -> 次日逾期 -> 暂停冻结 -> 新合作起次关闭旧任务。 */
    @Test
    void overdueAndFreeze() {
        var line = task("DEV");
        line.setDueDate(DateUtil.today());
        assertFalse(SrmReviewService.overdue(line, DateUtil.today()));
        assertTrue(SrmReviewService.overdue(line, DateUtil.today().plusDays(1)));
        source.setCooperationState("PAUSED");
        assertEquals(Status.FROZEN, SrmReviewService.target(source, line));
        source.setCooperationState("FORMAL");
        source.setFormalRound(2);
        assertEquals(Status.CANCELLED, SrmReviewService.target(source, line));
    }

    /** 无人接收仅在待评阶段属于待认领，完成、冻结和终止均不挂待办。 */
    @Test
    void onlyPendingWithoutReceiverIsUnclaimed() {
        // 已指定接收人时不属于待认领。
        var line = task("DEV");
        assertFalse(SrmReviewService.unclaimed(line));
        // 保留同一条无接收人任务，逐一核对各个业务状态。
        line.setReceiverId(null);
        for (var status : Status.values()) {
            // 覆盖管理员代办后仍无接收人的已保持和已批准记录。
            line.setStatus(status.name());
            assertEquals(status == Status.PENDING, SrmReviewService.unclaimed(line), status.name());
        }
    }

    /** 接收人全部失效 -> 清空任务归属并进入待认领，不能冒用系统账号。 */
    @Test
    void invalidReceiverBecomesUnclaimed() {
        var line = task("DEV");
        source.setOwnerId(null);
        source.setReceiverId(null);
        when(tasks.selectList(any())).thenReturn(List.of(line));
        service.onRelation(event);
        assertNull(line.getReceiverId());
        assertNull(line.getOwnerId());
        verifyNoInteractions(messages);
    }

    /** 人工补扫进入组合锁等待 -> 会话被撤销 -> 拒绝当前组合及同一页尚未处理的组合。 */
    @Test
    void revokedDuringLockWaitStopsBeforeWritingOrScanningNextRelation() {
        // 两个组合来自同一页，不能等到读取下一页时才重新核实。
        when(tasks.candidates(0L)).thenReturn(List.of(7L, 8L));
        // 第一个组合等待行锁期间模拟真实授权代次失效。
        when(tasks.lockRelation(7L)).thenAnswer(call -> {
            // 绑定被撤销的权限复核，直到清理本次请求前持续拒绝。
            RequestUtil.setSessionVerifier(() -> {
                throw new BusinessException("会话已失效");
            });
            return 7L;
        });
        // 使用真实事务模板，事务边界由测试管理器记录。
        when(transactions.getTransaction(any())).thenAnswer(call -> mock(TransactionStatus.class));
        // 撤权须明确中止人工请求，不能当作普通的单组合失败后继续。
        assertThrows(BusinessException.class, service::scan);
        // 业务写入和下一组合锁定都不应发生。
        verify(tasks, never()).insert(any(SrmReviewEntity.class));
        verify(tasks, never()).lockRelation(8L);
        // 拒绝发生在首个事务中，确保回滚且没有提醒或完成凭据。
        verify(transactions).rollback(any());
        verifyNoInteractions(messages, results);
    }

    /** 重复扫描 -> 站内信只有首次领取成功时投递。 */
    @Test
    void duplicateNotificationIsSkipped() {
        var line = task("DEV");
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(transactions.getTransaction(any())).thenAnswer(call -> mock(TransactionStatus.class));
        when(tasks.candidates(0L)).thenReturn(List.of(7L));
        when(tasks.selectList(any())).thenReturn(List.of(line));
        when(tasks.markNotice(line, 1, false)).thenReturn(1, 0);
        assertEquals(1, service.scan().sent());
        assertEquals(0, service.scan().sent());
        verify(messages).sendMessage(any(BusinessMessageSendDTO.class));
        verifyNoInteractions(results);
    }

    /** 维护人批量选中两个中心 -> 在审行单独拒绝，另一行记录真实保持依据。 */
    @Test
    void batchKeepRejectsInApprovalWithoutChangingOtherResult() {
        // 用当前账号与字段目录验证专用动作，不将角色权限替代中心授权。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(3L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        when(rules.enabled("REVIEW_BATCH_KEEP")).thenReturn(true);
        when(rules.canScore(anyString(), eq(3L))).thenReturn(true);
        var access = new FieldAccess(SrmReviewVO.class, SrmReviewUpdateDTO.class);
        // 仅替换 Spring 自代理查找，业务方法及授权复核均使用真实实现。
        @SuppressWarnings("unchecked")
        ObjectProvider<SrmReviewService> proxy = mock(ObjectProvider.class);
        var batch = new SrmReviewService(tasks, results, rules, access, mock(PageDesignService.class), null,
                messages, transactions, mock(Validator.class), proxy);
        when(proxy.getObject()).thenReturn(batch);
        source.setDevManual(true);
        source.setSupplyManual(true);
        // 开发可保持，供应链已有在审单，除在审外条件全部相同。
        var first = task("DEV");
        var second = task("SUPPLY");
        second.setId(20L);
        first.setInApproval(false);
        second.setInApproval(true);
        when(tasks.selectOne(any())).thenReturn(first, first, second, second);
        when(tasks.selectList(any())).thenReturn(List.of(second));
        when(tasks.progress(List.of(19L))).thenReturn(List.of(first));
        when(tasks.progress(List.of(20L))).thenReturn(List.of(second));
        // 同一批按输入顺序逐行返回。
        var items = List.of(19L, 20L).stream().map(id -> {
            var dto = new SrmReviewUpdateDTO();
            dto.setId(id);
            dto.setReason("已复核保持原分");
            dto.setVersion(0);
            return dto;
        }).toList();
        var response = batch.keep(items, true);
        assertTrue(response.get(0).success());
        assertFalse(response.get(1).success());
        assertTrue(response.get(1).message().contains("在审"));
        // 保持时不得创建虚构评分申请。
        var proof = ArgumentCaptor.forClass(SrmReviewResultEntity.class);
        verify(results).insert(proof.capture());
        assertEquals(19L, proof.getValue().getReviewId());
        assertEquals(1, proof.getValue().getScoreVersion());
        assertNull(proof.getValue().getApplicationId());
        assertEquals("已复核保持原分", proof.getValue().getReason());
    }

    /** 普通账号受维护人约束 -> 演练仍拦截交接冲突、在审 -> 通过后保留实际经办人和原归属。 */
    @Test
    void trialKeepChecksCurrentOwnerAndRetainsActor() {
        // 任务来自另一位维护人，申请人具有开发中心评分权以及原分查看和保持权。
        var review = authorizedRetry();
        var line = task("DEV");
        line.setOwnerId(8L);
        source.setOwnerId(8L);
        source.setDevManual(true);
        when(rules.enabled("REVIEW_KEEP")).thenReturn(true);
        when(rules.canScore("DEV", 3L)).thenReturn(true);
        when(tasks.selectOne(any())).thenReturn(line);
        when(tasks.progress(List.of(19L))).thenReturn(List.of(line));
        when(tasks.selectList(any())).thenReturn(List.of(task("SUPPLY")));
        // 即使登录账号有全部功能权限，未启用演练也不能代替维护人。
        var input = new SrmReviewUpdateDTO();
        input.setId(19L);
        input.setReason("核对原分");
        input.setVersion(0);
        assertThrows(BusinessException.class, () -> review.keepOne(input, false));
        // 交接期间或仍有申请在审时，演练账号同样不能结案。
        when(rules.adminTrial()).thenReturn(true);
        source.setOwnerId(9L);
        assertThrows(BusinessException.class, () -> review.keepOne(input, false));
        source.setOwnerId(8L);
        line.setInApproval(true);
        assertThrows(BusinessException.class, () -> review.keepOne(input, false));
        verifyNoInteractions(results);
        // 关单仅保留经办人身份，与实际维护人分开记录。
        line.setInApproval(false);
        review.keepOne(input, false);
        var proof = ArgumentCaptor.forClass(SrmReviewResultEntity.class);
        verify(results).insert(proof.capture());
        assertEquals(3L, proof.getValue().getCompletedBy());
        assertEquals(8L, line.getOwnerId());
        assertNull(proof.getValue().getApplicationId());
    }

    /** 演练人工补扫和指定补发 -> 遇到他人的提醒时不投递也不伪造成功回执。 */
    @Test
    void trialDoesNotSendOrClaimOtherReceiversNotices() {
        // 使用真实提醒业务入口，模拟另一人的待补发任务。
        var review = authorizedRetry();
        var line = task("DEV");
        line.setReceiverId(8L);
        line.setNoticeFailed(true);
        source.setReceiverId(8L);
        when(rules.adminTrial()).thenReturn(true);
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(tasks.selectOne(any())).thenReturn(line);
        when(tasks.selectList(any())).thenReturn(List.of(line));
        when(tasks.candidates(0L)).thenReturn(List.of(7L));
        when(transactions.getTransaction(any())).thenAnswer(call -> mock(TransactionStatus.class));
        // 扫描允许处理进度，人工指定重发须解释拒绝原因。
        assertEquals(new SrmReviewVO.Scan(1, 0, 0), review.scan());
        assertTrue(assertThrows(BusinessException.class, () -> review.retryNotice(retryInput(19L)))
                .getMessage().contains("开发演练"));
        verify(tasks, never()).markNotice(any(), anyInt(), anyBoolean());
        verifyNoInteractions(messages);
    }

    /** 发送阶段发生异常 -> 标记失败且保持未结 -> 下次重试成功。 */
    @Test
    void failedDeliveryIsRetriedOnNewScan() {
        // 首次发送事务模拟失败，下一次仍可按原版本认领。
        var line = task("DEV");
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(transactions.getTransaction(any())).thenAnswer(call -> mock(TransactionStatus.class));
        when(tasks.candidates(0L)).thenReturn(List.of(7L));
        when(tasks.selectList(any())).thenReturn(List.of(line));
        when(tasks.markNotice(line, 1, false)).thenReturn(1);
        doThrow(new BusinessException("模拟站内信失败")).doNothing().when(messages).sendMessage(any(BusinessMessageSendDTO.class));
        assertEquals(1, service.scan().failed());
        verify(tasks).markNotice(line, 1, true);
        assertEquals(1, service.scan().sent());
        verify(messages, times(2)).sendMessage(any(BusinessMessageSendDTO.class));
        verifyNoInteractions(results);
    }

    /** 迁入已核实历史 -> 不伪造审批申请号，当前没有等级规则不冲掉人工历史。 */
    @Test
    void verifiedImportCanCompleteWithoutInventedApproval() {
        source.setDevManual(true);
        source.setDevValid(false);
        var current = task("DEV");
        current.setKind("FIRST");
        current.setScoreVersion(0);
        when(tasks.selectOne(any())).thenReturn(current);
        when(tasks.selectList(any())).thenReturn(List.of(task("SUPPLY")));
        service.onScore(new ScoreApproved(7L, "DEV", null, 1));
        var proof = ArgumentCaptor.forClass(SrmReviewResultEntity.class);
        verify(results).insert(proof.capture());
        assertNull(proof.getValue().getApplicationId());
        assertEquals(1, proof.getValue().getScoreVersion());
    }

    /** 解析 Mapper 与字段注册 -> 验证普通用户无授权、管理员也无法篡改计算项。 */
    @Test
    void mapperAndFields() throws Exception {
        // 只装配 XML，不连接数据库。
        var configuration = new MybatisConfiguration();
        String path = "mapper/business/srm/review/SrmReviewDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        assertTrue(configuration.hasStatement(SrmReviewDao.class.getName() + ".progress"));
        // 注册表校验映射，普通账号无默认授权。
        var access = new FieldAccess(SrmReviewVO.class, SrmReviewUpdateDTO.class);
        assertFalse(access.canEdit("srmReview", "reason"));
        var admin = mock(RequestUser.class);
        when(admin.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(admin);
        assertTrue(access.canEdit("srmReview", "reason"));
        assertFalse(access.canEdit("srmReview", "scoreVersion"));
        assertFalse(access.canEdit("srmReview", "status"));
    }

    /** 未建任务前出现应用异常 -> 原事务回滚 -> 独立登记组合失败；后续成功补扫刷新标记。 */
    @Test
    void failedScanWithoutTaskKeepsOneRelationKey() {
        // 缺少分类来源时未能生成任何任务，第二轮修复来源后可重新处理。
        when(tasks.source(7L)).thenReturn(null, source);
        when(transactions.getTransaction(any())).thenAnswer(invocation -> mock(TransactionStatus.class));
        when(tasks.candidates(0L)).thenReturn(List.of(7L));
        // 失败只能记在组合级，不能构造虚假任务。
        assertEquals(new SrmReviewVO.Scan(0, 1, 0), service.scan());
        verify(tasks).recordScan(eq(7L), eq(true), any(), isNull());
        verify(tasks, never()).insert(any(SrmReviewEntity.class));
        // 同一个业务键在补扫成功后更正，不会卡在失败列表。
        assertEquals(new SrmReviewVO.Scan(1, 0, 0), service.scan());
        verify(tasks).recordScan(eq(7L), eq(false), any(), isNull());
    }

    /** 未获授权 -> 拒绝扫描和重发 -> 不读取来源或调用站内信。 */
    @Test
    void retryRequiresAnAuthorizedIdentity() {
        // 直接调用服务也不能越过账号校验。
        var input = retryInput(19L);
        assertThrows(BusinessException.class, () -> service.retryNotice(input));
        assertThrows(BusinessException.class, () -> service.retryScan(input));
        verifyNoInteractions(tasks, messages);
    }

    /** 定向重试已解决的组合 -> 拒绝重复认领；未解决的组合只扫描当前一组。 */
    @Test
    void scanRetryClaimsOnlyAnOutstandingFailure() {
        // 使用同一组合与版本，不允许从定向入口执行全量查询。
        var retry = authorizedRetry();
        var relation = new RelationVO();
        relation.setId(7L);
        relation.setVersion(0);
        // 组合查询仍由真实鉴权服务入口承担，此处只提供可见组合。
        var sourceService = mock(RelationService.class);
        when(sourceService.queryDetail(7L)).thenReturn(relation);
        @SuppressWarnings("unchecked")
        ObjectProvider<RelationService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(sourceService);
        ReflectionTestUtils.setField(retry, "relations", provider);
        when(transactions.getTransaction(any())).thenAnswer(invocation -> mock(TransactionStatus.class));
        when(tasks.claimScan(eq(7L), eq(3L), any())).thenReturn(1, 0);
        // 首次成功后即使组合版本未变，重复请求也不得生成第二对任务。
        assertEquals(new SrmReviewVO.Scan(1, 0, 0), retry.retryScan(retryInput(7L)));
        assertThrows(BusinessException.class, () -> retry.retryScan(retryInput(7L)));
        verify(tasks, times(2)).insert(any(SrmReviewEntity.class));
        verify(tasks, never()).candidates(anyLong());
        verifyNoInteractions(messages);
    }

    /** 任务已办、无异常、过期、无有效接收人、开关关闭均拒绝 -> 修复后仅可按当前接收人发送一次。 */
    @Test
    void noticeRetryChecksLiveSourceAndClaimsOnlyOnce() {
        // 固定同一行触发不同的实时校验分支。
        var retry = authorizedRetry();
        var input = retryInput(19L);
        var line = task("DEV");
        when(tasks.selectOne(any())).thenReturn(line);
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        // 正常待办不是消息重发入口。
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        line.setNoticeFailed(true);
        line.setStatus("APPROVED");
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        line.setStatus("PENDING");
        input.setVersion(1);
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        input.setVersion(0);
        source.setReceiverId(null);
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        source.setReceiverId(3L);
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(false);
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        verifyNoInteractions(messages);
        // 认领失败对应抢占或送达，不得再发。
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(tasks.markNotice(line, 1, false)).thenReturn(1, 0);
        assertEquals(new SrmReviewVO.Scan(1, 0, 1), retry.retryNotice(input));
        assertThrows(BusinessException.class, () -> retry.retryNotice(input));
        verify(messages).sendMessage(any(BusinessMessageSendDTO.class));
        verifyNoInteractions(results);
    }

    /** 旧任务无人接收 -> 从服务端重新匹配 -> 只向有效人员投递，不覆盖另一中心。 */
    @Test
    void unclaimedNoticeMatchesCurrentReceiver() {
        // 模拟分派版本由乐观锁插件更新，收件人必须来自最新来源。
        var retry = authorizedRetry();
        var line = task("DEV");
        line.setReceiverId(null);
        source.setReceiverId(9L);
        when(tasks.selectOne(any())).thenReturn(line);
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(tasks.update(any(SrmReviewEntity.class), any())).thenAnswer(call -> {
            // 框架成功更新后原对象持有新版本。
            SrmReviewEntity patch = call.getArgument(0);
            patch.setVersion(1);
            return 1;
        });
        when(tasks.markNotice(line, 1, false)).thenReturn(1);
        // 只给数据库匹配结果发送站内信。
        retry.retryNotice(retryInput(19L));
        var captured = ArgumentCaptor.forClass(BusinessMessageSendDTO.class);
        verify(messages).sendMessage(captured.capture());
        assertEquals(9L, captured.getValue().getReceiverUserId());
        assertEquals(1, line.getVersion());
        verify(tasks, never()).selectList(any());
    }

    /** 绑定有权身份 -> 使用实际字段注册和待办操作逻辑。 */
    private SrmReviewService authorizedRetry() {
        // 管理员仍需有效任务、开关和当前版本。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(3L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        // 同时验证重试模型不会为评估新增可写业务字段。
        var access = new FieldAccess(SrmReviewVO.class, SrmReviewUpdateDTO.class, SrmReviewRetryDTO.class);
        return new SrmReviewService(tasks, results, rules, access, mock(PageDesignService.class), null,
                messages, transactions, null, null);
    }

    /** 选择业务主键 -> 只提交原始版本，无人员和消息内容。 */
    private SrmReviewRetryDTO retryInput(long id) {
        // 组合或任务主键由各自测试指定。
        var input = new SrmReviewRetryDTO();
        input.setId(id);
        input.setVersion(0);
        return input;
    }

    /** 构造当前起次已存在的中心记录 -> 固定评分版本用于比较。 */
    private SrmReviewEntity task(String center) {
        // 复用同一组合，不复用实体，避免测试间共享状态。
        var task = new SrmReviewEntity();
        task.setId(19L);
        task.setCenter(center);
        task.setOwnerId(3L);
        task.setReceiverId(3L);
        task.setRelationId(7L);
        task.setPeriodStart(DateUtil.today().minusDays(180));
        task.setKind("PERIOD");
        task.setStatus("PENDING");
        task.setVersion(0);
        task.setFormalRound(1);
        task.setNoticeStage(0);
        task.setScoreVersion(1);
        return task;
    }
}
