package com.diluxue.diplus.boot.module.business.reportnote.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.reportnote.dao.ReportNoteDao;
import com.diluxue.diplus.boot.module.business.reportnote.domain.entity.ReportNoteEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 报表独立备注的授权、版本与查排边界。 */
class ReportNotesTest {
    private static final String RESOURCE = "mpsCostNote";
    private final ReportNoteDao dao = mock(ReportNoteDao.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final ReportNotes notes = new ReportNotes(dao, design);
    private final UserPermission rights = new UserPermission();
    private final Visible text = new Visible(new Field("ext_7", "跟单", Kind.TEXT, null, "record", true, true,
            true, false, true), true, true, List.of());

    @BeforeEach
    void setup() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "notes"), ReportNoteEntity.class);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        rights.setPermissionList(List.of("mps:cost:query"));
        RequestUtil.setPermissionSource(() -> rights);
        when(design.schema(RESOURCE)).thenReturn(new Schema(1, List.of(text), List.of(), null));
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    @Test
    void noFieldsNeverExposeRecordOrRevision() {
        when(design.schema(RESOURCE)).thenReturn(new Schema(2, List.of(), List.of(), null));
        var data = notes.read(RESOURCE, List.of("10", "11", "10"));
        assertEquals(2, data.size());
        assertEquals(0, data.get("11").version());
        verifyNoInteractions(dao);
    }

    @Test
    void changeRightsAndConcurrentSubmissionsCannotOverwrite() {
        var patch = Map.of("ext_7", List.of("#清空"));
        assertThrows(BusinessException.class, () -> notes.save(RESOURCE, "10", 0, patch));
        verifyNoInteractions(dao);
        rights.setPermissionList(List.of("mps:cost:query", "mps:cost:noteAdd"));
        when(dao.insert(any(ReportNoteEntity.class))).thenAnswer(call -> {
            ReportNoteEntity note = call.getArgument(0);
            assertEquals("10", note.getBusinessKey());
            assertEquals(RESOURCE, note.getResourceCode());
            note.setId(82L);
            return 1;
        }).thenThrow(new DuplicateKeyException("simulated"));
        when(design.save(RESOURCE, 82L, patch, true)).thenReturn(true);
        notes.save(RESOURCE, "10", 0, patch);
        assertThrows(BusinessException.class, () -> notes.save(RESOURCE, "10", 0, patch));
        assertThrows(BusinessException.class, () -> notes.save(RESOURCE, "10", 1, patch));
        rights.setPermissionList(List.of("mps:cost:query", "mps:cost:noteUpdate"));
        var current = new ReportNoteEntity();
        current.setId(82L);
        when(dao.selectOne(any())).thenReturn(current);
        when(dao.update(any(ReportNoteEntity.class), any())).thenReturn(0, 1);
        assertThrows(BusinessException.class, () -> notes.save(RESOURCE, "10", 1, patch));
        verify(design, never()).save(RESOURCE, 82L, patch, false);
        when(design.save(RESOURCE, 82L, patch, false)).thenReturn(true);
        notes.save(RESOURCE, "10", 1, patch);
        verify(design).save(RESOURCE, 82L, patch, false);
    }

    /** 分别模拟首次保存和修改过程中的撤权，外层业务事务必须回滚，版本和扩展值不能提交。 */
    @ParameterizedTest
    @CsvSource({"0,1", "0,2", "0,3", "1,1", "1,2", "1,3"})
    void revokeBeforeWriteAfterLockOrAfterFieldsRollsBack(int version, int revokeAt) throws Exception {
        rights.setPermissionList(List.of("mps:cost:query", "mps:cost:noteAdd", "mps:cost:noteUpdate"));
        var patch = Map.of("ext_7", List.of("待核对"));
        var current = new ReportNoteEntity();
        current.setId(82L);
        when(dao.insert(any(ReportNoteEntity.class))).thenAnswer(call -> {
            call.getArgument(0, ReportNoteEntity.class).setId(82L);
            return 1;
        });
        when(dao.selectOne(any())).thenReturn(current);
        when(dao.update(any(ReportNoteEntity.class), any())).thenReturn(1);
        when(design.save(RESOURCE, 82L, patch, version == 0)).thenReturn(true);
        var attempts = new AtomicInteger();
        var denied = new BusinessException("模拟授权代次变更");
        RequestUtil.setSessionVerifier(() -> {
            if (attempts.incrementAndGet() == revokeAt) throw denied;
        });
        // 使用真实的 Spring 提交与回滚流程，JDBC 连接只记录调用，不访问开发库。
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenReturn(true);
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        assertSame(denied, assertThrows(BusinessException.class, () -> transaction.executeWithoutResult(
                ignored -> notes.save(RESOURCE, "10", version, patch))));
        verify(connection).rollback();
        verify(connection, never()).commit();
        verify(dao, times(version == 0 && revokeAt > 1 ? 1 : 0)).insert(any(ReportNoteEntity.class));
        verify(dao, times(version == 1 && revokeAt > 1 ? 1 : 0)).update(any(ReportNoteEntity.class), any());
        verify(design, times(revokeAt == 3 ? 1 : 0)).save(RESOURCE, 82L, patch, version == 0);
    }

    @Test
    void hiddenColumnsExcludedAndExportPreservesText() {
        var values = new ArrayList<>(List.of(new ReportNotes.Value(1, Map.of("ext_7", List.of("#待办"))),
                new ReportNotes.Value(0, Map.of())));
        when(design.filters(RESOURCE, "term")).thenReturn(List.of(new Filter("ext_7", List.of("待办"), true)));
        notes.restrict(RESOURCE, values, v -> v, "term", "ext_7", false);
        assertEquals(1, values.size());
        assertEquals(List.of("#待办"), notes.columns(RESOURCE, values).getFirst().values());
        assertEquals("##待办", PageWorkbook.display(text, List.of("#待办")));
        var appearance = new Appearance(List.of(), List.of("ext_7"), List.of(), List.of(), List.of(), List.of());
        when(design.schema(RESOURCE)).thenReturn(new Schema(2, List.of(text), List.of(), appearance));
        assertTrue(notes.columns(RESOURCE, values).isEmpty());
        assertThrows(BusinessException.class, () -> notes.restrict(RESOURCE, values, v -> v, "term", null, null));
        assertThrows(BusinessException.class, () -> notes.restrict(RESOURCE, values, v -> v, null, "ext_7", true));
    }
}
