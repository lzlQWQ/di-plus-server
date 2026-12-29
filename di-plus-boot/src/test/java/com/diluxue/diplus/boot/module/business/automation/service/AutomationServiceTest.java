package com.diluxue.diplus.boot.module.business.automation.service;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.dao.AutomationDao;
import com.diluxue.diplus.boot.module.business.automation.domain.dto.AutomationUpdateDTO;
import com.diluxue.diplus.boot.module.business.automation.domain.dto.AutomationUpdateDTO.Change;
import com.diluxue.diplus.boot.module.business.automation.domain.entity.AutomationEntity;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.automation.service.impl.AutomationServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证执行权限隔离、引用校验和整批保存原子性。只使用内存中的模拟持久化层。
 * @author Codex
 * @since 2026/12/28
 */
class AutomationServiceTest {
    private static final Key<Boolean> CREATE = Key.flag("generateDoc", "测试", "生成", "生成草稿");
    private static final Key<Boolean> APPROVE = Key.flag("approveDoc", "测试", "审核", "自动审核").requires(CREATE);
    private static final Key<String> MODE = Key.choice("chooseMode", "测试", "模式", "后缀",
            List.of(new Option("4", "编码"), new Option("5", "序号")));
    private static final Key<BigDecimal> PRICE = Key.decimal("maxRate", "测试", "比例", "百分比", BigDecimal.ZERO)
            .range("0", "100", "2").zeroDisables();
    private final AutomationRegistry registry = new AutomationRegistry(List.of(() -> List.of(CREATE, APPROVE, MODE, PRICE)));
    private final AutomationDao dao = mock(AutomationDao.class);
    private final ObjectMapper json = new ObjectMapper();
    private final AutomationStore store = new AutomationStore(dao, registry, json);
    private final AutomationEntity row = new AutomationEntity();
    private final FieldAccess fields = new FieldAccess();
    private final AutomationService service = new AutomationServiceImpl(registry, store, mock(AutomationReferences.class), fields);
    private MockedStatic<StpAdminUtil> actions;

    @BeforeEach
    void prepare() {
        row.setSettings("{}");
        row.setVersion(1);
        when(dao.current(anyBoolean(), anyBoolean())).thenReturn(row);
        when(dao.save(any())).thenReturn(1);
        fields.setExtensionDefinitions(registry::definitions);
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(23L);
        RequestUtil.setRequestUser(actor);
        actions = mockStatic(StpAdminUtil.class);
        actions.when(() -> StpAdminUtil.hasPermission("automation:query")).thenReturn(true);
        actions.when(() -> StpAdminUtil.hasPermission("automation:toggle")).thenReturn(true);
    }

    @AfterEach
    void clear() {
        actions.close();
        RequestUtil.remove();
    }

    /** 按字段分别模拟授权。 */
    private void grant(boolean editable, Key<?>... keys) {
        var permission = new UserPermission();
        permission.setFieldPermissions(List.of(keys).stream().map(key -> {
            var grant = new UserPermission.FieldGrant();
            grant.setResourceCode("automation");
            grant.setFieldCode(key.field());
            grant.setCanView(true);
            grant.setCanEdit(editable);
            return grant;
        }).toList());
        RequestUtil.setPermissionSource(() -> permission);
    }

    @Test
    void defaultsAndExecutionDoNotImplyManagementAccess() {
        assertFalse(service.get(CREATE));
        assertEquals("4", service.get(MODE));
        assertNull(Key.reference("warehouseId", "仓库", "仓库", "选仓").parse(""));
        assertTrue(service.queryDetail().items().isEmpty());
        assertThrows(BusinessException.class, () -> service.update(input(new Change("generateDoc", "true"))));
        RequestUtil.setOpenAccount(55L);
        assertThrows(BusinessException.class, service::queryDetail);
        assertFalse(service.get(APPROVE));
        verify(dao, never()).save(any());
    }

    @Test
    void unknownOrDuplicateKeysCannotEnterRegistry() {
        var duplicate = Key.flag("generateDoc", "其他", "生成", "同名");
        assertThrows(IllegalStateException.class, () -> service.get(duplicate));
        assertThrows(IllegalStateException.class, () -> new AutomationRegistry(List.of(() -> List.of(CREATE, duplicate))));
        assertThrows(IllegalStateException.class, () -> new AutomationRegistry(List.of(() -> List.of(APPROVE))));
    }

