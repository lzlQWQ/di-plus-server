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
        RequestUtil.setRequestUser(null);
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
