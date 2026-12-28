package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 离线核对外协变更投递和通用审计的隔离边界。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class CooperationAuditTest {
    /** 同一测试内核对实际投递次数，不启动异步工作线程。 */
    private final AuditEventPublisher publisher = mock(AuditEventPublisher.class);
    /** 替代数据库，只校验服务注入的可信业务条件。 */
    private final DataChangeLogDao logs = mock(DataChangeLogDao.class);
    /** 使用生产逻辑构造事件和输出摘要。 */
    private final CooperationAudit audit = new CooperationAudit(publisher, logs);

    /** 清理当前线程模拟的事务 -> 恢复普通请求上下文。 */
    @AfterEach
    void cleanup() {
        // 避免复用单元测试线程时残留回调或外部应用身份。
        TransactionSynchronizationManager.clear();
        RequestUtil.setRequestUser(null);
    }

    /** 登记 API 流转 -> 提交前禁止投递 -> 提交后仅保留状态、版本和来源。 */
    @Test
    void commitFreezesSafeEvent() {
        // 模拟同一事务中对业务对象的后续赋值。
        var doc = new CooperationDocument();
        doc.id = 11L;
        doc.version = 3;
        doc.kind = "processin";
        doc.status = "POSTED";
        doc.remark = "不应出现的内容";
        // API 代办同样标注第三方来源。
        RequestUtil.setOpenAccount(12L);
        TransactionSynchronizationManager.initSynchronization();
        audit.record(doc, "post", "APPROVED");
        verifyNoInteractions(publisher);
        doc.status = "VOID";
        // 只触发实际事务提交阶段的回调。
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        // 断言投递快照完全不包含业务正文及人员键。
        var captor = ArgumentCaptor.forClass(DataChangeAuditEventCommand.class);
        verify(publisher).publish(captor.capture());
        // 回调必须持有登记时的状态和身份，不能再次引用可变实体。
        var event = captor.getValue();
        assertEquals(AuditChangeSourceTypeEnum.THIRD_PARTY.getValue(), event.sourceType());
        assertEquals("过账外协入库单", event.operation());
        assertEquals(715, event.businessType());
        assertEquals("POSTED", event.fields().getFirst().getAfter());
        assertEquals("2", event.fields().getLast().getBefore());
        assertFalse(event.toString().contains(doc.remark));
    }

    /** 在同一事务登记多个动作 -> 模拟批量回滚 -> 确认未入队。 */
    @Test
    void rollbackDropsAllEvents() {
        // 覆盖所有目录动作，避免新增流转动作漏登记。
        TransactionSynchronizationManager.initSynchronization();
        for (CooperationKind kind : CooperationKind.values()) {
            // 仅构造日志所需的系统属性。
            var doc = new CooperationDocument();
            doc.id = 21L;
            doc.kind = kind.name();
            doc.status = "DRAFT";
            doc.version = 0;
            audit.record(doc, "add", null);
            doc.version = 1;
            audit.record(doc, "update", "DRAFT");
            kind.transitions().forEach(action -> audit.record(doc, action, "DRAFT"));
        }
        // 回滚不执行 afterCommit。
        TransactionSynchronizationManager.getSynchronizations().forEach(
                callback -> callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verifyNoInteractions(publisher);
    }

    /** 单头授权后查询目标摘要 -> 验证强制类型与单头键 -> 排除操作者 ID。 */
    @Test
    void scopedHistoryUsesTrustedKeys() {
        // 系统日志有人员和业务键，业务层仅返回时间、操作。
        var row = new DataChangeLogVO();
        row.setOperation("审核外协加工单");
        row.setOperatorUserId(222L);
        when(logs.queryByTarget(any(), any())).thenReturn(List.of(row));
        assertEquals(List.of(new CooperationVO.History(null, row.getOperation())), audit.history(123L, false));
        // 检查传给 Mapper 的目标，不从浏览器接收业务类型。
        var query = ArgumentCaptor.forClass(DataChangeLogQueryDTO.class);
        verify(logs).queryByTarget(any(), query.capture());
        assertEquals(123L, query.getValue().getTargetDataId());
        assertEquals(DataChangeLogBusinessTypeEnum.COOPERATION_VALUE, query.getValue().getBusinessType());
    }

    /** 提交免入库审核 -> 同一条历史按权限显隐例外，普通审批仍然可见。 */
    @Test
    void exemptionActionIsVisibleOnlyWithFieldPermission() {
        var doc = new CooperationDocument();
        doc.id = 19L;
        doc.kind = "material";
        doc.status = "APPROVED";
        doc.version = 2;
        TransactionSynchronizationManager.initSynchronization();
        audit.record(doc, "approveNoIn", "DRAFT");
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        var captor = ArgumentCaptor.forClass(DataChangeAuditEventCommand.class);
        verify(publisher).publish(captor.capture());
        var row = new DataChangeLogVO();
        row.setOperation(captor.getValue().operation());
        when(logs.queryByTarget(any(), any())).thenReturn(List.of(row));
        assertEquals("免入库审核物料加工单", audit.history(doc.id, true).getFirst().operation());
        assertEquals("审核物料加工单", audit.history(doc.id, false).getFirst().operation());
    }

    /** 校验列表及导出的 SQL 隔离 -> 验证直接猜测日志 ID 也无法取原文。 */
    @Test
    void genericEndpointsExcludeCooperation() throws IOException {
        // 解析真实的通用日志 Mapper，不连接业务库。
        var config = new Configuration();
        // 通过资源路径加载生产映射，避免测试自备 SQL 偏离真实配置。
        String path = "mapper/support/DataChangeLogDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        // 即使带上外协类型参数也必须排除该类日志。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.COOPERATION_VALUE);
        for (String method : List.of("queryPage", "queryExport")) {
            // 范围对象由服务端构造，外协类型独立于各类普通档案范围。
            var sql = config.getMappedStatement(DataChangeLogDao.class.getName() + "." + method)
                    .getBoundSql(Map.of("query", query, "scopes", Map.of(), "canQueryLocation", false));
            assertEquals(715, sql.getAdditionalParameter("cooperationType"));
            // 确认排除条件实际绑定外协类型，不能误命中其他模块的排除条件。
            assertTrue(sql.getParameterMappings().stream().anyMatch(p -> p.getProperty().equals("cooperationType")));
            assertTrue(sql.getSql().contains("AND business_type != ?"));
        }
        // 即使请求附带原始快照，也不向通用详情交付任何外协日志。
        var service = new DataChangeLogServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", logs);
        // 模拟存在且分类正确的日志，避免把空结果误当成权限拒绝。
        var row = new DataChangeLogEntity();
        row.setBusinessType(DataChangeLogBusinessTypeEnum.COOPERATION_VALUE);
        when(logs.selectById(7L)).thenReturn(row);
        assertThrows(BusinessException.class, () -> service.queryDetail(7L, true));
    }
}