    @Test
    void allBusinessPoliciesHaveUniqueKeysAndClosedDefaults() throws ReflectiveOperationException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(AutomationService.Policies.class));
        var policies = new ArrayList<AutomationService.Policies>();
        for (var bean : scanner.findCandidateComponents("com.diluxue.diplus.boot.module.business")) {
            var type = Class.forName(bean.getBeanClassName()).asSubclass(AutomationService.Policies.class);
            assertTrue(AnnotatedElementUtils.hasAnnotation(type, Component.class), type.getName());
            policies.add(instantiatePolicy(type));
        }
        var all = new AutomationRegistry(policies);
        assertFalse(all.entries().isEmpty());
        assertEquals(all.entries().size(), all.definitions().size());
        for (var policy : policies) {
            var type = policy.getClass();
            verifyConstants(all, type);
            if (type.isMemberClass()) verifyConstants(all, type.getEnclosingClass());
        }
        fields.setExtensionDefinitions(all::definitions);
        for (var key : all.entries().values()) {
            if (key.type() == AutomationService.Type.BOOLEAN) assertEquals("false", key.defaultValue());
            assertTrue(key.field().length() <= 64);
            var field = fields.definition(AutomationRegistry.RESOURCE, key.field());
            assertNotNull(field, key.code());
            assertTrue(field.editable(), key.code());
            assertEquals(key.group() + " · " + key.title(), field.fieldName());
            assertFalse(fields.canView(AutomationRegistry.RESOURCE, key.field()), key.code());
            for (var parent : key.dependencies()) {
                assertTrue(all.referencesOf(key).containsAll(all.referencesOf(parent)), key.code());
                Object initial = parent.parse(parent.defaultValue());
                if (initial == null || Boolean.FALSE.equals(initial) || "".equals(initial)) {
                    var incomplete = new AutomationStore.State(1, Map.of(key.code(), "true"));
                    assertThrows(BusinessException.class, () -> store.parse(incomplete, key), key.code());
                }
            }
        }
    }

    /** 允许保存时延迟复核业务资料。注册阶段不得构造或调用依赖配置目录的业务服务。 */
    private AutomationService.Policies instantiatePolicy(Class<? extends AutomationService.Policies> type)
            throws ReflectiveOperationException {
        var constructors = type.getConstructors();
        assertEquals(1, constructors.length, type.getName());
        var constructor = constructors[0];
        var parameters = constructor.getParameters();
        var args = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            assertTrue(parameters[i].isAnnotationPresent(Lazy.class), type.getName());
            args[i] = mock(parameters[i].getType());
        }
        var policy = type.cast(constructor.newInstance(args));
        policy.keys();
        if (args.length > 0) verifyNoInteractions(args);
        return policy;
    }

    /** 业务新增常量却漏写 keys() 时也必须失败，覆盖分期比例、款名段等成组键。 */
    private void verifyConstants(AutomationRegistry all, Class<?> type) throws IllegalAccessException {
        for (var field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) continue;
            if (field.getType() != Key.class && !List.class.isAssignableFrom(field.getType())) continue;
            assertTrue(field.trySetAccessible(), field::getName);
            Object value = field.get(null);
            if (value instanceof Key<?> key) all.requireRegistered(key);
            if (value instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Key<?> key) all.requireRegistered(key);
                }
            }
        }
    }

    @Test
    void crossGroupSwitchRequiresItsWholeChainAndProtectsHiddenChildren() {
        var automatic = Key.flag("confirmOnCreate", "用料", "自动确认", "仅新增").requires(APPROVE);
        var catalog = new AutomationRegistry(List.of(() -> List.of(CREATE, APPROVE), () -> List.of(automatic)));
        fields.setExtensionDefinitions(catalog::definitions);
        var api = new AutomationServiceImpl(catalog, new AutomationStore(dao, catalog, json),
                mock(AutomationReferences.class), fields);
        grant(true, automatic, APPROVE, CREATE);
        var top = new Change(automatic.code(), "true");
        var middle = new Change(APPROVE.code(), "true");
        assertThrows(BusinessException.class, () -> api.update(input(top, middle)));
        var enabled = api.update(input(top, middle, new Change(CREATE.code(), "true")));
        assertEquals(2, enabled.version());
        var captured = ArgumentCaptor.forClass(AutomationEntity.class);
        verify(dao).save(captured.capture());
        row.setSettings(captured.getValue().getSettings());
        grant(true, APPROVE, CREATE);
        assertEquals(2, api.queryDetail().items().size());
        assertThrows(BusinessException.class, () -> api.update(input(new Change(APPROVE.code(), "false"))));
        verify(dao).save(any());
        grant(true, automatic, APPROVE, CREATE);
        var disabled = api.update(input(new Change(CREATE.code(), "false"), new Change(APPROVE.code(), "false"),
                new Change(automatic.code(), "false")));
        assertTrue(disabled.items().stream().allMatch(item -> "false".equals(item.value())));
    }

    @Test
    void zeroDisabledSettingsCannotBypassToggleAuthorization() {
        grant(true, PRICE);
        actions.when(() -> StpAdminUtil.hasPermission("automation:update")).thenReturn(true);
        actions.when(() -> StpAdminUtil.hasPermission("automation:toggle")).thenReturn(false);
        assertFalse(service.queryDetail().items().get(0).editable());
        assertThrows(BusinessException.class, () -> service.update(input(new Change("maxRate", "2.5"))));
        verify(dao, never()).save(any());
    }

    @Test
    void hiddenOrReadonlyKeysCannotBeChanged() {
        grant(false, APPROVE);
        var item = service.queryDetail().items().get(0);
        assertEquals(APPROVE.code(), item.code());
        assertTrue(item.requires().isEmpty());
        assertFalse(item.editable());
        assertThrows(BusinessException.class, () -> service.update(input(new Change("approveDoc", "true"))));
        assertThrows(BusinessException.class, () -> service.update(input(new Change("generateDoc", "true"))));
        verify(dao, never()).save(any());
    }

    @Test
    void mixedRequestRequiresBothActionsAndValidDependency() {
        grant(true, CREATE, APPROVE, MODE);
        var change = input(new Change("generateDoc", "true"), new Change("chooseMode", "5"));
        assertThrows(BusinessException.class, () -> service.update(change));
        assertThrows(BusinessException.class, () -> service.update(input(new Change("approveDoc", "true"))));
        assertThrows(BusinessException.class, () -> service.update(input(
                new Change("generateDoc", "true"), new Change("generateDoc", "false"))));
        verify(dao, never()).save(any());
        actions.when(() -> StpAdminUtil.hasPermission("automation:update")).thenReturn(true);
        assertEquals(2, service.update(change).version());
    }

    @Test
    void updateIsOrderIndependentAndPreservesOtherValues() throws Exception {
        grant(true, CREATE, APPROVE);
        row.setSettings("{\"chooseMode\":\"5\",\"futureKey\":\"retained\"}");
        var saved = service.update(input(new Change("approveDoc", "true"), new Change("generateDoc", "true")));
        assertEquals(2, saved.version());
        assertEquals(2, saved.items().size());
        var captured = ArgumentCaptor.forClass(AutomationEntity.class);
        verify(dao).save(captured.capture());
        var settings = json.readTree(captured.getValue().getSettings());
        assertEquals("5", settings.get("chooseMode").textValue());
        assertEquals("retained", settings.get("futureKey").textValue());
        assertEquals("true", settings.get("approveDoc").textValue());
        assertEquals(23L, captured.getValue().getUpdateBy());
        assertEquals("5", store.snapshot(1L).get("ext_chooseMode"));
        assertFalse(store.snapshot(1L).containsKey("futureKey"));
    }

    @Test
    void downstreamEnableRechecksWarehouseAndDisablingRemainsPossibleAfterScopeLoss() {
        var warehouse = Key.reference("receiveWarehouseId", "收货", "收货仓库", "选仓");
        var receipt = Key.flag("receipt", "收货", "生成", "生成收货").requiredValue(warehouse);
        var approve = Key.flag("checkReceipt", "收货", "审核", "审核收货").requires(receipt);
        var post = Key.flag("postReceipt", "收货", "过账", "收货过账").requires(approve);
        var catalog = new AutomationRegistry(List.of(() -> List.of(warehouse, receipt, approve, post)));
        var reference = mock(AutomationReferences.class);
        var choices = new AutomationReferences.Choices(List.of(new Option("1", "甲仓")), List.of());
        when(reference.choices(false)).thenReturn(choices);
        fields.setExtensionDefinitions(catalog::definitions);
        var api = new AutomationServiceImpl(catalog, new AutomationStore(dao, catalog, json), reference, fields);
        row.setSettings("{\"receiveWarehouseId\":\"1\",\"receipt\":\"true\",\"checkReceipt\":\"true\"}");
        var enable = input(new Change("postReceipt", "true"));
        grant(true, post);
        assertFalse(api.queryDetail().items().getFirst().editable());
        assertThrows(BusinessException.class, () -> api.update(enable));
        verify(dao, never()).save(any());
        verify(reference).lockRoot();

        grant(true, warehouse, post);
        assertEquals(2, api.update(enable).version());
        verify(reference).validate(eq(warehouse), any(), eq(choices));
        when(reference.choices(false)).thenReturn(new AutomationReferences.Choices(List.of(), List.of()));
        assertThrows(BusinessException.class, () -> api.update(enable));
        row.setSettings("{\"receiveWarehouseId\":\"1\",\"receipt\":\"true\",\"checkReceipt\":\"true\",\"postReceipt\":\"true\"}");
        assertTrue(api.queryDetail().items().getFirst().editable());
        var disabled = api.update(input(new Change("postReceipt", "false")));
        assertFalse(disabled.items().getFirst().editable());
        verify(dao, times(2)).save(any());
    }

    @Test
    void decimalFormattingDoesNotCreateFalseChangesOrBypassScale() throws Exception {
        grant(true, PRICE, CREATE);
        actions.when(() -> StpAdminUtil.hasPermission("automation:update")).thenReturn(true);
        var equivalent = new Change("maxRate", "0.00");
        assertThrows(BusinessException.class, () -> service.update(input(equivalent)));
        assertThrows(BusinessException.class, () -> service.update(input(new Change("maxRate", "0.000"))));
        verify(dao, never()).save(any());
        service.update(input(equivalent, new Change("generateDoc", "true")));
        var captured = ArgumentCaptor.forClass(AutomationEntity.class);
        verify(dao).save(captured.capture());
        assertFalse(json.readTree(captured.getValue().getSettings()).has("maxRate"));
    }

    @Test
    void staleSubmissionAndConcurrentSaveFailClosed() {
        grant(true, CREATE);
        var change = new Change("generateDoc", "true");
        assertThrows(BusinessException.class, () -> service.update(new AutomationUpdateDTO(2, List.of(change))));
        verify(dao, never()).save(any());
        when(dao.save(any())).thenReturn(0);
        assertThrows(BusinessException.class, () -> service.update(input(change)));
    }

    @Test
    void malformedSettingsNeverFallBackToDefaults() {
        assertThrows(IllegalArgumentException.class, () -> PRICE.parse("100.01"));
        assertThrows(IllegalArgumentException.class, () -> PRICE.parse("1.001"));
        assertThrows(IllegalArgumentException.class, () -> PRICE.parse("1e1"));
        assertThrows(IllegalArgumentException.class, () -> MODE.parse("6"));
        assertThrows(IllegalArgumentException.class, () -> CREATE.parse("1"));
        row.setSettings("{\"generateDoc\":true}");
        assertThrows(BusinessException.class, () -> service.get(CREATE));
        row.setSettings("{\"approveDoc\":\"true\"}");
        assertThrows(BusinessException.class, () -> service.get(APPROVE));
        row.setSettings("{\"chooseMode\":\"6\"}");
        assertThrows(BusinessException.class, () -> service.get(MODE));
    }

    @Test
    void activeBusinessTransactionUsesSharedRead() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertFalse(service.get(CREATE));
            verify(dao).current(false, true);
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void rejectUnknownWarehouseAndMismatchedLocationBeforeLoadingEntity() {
        var warehouse = Key.reference("warehouseId", "启用", "仓库", "指定仓库");
        var bin = Key.location("binId", "启用", "库位", "指定库位", warehouse);
        var choices = new AutomationReferences.Choices(List.of(new Option("1", "第一仓")),
                List.of(new Option("8", "其他仓库位", "2")));
        var references = new AutomationReferences(mock(BasicWarehouseDao.class), mock(BasicLocationDao.class), null, fields);
        var state = new AutomationStore.State(1, Map.of("warehouseId", "1", "binId", "8"));
        assertFalse(choices.contains(warehouse, "9"));
        assertThrows(BusinessException.class, () -> references.validate(bin, state, choices));
    }

    @Test
    void referencesProtectWarehouseAndLocationIncludingImplicitOwner() {
        var warehouse = Key.reference("warehouseId", "启用", "仓库", "指定仓库");
        var bin = Key.location("binId", "启用", "库位", "指定库位", warehouse);
        var keys = new AutomationRegistry(List.of(() -> List.of(warehouse, bin)));
        var locations = mock(BasicLocationDao.class);
        var guard = new AutomationReferenceGuard(store, keys, locations);
        row.setSettings("{\"warehouseId\":\"11\"}");
        assertThrows(BusinessException.class, () -> guard.requireUnusedWarehouse(11L));
        guard.requireUnusedLocation(11L);
        var location = new BasicLocationEntity();
        location.setWarehouseId(3L);
        when(locations.shareByIds(List.of(11L))).thenReturn(List.of(location));
        row.setSettings("{\"binId\":\"11\"}");
        assertThrows(BusinessException.class, () -> guard.requireUnusedLocation(11L));
        assertThrows(BusinessException.class, () -> guard.requireUnusedWarehouse(3L));
        guard.requireUnusedWarehouse(11L);
        row.setSettings("{}");
        guard.requireUnusedLocation(11L);
        guard.requireUnusedWarehouse(3L);
    }

    private AutomationUpdateDTO input(Change... changes) {
        return new AutomationUpdateDTO(1, List.of(changes));
    }
}
