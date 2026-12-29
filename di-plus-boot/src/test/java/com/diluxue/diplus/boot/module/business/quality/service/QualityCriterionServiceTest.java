package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.boot.module.business.quality.constant.CriterionKind;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityCriterionDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 检验项目、值域及工艺不良的关系、字段和状态边界。
 * @author Codex
 * @since 2026/12/29
 */
class QualityCriterionServiceTest {
    private final QualityCriterionDao dao = mock(QualityCriterionDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final QualityCriterionService service = new QualityCriterionService(dao, fields, design,
            mock(UserService.class), mock(DataChangeLogDao.class));

    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "quality");
        assistant.setCurrentNamespace(QualityCriterionDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, QualityCriterionEntity.class);
    }

    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
    }

    @AfterEach
    void close() {
        RequestUtil.remove();
    }

    private static QualityCriterionEntity row(String kind) {
        var row = new QualityCriterionEntity();
        row.setId(5L);
        row.setName("A");
        row.setVersion(1);
        row.setSortOrder(2);
        row.setDisabledFlag(false);
        row.setKind(kind);
        return row;
    }

    private static QualityCriterionDTO input(String kind) {
        var input = new QualityCriterionDTO();
        input.setKind(kind);
        input.setName("B");
        input.setParentId(5L);
        return input;
    }

    /** 发布上表和隐藏列 -> 回填主档值 -> 核对普通导出只保留上表列及原文，可回写模板仍转义。 */
    @Test
    void reportKeepsOriginalTextOnlyForVisibleListColumns() {
        // 模拟同时存在已上表、被公司隐藏和仅详情可见的字段。
        var columns = List.of("listed", "hidden", "detailOnly").stream().map(code ->
                new PageDesignService.Visible(new PageDesignService.Field(code, code, PageDesignService.Kind.TEXT,
                        null, "record", true, !"detailOnly".equals(code), true, false, true),
                        false, false, List.of())).toList();
        // 公司隐藏优先于旧字段上的上表标记。
        var layout = new PageDesignService.Appearance(List.of(), List.of("hidden"), List.of(),
                List.of(), List.of(), List.of(), Map.of(), Map.of());
        // 返回当前已授权布局，详情可读不等于允许在普通列表导出。
        when(design.schema("qualityCriterion")).thenReturn(new PageDesignService.Schema(1, columns, List.of(), layout));
        // 用真实业务导出入口转换一条检验项目及其扩展值。
        when(dao.selectList(any())).thenReturn(List.of(row("ITEM")));
        // 模拟批量回填，提供会触发工作簿转义的文本及不能进入报表的两个值。
        doAnswer(call -> {
            // 直接为导出流程实际创建的主档投影提供数据。
            call.<List<PageDesignService.Row>>getArgument(1).getFirst().setExtensions(
                    Map.of("listed", List.of("#清空"), "hidden", List.of("隐藏"), "detailOnly", List.of("详情")));
            return null;
        }).when(design).fill(eq("qualityCriterion"), anyList());
        // 核对标题、列数及每行原文，避免隐藏列或转义字符泄漏到普通导出。
        var result = service.exportRows(new QualityCriterionQueryDTO());
        assertEquals(1, result.columns().size());
        assertEquals("listed [listed]", result.columns().getFirst().title());
        assertEquals(List.of("#清空"), result.columns().getFirst().values());
        // 可回写工作簿仍然使用双井号区分普通文本和清空指令。
        assertEquals("##清空", PageWorkbook.display(columns.getFirst(), List.of("#清空")));
    }

    @Test
    void bothChainsAreAcyclicAndCannotCross() {
        assertEquals(CriterionKind.ITEM, CriterionKind.LEVEL.getParent());
        assertEquals(CriterionKind.CATEGORY, CriterionKind.ITEM.getParent());
        assertEquals(CriterionKind.CRAFT, CriterionKind.CONTENT.getParent());
        assertEquals(CriterionKind.CONTENT, CriterionKind.BAD.getParent());
        when(dao.selectOne(any())).thenReturn(row("ITEM"));
        assertThrows(BusinessException.class, () -> service.create(input("BAD")));
        verifyNoInteractions(design);
    }

    @Test
    void levelPreservesFalseZeroAndExplicitClear() throws Exception {
        var old = row("LEVEL");
        old.setAccepted(true);
        old.setParentId(7L);
        old.setRemark("备注");
        var input = new ObjectMapper().readValue("{\"sortOrder\":0,\"accepted\":false,\"remark\":null}", QualityCriterionDTO.class);
        var result = QualityCriterionService.merge(input, old);
        QualityCriterionService.validate(result, CriterionKind.LEVEL);
        assertEquals("A", result.getName());
        assertNull(result.getRemark());
        assertEquals(0, result.getSortOrder());
        assertFalse(result.getAccepted());
        assertTrue(old.getAccepted());
    }

    @Test
    void valueMayNotContainSeparatorsOrExceedCapacity() {
        var request = input("LEVEL");
        request.setName("A，B");
        assertThrows(BusinessException.class, () -> service.create(request));
        when(dao.selectOne(any())).thenReturn(row("ITEM"));
        when(dao.selectList(any())).thenReturn(Collections.nCopies(20, row("LEVEL")));
        assertThrows(BusinessException.class, () -> service.create(input("LEVEL")));
        verifyNoInteractions(design);
    }

    @Test
    void deniedParentCannotBeUsedToInferChildrenOrWrite() {
        var query = new QualityCriterionQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        query.setParentId(5L);
        when(fields.canView("qualityCriterion","parentId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.page(query));
        assertThrows(BusinessException.class, () -> service.create(input("ITEM")));
        verifyNoInteractions(dao, design);
    }

    @Test
    void revokedNameSuppressesAssociatedLabelAndIdentifier() {
        var row = row("BAD");
        row.setParentId(11L);
        when(dao.selectById(5L)).thenReturn(row);
        when(fields.canView("qualityCriterion","name")).thenReturn(false);
        var result = service.detail(5L);
        assertNull(result.getParentName());
        assertNull(result.getParentId());
        assertNull(result.getName());
        verify(dao, never()).selectList(any());
    }

    @Test
    void disabledParentAndStaleVersionAreRejected() {
        var parent = row("ITEM");
        parent.setDisabledFlag(true);
        when(dao.selectOne(any())).thenReturn(parent);
        assertThrows(BusinessException.class, () -> service.create(input("LEVEL")));
        assertThrows(BusinessException.class, () -> service.status(new QualityCriterionDTO.Status(5L, 0, false)));
        verifyNoInteractions(design);
    }

    @Test
    void activeChildBlocksParentDisableAndStatusRequiresIndependentEdit() {
        when(dao.selectOne(any())).thenReturn(row("ITEM"));
        when(dao.exists(any())).thenReturn(true);
        var request = new QualityCriterionDTO.Status(5L, 1, true);
        assertThrows(BusinessException.class, () -> service.status(request));
        verify(dao).exists(any());
        when(fields.canEdit("qualityCriterion","disabledFlag")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.status(request));
        verify(dao, times(1)).selectOne(any());
    }

    @Test
    void validContentIsCreatedAndDynamicValidationRuns() {
        when(dao.selectOne(any())).thenReturn(row("CRAFT"));
        when(dao.insert(any(QualityCriterionEntity.class))).thenAnswer(call -> {
            call.<QualityCriterionEntity>getArgument(0).setId(9L);
            return 1;
        });
        assertEquals(9L, service.create(input("CONTENT")));
        verify(design).save("qualityCriterion", 9L, null, true);
    }

    @Test
    void selectionRevalidatesVersionActivationAndAcceptedPermission() {
        var source = row("ITEM");
        when(dao.selectById(5L)).thenReturn(source);
        assertThrows(BusinessException.class, () -> service.selection(5L, 2));
        source.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.selection(5L, 1));
        source.setDisabledFlag(false);
        when(fields.canView("qualityCriterion","accepted")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.selection(5L, 1));
        verify(dao, never()).selectList(any());
    }

    @Test
    void validSelectionReturnsProjectAndCurrentLevel() {
        when(dao.selectById(5L)).thenReturn(row("ITEM"));
        var level = row("LEVEL");
        level.setId(9L);
        level.setAccepted(true);
        when(dao.selectList(any())).thenReturn(Collections.singletonList(level));
        var result = service.selection(5L, 1);
        assertEquals(2, result.size());
        assertEquals(5L, result.getFirst().getId());
        assertTrue(result.getLast().getAccepted());
    }

    @Test
    void selectorRejectsCategoryAndOnlyItemsLoadLevels() {
        when(dao.selectById(5L)).thenReturn(row("CATEGORY"), row("BAD"));
        assertThrows(BusinessException.class, () -> service.selection(5L, 1));
        assertEquals("BAD", service.selection(5L, 1).getFirst().getKind());
        verify(dao, never()).selectList(any());
    }

    @Test
    void batchRejectsPartialAndStaleResultsBeforeReturningAnyName() {
        when(dao.selectList(any())).thenReturn(Collections.singletonList(row("ITEM")));
        assertThrows(BusinessException.class, () -> service.verifyItems(Map.of(5L, 1, 6L, 1)));
        assertThrows(BusinessException.class, () -> service.verifyItems(Map.of(5L, 0)));
        assertEquals(Map.of(5L, "A"), service.verifyItems(Map.of(5L, 1)));
        verify(dao, times(3)).selectList(any());
        verifyNoInteractions(design);
    }
}
