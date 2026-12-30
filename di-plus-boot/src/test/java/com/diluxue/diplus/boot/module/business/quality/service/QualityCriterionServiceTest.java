package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.boot.DiPlusApplication;
import com.diluxue.diplus.boot.module.business.quality.constant.CriterionKind;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityCriterionDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.junit.jupiter.api.*;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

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
    @SuppressWarnings("unchecked")
    private final ObjectProvider<QualityCriterionService> self = mock(ObjectProvider.class);
    private final QualityCriterionService service = new QualityCriterionService(dao, fields, design,
            mock(UserService.class), mock(DataChangeLogDao.class), self);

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
        when(self.getObject()).thenReturn(service);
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

    /** 创建指定层级的来源节点。 */
    private static QualityCriterionEntity child(String type, long id, long parent) {
        var child = row(type);
        child.setId(id);
        child.setParentId(parent);
        child.setName("子项" + id);
        return child;
    }

    /** 用传入的顺序模拟预览请求。 */
    private static QualityCriterionDTO copy(Long... ids) {
        var copy = new QualityCriterionDTO();
        copy.setName("新类别");
        copy.setCopyTree(java.util.Arrays.stream(ids).map(id -> new QualityCriterionDTO.Source(id, 1)).toList());
        return copy;
    }

    /** 解析共享关系 SQL -> 核对主上级、数字和字符串形式的其他上级均使用绑定参数。 */
    @Test
    void treeAndConflictReadTheSameRelations() throws Exception {
        var path = "mapper/business/quality/QualityCriterionDao.xml";
        var config = new org.apache.ibatis.session.Configuration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        for (var method : List.of("countChildren", "nameConflict")) {
            var stmt = config.getMappedStatement(QualityCriterionDao.class.getName() + "." + method);
            var sql = stmt.getBoundSql(Map.of("parents", List.of(5L, 6L), "item", row("CONTENT")));
            assertTrue(sql.getSql().contains("c.deleted = 0"));
            assertTrue(sql.getSql().contains("c.parent_id IN"));
            assertTrue(sql.getSql().contains("JSON_OVERLAPS(c.extra_parent_ids"));
            assertEquals(6, sql.getParameterMappings().stream().filter(p -> p.getProperty().startsWith("__frch")).count());
        }
    }

    /** 以模拟连接验证真实事务拦截器，子项重名和撤权都必须回滚根节点。 */
    @Test
    void childFailureRollsBackTheWholeCopy() throws Exception {
        // 代理从生产方法读取事务注解，不连接实际数据库。
        var dataSource = mock(javax.sql.DataSource.class);
        var connection = mock(java.sql.Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenReturn(true);
        when(connection.getTransactionIsolation()).thenReturn(java.sql.Connection.TRANSACTION_READ_COMMITTED);
        var interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(new DataSourceTransactionManager(dataSource));
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var factory = new ProxyFactory(service);
        // 服务同时实现只读引用契约，测试沿用实际按具体类注入的事务代理，确保整树回滚经过原服务。
        factory.setProxyTargetClass(DiPlusApplication.class.getAnnotation(EnableAspectJAutoProxy.class).proxyTargetClass());
        factory.addAdvice(interceptor);
        var proxy = (QualityCriterionService) factory.getProxy();
        when(self.getObject()).thenReturn(proxy);
        var source = List.of(row("CATEGORY"), child("ITEM", 7, 5));
        when(dao.selectList(any())).thenReturn(source);
        when(dao.countChildren(anyList())).thenReturn(1L);
        var parent = row("CATEGORY");
        parent.setId(100L);
        when(dao.selectOne(any())).thenReturn(parent);
        // 第一次模拟子项唯一索引冲突，第二次在根写入后立即撤销名称新增权。
        var revoke = new java.util.concurrent.atomic.AtomicBoolean();
        when(dao.insert(any(QualityCriterionEntity.class))).thenAnswer(call -> {
            QualityCriterionEntity row = call.getArgument(0);
            if (row.getParentId() != null) throw new DuplicateKeyException("重复");
            row.setId(100L);
            if (revoke.get()) when(fields.canEdit("qualityCriterionCreate", "name")).thenReturn(false);
            return 1;
        });
        assertThrows(BusinessException.class, () -> proxy.create(copy(5L, 7L)));
        revoke.set(true);
        assertThrows(BusinessException.class, () -> proxy.create(copy(5L, 7L)));
        verify(dao, times(3)).insert(any(QualityCriterionEntity.class));
        verify(connection, times(2)).rollback();
        verify(connection, never()).commit();
    }

    /** 检查来源完整性 -> 拒绝伪造字段、漏项、版本变化、停用和失权。 */
    @Test
    void treeRequiresCompleteCurrentSourcesAndRights() {
        var root = row("CATEGORY");
        var item = child("ITEM", 8, 5);
        when(dao.selectList(any())).thenReturn(List.of(root, item));
        when(dao.countChildren(anyList())).thenReturn(2L);
        var input = copy(5L, 8L);
        assertThrows(BusinessException.class, () -> service.create(input));
        when(dao.countChildren(anyList())).thenReturn(1L);
        assertThrows(BusinessException.class, () -> service.create(copy(5L, 8L, 8L)));
        assertThrows(BusinessException.class, () -> service.create(copy(8L, 5L)));
        assertThrows(BusinessException.class, () -> service.update(input));
        item.setVersion(2);
        assertThrows(BusinessException.class, () -> service.create(input));
        item.setVersion(1);
        item.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.create(input));
        item.setDisabledFlag(false);
        input.setName(" A ");
        assertThrows(BusinessException.class, () -> service.create(input));
        input.setName("新类别");
        input.setExtensions(Map.of("x", List.of("1")));
        assertThrows(BusinessException.class, () -> service.create(input));
        input.setExtensions(null);
        input.setRemark("夹带");
        assertThrows(BusinessException.class, () -> service.create(input));
        when(fields.canEdit("qualityCriterionCreate", "accepted")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(copy(5L, 8L)));
        verify(dao, never()).insert(any(QualityCriterionEntity.class));
    }

    /** 检查共享关系 -> 拒绝树外上级、回指和跨层。 */
    @Test
    void treeRejectsExternalOrCyclicParents() {
        var content = child("CONTENT", 8, 5);
        var bad = child("BAD", 9, 8);
        when(dao.selectList(any())).thenReturn(List.of(row("CRAFT"), content, bad));
        when(dao.countChildren(anyList())).thenReturn(2L);
        var input = copy(5L, 8L, 9L);
        bad.setExtraParentIds(List.of(6L));
        assertThrows(BusinessException.class, () -> service.create(input));
        bad.setExtraParentIds(List.of(5L));
        assertThrows(BusinessException.class, () -> service.create(input));
        bad.setExtraParentIds(null);
        content.setParentId(9L);
        assertThrows(BusinessException.class, () -> service.create(input));
        content.setParentId(5L);
        when(fields.canView("qualityCriterion", "extraParentIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(input));
        verify(dao, never()).insert(any(QualityCriterionEntity.class));
    }

    /** 重建共享关系 -> 同一不良只写一次，主上级和其他上级均指向新内容。 */
    @Test
    void treeRebuildsSharedLinksOnlyOnce() {
        var bad = child("BAD", 3, 7);
        bad.setExtraParentIds(List.of(8L));
        var source = List.of(bad, row("CRAFT"), child("CONTENT", 7, 5), child("CONTENT", 8, 5));
        var saved = new java.util.ArrayList<QualityCriterionEntity>();
        when(dao.selectList(any())).thenReturn(source).thenReturn(source).thenReturn(source.subList(2, 4));
        when(dao.countChildren(anyList())).thenReturn(3L);
        when(dao.selectOne(any())).thenAnswer(call -> saved.getFirst());
        when(dao.insert(any(QualityCriterionEntity.class))).thenAnswer(call -> {
            QualityCriterionEntity row = call.getArgument(0);
            row.setId(100L + saved.size());
            saved.add(row);
            return 1;
        });
        assertEquals(100L, service.create(copy(5L, 3L, 8L, 7L)));
        assertEquals(4, saved.size());
        assertEquals("新类别", saved.getFirst().getName());
        assertEquals(100L, saved.get(1).getParentId());
        assertEquals(100L, saved.get(2).getParentId());
        assertEquals(101L, saved.getLast().getParentId());
        assertEquals(List.of(102L), saved.getLast().getExtraParentIds());
        verify(self, times(3)).getObject();
    }

    /** 复制理化参数 -> 保留零值、否和备注，排除自动转单默认项。 */
    @Test
    void treePreservesLevelsWithoutReusingPhysicalDefaults() {
        var item = child("ITEM", 7, 5);
        item.setPhysicalType("FABRIC");
        item.setPhysicalMin(BigDecimal.ZERO);
        var level = child("LEVEL", 8, 7);
        level.setAccepted(false);
        level.setSortOrder(0);
        level.setRemark("不合格");
        var source = List.of(row("CATEGORY"), item, level);
        var saved = new java.util.ArrayList<QualityCriterionEntity>();
        when(dao.selectList(any())).thenReturn(source).thenReturn(source).thenReturn(List.of());
        when(dao.countChildren(anyList())).thenReturn(2L);
        when(dao.selectOne(any())).thenAnswer(call -> saved.getLast());
        when(dao.insert(any(QualityCriterionEntity.class))).thenAnswer(call -> {
            QualityCriterionEntity row = call.getArgument(0);
            row.setId(100L + saved.size());
            saved.add(row);
            return 1;
        });
        assertEquals(100L, service.create(copy(5L, 8L, 7L)));
        assertNull(saved.get(1).getPhysicalType());
        assertNull(saved.get(1).getPhysicalMin());
        assertEquals(false, saved.getLast().getAccepted());
        assertEquals(0, saved.getLast().getSortOrder());
        assertEquals("不合格", saved.getLast().getRemark());
    }

    /** 同时加载新增、查看和导出 -> 确认只有真实业务字段可以授权，名称不单列。 */
    @Test
    void extraAndPhysicalColumnsHaveSeparatePermissions() {
        // 实际注册过程会核对 MAP 和 DEFINE 之间的可追溯关系。
        var access = new FieldAccess(QualityCriterionVO.class, QualityCriterionVO.Create.class, QualityCriterionExcelVO.class);
        var keys = access.catalog().stream().map(field -> field.resourceCode() + "." + field.fieldCode()).toList();
        for (var key : List.of("extraParentIds", "physicalType", "physicalMin", "physicalMax")) {
            assertTrue(keys.contains("qualityCriterion." + key));
            assertTrue(keys.contains("qualityCriterionCreate." + key));
        }
        assertFalse(keys.contains("qualityCriterion.extraParentNames"));
    }

    /** 多上级编辑 -> 保留省略值 -> 拒绝重复、同级重名及无权引用。 */
    @Test
    void sharedParentsRequireDistinctActiveRecordsAndTheirOwnRights() {
        // 主上级为 5，其他上级不得重复或跨层。
        var change = input("CONTENT");
        change.setExtraParentIds(List.of(5L));
        assertThrows(BusinessException.class, () -> service.create(change));
        change.setExtraParentIds(List.of(6L, 6L));
        assertThrows(BusinessException.class, () -> service.create(change));
        change.setExtraParentIds(List.of(6L));
        var row = QualityCriterionService.merge(change, null);
        assertEquals(List.of(6L), QualityCriterionService.merge(new QualityCriterionDTO(), row).getExtraParentIds());
        var clear = new QualityCriterionDTO();
        clear.setExtraParentIds(List.of());
        assertNull(QualityCriterionService.merge(clear, row).getExtraParentIds());
        // 模拟上级停用、名称占用和字段撤权，均不允许插入。
        when(dao.selectList(any())).thenReturn(List.of(row("CRAFT")));
        assertThrows(BusinessException.class, () -> service.create(change));
        when(dao.selectList(any())).thenReturn(List.of(row("CRAFT"), row("CRAFT")));
        when(dao.nameConflict(any(), anyList())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(change));
        when(dao.nameConflict(any(), anyList())).thenReturn(false);
        when(fields.canEdit("qualityCriterionCreate", "extraParentIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(change));
        verify(dao, never()).insert(any(QualityCriterionEntity.class));
    }

    /** 撤销其他上级查看 -> 不下发关联名称和标识 -> 停用仍核验真实占用。 */
    @Test
    void sharedParentRevocationHidesLinksButStillPreventsDisable() {
        // 当前内容共享工艺节点 9。
        var content = row("CONTENT");
        content.setExtraParentIds(List.of(9L));
        when(dao.selectById(5L)).thenReturn(content);
        when(fields.canView("qualityCriterion", "extraParentIds")).thenReturn(false);
        var detail = service.detail(5L);
        assertNull(detail.getExtraParentIds());
        assertNull(detail.getExtraParentNames());
        // 停用节点时不能根据当前人的查询权限跳过共享引用。
        var craft = row("CRAFT");
        craft.setId(9L);
        when(dao.selectOne(any())).thenReturn(craft);
        when(dao.extraChildren(9L)).thenReturn(List.of(5L));
        when(dao.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.status(new QualityCriterionDTO.Status(9L, 1, true)));
        verify(dao).exists(argThat(q -> q.getCustomSqlSegment().contains(" OR ") && q.getCustomSqlSegment().contains("id IN")));
    }

    /** 维护物测模板 -> 校验单边和倒置区间 -> 验证清空不影响未提交的项目属性。 */
    @Test
    void physicalIntervalIsOptionalAndSigned() throws Exception {
        // 输入使用和管理端相同的十进制字符串。
        var mapper = new ObjectMapper();
        var input = mapper.readValue("{\"kind\":\"ITEM\",\"name\":\"缩水率\",\"parentId\":\"5\","
                + "\"physicalType\":\"FABRIC\",\"physicalMin\":\"-0.000001\"}", QualityCriterionDTO.class);
        var row = QualityCriterionService.merge(input, null);
        QualityCriterionService.validate(row, CriterionKind.ITEM);
        assertEquals(new BigDecimal("-0.000001"), row.getPhysicalMin());
        // 不允许把模板写入工艺检验内容。
        assertThrows(BusinessException.class, () -> QualityCriterionService.validate(row, CriterionKind.CONTENT));
        row.setPhysicalMax(new BigDecimal("-0.000002"));
        assertThrows(BusinessException.class, () -> QualityCriterionService.validate(row, CriterionKind.ITEM));
        // 清空类别需要同时移除上下限。
        var patch = mapper.readValue("{\"physicalType\":null,\"physicalMin\":null,\"physicalMax\":null}", QualityCriterionDTO.class);
        var cleared = QualityCriterionService.merge(patch, row);
        QualityCriterionService.validate(cleared, CriterionKind.ITEM);
        assertEquals("缩水率", cleared.getName());
        assertNull(cleared.getPhysicalType());
        assertNull(cleared.getPhysicalMin());
        assertNull(cleared.getPhysicalMax());
    }

    /** 模板检索 -> 验证锁、状态、类别和数量限制 -> 禁止重名与撤权后部分带入。 */
    @Test
    void physicalDefaultsRequireAllSourceFieldsAndRejectAmbiguity() {
        // 同一类别的默认项目最多一百项。
        var single = row("ITEM");
        when(dao.selectList(any())).thenReturn(List.of(single));
        assertEquals(List.of(single), service.physicalDefaults(PhysicalType.FABRIC));
        verify(dao).selectList(argThat(q -> q.getCustomSqlSegment().contains("physical_type")
                && q.getCustomSqlSegment().contains("disabled_flag") && q.getCustomSqlSegment().endsWith("LIMIT 101 FOR SHARE")));
        // 跨类别同名时整单拒绝。
        when(dao.selectList(any())).thenReturn(List.of(single, row("ITEM")));
        assertThrows(BusinessException.class, () -> service.physicalDefaults(PhysicalType.ACCESSORY));
        when(dao.selectList(any())).thenReturn(Collections.nCopies(101, single));
        assertThrows(BusinessException.class, () -> service.physicalDefaults(PhysicalType.FINISHED));
        // 缺少上限授权不能通过转单获取界限。
        when(dao.selectList(any())).thenReturn(List.of());
        when(fields.canView("qualityCriterion", "physicalMax")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.physicalDefaults(PhysicalType.FABRIC));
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
