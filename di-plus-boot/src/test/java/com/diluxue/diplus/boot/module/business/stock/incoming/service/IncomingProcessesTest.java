package com.diluxue.diplus.boot.module.business.stock.incoming.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import com.diluxue.diplus.boot.module.business.process.incoming.service.ProcessIncomingService;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingProcessLinkDao;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingProcessLink;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingVO;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 专用工序只按来料原键选用和传递，覆盖封存文字、撤权、历史兼容及反向引用。
 * @author DiPlus
 * @since 2026/12/31
 */
class IncomingProcessesTest {
    /** 以受限档案服务代替实际档案库。 */
    private final ProcessIncomingService archive = mock(ProcessIncomingService.class);
    /** 仅模拟本用例的原单明细。 */
    private final IncomingProcessLinkDao links = mock(IncomingProcessLinkDao.class);
    /** 当前字段权限由各用例按键收回。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 使用真实关联逻辑，避免通过 mock 直接给出业务答案。 */
    private final IncomingProcesses service = new IncomingProcesses(links, archive, fields);

    /** 注册明细列 -> 建立两道同名不同键的可选工序。 */
    @BeforeEach
    void setup() {
        // 查询使用真实映射，无需数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "incoming-links"), IncomingProcessLink.class);
        when(fields.canView("stockIncoming", "incomingProcessIds")).thenReturn(true);
        when(fields.canEdit(anyString(), eq("incomingProcessIds"))).thenReturn(true);
        when(archive.canReference()).thenReturn(true);
        when(archive.sources(eq(Set.of(12L, 13L)), anyBoolean())).thenReturn(
                Map.of(12L, process(12L, true), 13L, process(13L, true)));
    }

    /** 清理测试路由身份 -> 后续用例重新绑定。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }

    /** 建立工序档案 -> 保持名称相同以验证按键关联。 */
    private ProcessIncomingEntity process(long id, boolean enabled) {
        // 名称不作为档案身份。
        var row = new ProcessIncomingEntity();
        row.setId(id);
        row.setCode("P" + id);
        row.setName("包边");
        row.setEnabled(enabled);
        row.setVersion(5);
        return row;
    }

    /** 原单多选 -> 保留提交顺序 -> 改名停用后沿用当时版本 -> 下游独立落行。 */
    @Test
    void orderedKeysAndOriginalTextAreInherited() {
        // 顺序与主键排序相反，防止错误按键或名称排序。
        var selected = service.select(List.of(13L, 12L), List.of(), true);
        assertEquals(List.of(13L, 12L), IncomingProcesses.keys(selected));
        assertEquals("P13", selected.getFirst().getProcessCode());
        selected.forEach(item -> item.setIncomingId(201L));
        // 现档停用且改名，不重写原单。新选停用项则必须拒绝。
        var disabled = process(13L, false);
        disabled.setName("新名称");
        disabled.setVersion(9);
        when(archive.sources(Set.of(12L, 13L), true)).thenReturn(Map.of(13L, disabled, 12L, process(12L, true)));
        assertThrows(BusinessException.class, () -> service.select(List.of(13L, 12L), List.of(), true));
        when(links.selectList(any())).thenReturn(selected);
        var inherited = service.inherit(201L);
        when(links.insert(any(IncomingProcessLink.class))).thenReturn(1);
        service.store(202L, 0, inherited);
        // 当前单据独立主键，部门、状态和业务版本由该单据负责。
        var writes = ArgumentCaptor.forClass(IncomingProcessLink.class);
        verify(links, times(2)).insert(writes.capture());
        var first = writes.getAllValues().getFirst();
        assertEquals(202L, first.getIncomingId());
        assertEquals(1, first.getPosition());
        assertEquals(13L, first.getProcessId());
        assertEquals(5, first.getProcessVersion());
        assertEquals("包边", first.getProcessName());
        assertEquals(201L, selected.getFirst().getIncomingId());
    }

    /** 原单无工序 -> 不主动回填 -> 非法、重复、超长键及无权选择被拒绝。 */
    @Test
    void legacyAndUnauthorizedInputsNeverCreateLinks() {
        // 旧请求不要求新增档案授权，不写入空行。
        assertTrue(service.select(null, List.of(), true).isEmpty());
        service.store(201L, 0, List.of());
        assertThrows(BusinessException.class, () -> IncomingProcesses.normalized(List.of(12L, 12L)));
        assertThrows(BusinessException.class, () -> IncomingProcesses.normalized(List.of(0L)));
        assertThrows(BusinessException.class, () -> IncomingProcesses.normalized(java.util.stream.LongStream.rangeClosed(1, 51).boxed().toList()));
        when(fields.canEdit("stockIncomingCreate", "incomingProcessIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.select(List.of(12L, 13L), List.of(), true));
        when(fields.canView("stockIncoming", "incomingProcessIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.select(List.of(12L, 13L), List.of(), false));
        verifyNoInteractions(links, archive);
    }

    /** 先读整组 -> 部分撤权时整组隐藏 -> 只有本单原键可以发布文字。 */
    @Test
    void projectionClosesOnHiddenOrUnrelatedSources() {
        // 同一原单选用两条工序，按主键逐项映射。
        var rows = service.select(List.of(13L, 12L), List.of(), true);
        rows.forEach(item -> item.setIncomingId(201L));
        when(links.selectList(any())).thenReturn(rows);
        var record = new IncomingVO();
        record.setId(201L);
        service.fill(List.of(record));
        assertEquals(List.of(13L, 12L), record.getIncomingProcessIds());
        assertEquals("P13 · 包边", record.getIncomingProcessLabels().get("13"));
        // 原来可见的数据不应在后续撤权时被复用。
        when(archive.sources(Set.of(12L, 13L), false)).thenReturn(Map.of(12L, process(12L, true)));
        service.fill(List.of(record));
        assertNull(record.getIncomingProcessIds());
        assertNull(record.getIncomingProcessLabels());
        record.setId(202L);
        IncomingProcesses.project(record, rows, Set.of(12L, 13L));
        assertNull(record.getIncomingProcessIds());
        // 缺少原档开放路由时不输出任何已关联标签。
        RequestUtil.setOpenAccount(1L);
        service.fill(List.of(record));
        assertNull(record.getIncomingProcessLabels());
        verify(links, times(2)).selectList(any());
    }

    /** 解析真实 SQL -> 有效单的判断包含草稿、审核与已过账 -> 排除历史撤销和两端删除行。 */
    @Test
    void activeReferenceCheckIsIndependentOfVisibleDocuments() throws IOException {
        // 删除档案时必须全范围阻断，SQL 只返回存在性。
        var path = "mapper/business/stock/incoming/IncomingProcessLinkDao.xml";
        var config = new Configuration();
        try (var input = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
        }
        var mapped = config.getMappedStatement(IncomingProcessLinkDao.class.getName() + ".inUse");
        var sql = mapped.getBoundSql(Map.of("processId", 12L)).getSql().replaceAll("\\s+", "");
        assertTrue(sql.contains("SELECT1FROMstock_incoming_process"));
        assertTrue(sql.contains("doc.id=link.incoming_idANDdoc.deleted=0"));
        assertTrue(sql.contains("link.process_id=?ANDlink.deleted=0"));
        assertTrue(sql.contains("doc.statusIN('DRAFT','APPROVED','POSTED')"));
        assertFalse(sql.contains("owner_id"));
        assertFalse(sql.contains("department_id"));
    }
}
