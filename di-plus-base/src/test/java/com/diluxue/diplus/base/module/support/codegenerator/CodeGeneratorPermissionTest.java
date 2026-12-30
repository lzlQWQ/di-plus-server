package com.diluxue.diplus.base.module.support.codegenerator;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeBasic;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeDelete;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.service.CodeGeneratorTemplateService;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.MenuVariableService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 核对实际生成的后端注解、菜单 SQL 和两种前端语言使用同一组权限。
 *
 * @author Codex
 * @since 2026/11/10
 */
class CodeGeneratorPermissionTest {

    /** 生产配置使用的 JSON 转换工具，保证测试走真实持久化配置的读取过程。 */
    private final JsonUtil json = new JsonUtil(new LegacyJsonConfig().legacyJsonMapper());

    /**
     * 覆盖前端语言、增改开关和四种删除配置的权限一致性。
     *
     * 执行流程：构建配置并初始化真实生成入口 -> 分别渲染 Controller、SQL 和列表 ->
     * 核对权限集合及按钮 -> 开启增改时核对动态保存权限，关闭时核对列表不引用表单。
     *
     * @param language 本次配置的前端语言
     * @param writeEnabled 是否开启新增和修改
     * @param deletion 关闭删除或单删、批删、两种删除
     */
    @ParameterizedTest
    @CsvSource({
            "js, true, None", "js, true, Single", "js, true, Batch", "js, true, SingleAndBatch",
            "js, false, None", "js, false, Single", "js, false, Batch", "js, false, SingleAndBatch",
            "ts, true, None", "ts, true, Single", "ts, true, Batch", "ts, true, SingleAndBatch",
            "ts, false, None", "ts, false, Single", "ts, false, Batch", "ts, false, SingleAndBatch"
    })
    void rendersMatchingPermissions(String language, boolean writeEnabled, String deletion) {
        // 每个组合都从序列化后的配置进入生产生成服务，不直接拼装模板变量。
        CodeGeneratorConfigEntity config = config(language, writeEnabled, deletion);
        // 使用无数据库依赖的正式模板服务。
        CodeGeneratorTemplateService templates = templates();
        // 后端实际输出作为本次权限对照的基准。
        String controller = templates.generate("sample_record", "java/controller/Controller.java", config);
        // 写接口按配置裁剪，每个实际生成的写操作都要防连点，分页查询不加提交锁。
        long writes = Pattern.compile("@(?:Post|Put|Delete)Mapping").matcher(controller).results().count();
        assertEquals(writes, Pattern.compile("@RepeatSubmit").matcher(controller).results().count());
        assertEquals(writes, Pattern.compile("@RepeatSubmit\\s+@Operation\\([^\\n]+\\)\\s+@(?:Post|Put|Delete)Mapping")
                .matcher(controller).results().count());
        // 全只读配置无需防重依赖，写接口必须引用项目实际使用的注解。
        assertEquals(writes > 0, controller.contains("import " + RepeatSubmit.class.getName() + ";"));
        // SQL 与前端分别经过各自的变量服务及正式 Velocity 模板。
        String sql = templates.generate("sample_record", "sql/Menu.sql", config);
        // 列表包含顶部操作、详情与自动查询入口。
        String list = templates.generate("sample_record", language + "/list.vue", config);
        assertTrue(list.contains("TABLE_ID_CONST.GENERATED['sample/sample-record'] ?? null"));
        assertFalse(list.contains(":table-id=\"null\""));
        // 修改权限在详情窗口内部生效，禁用增改时不生成表单。
        String form = writeEnabled ? templates.generate("sample_record", language + "/form.vue", config) : "";
        // 从注解独立取出实际权限，不能用生成器的提取方法自证。
        Set<String> backendPermissions = Pattern.compile("@SaCheckPermission\\(value = \"([^\"]+)\"")
                .matcher(controller).results().map(match -> match.group(1)).collect(Collectors.toCollection(LinkedHashSet::new));
        // 按钮 SQL 必须同时设置相同的接口权限和前端权限。
        Set<String> sqlPermissions = Pattern.compile("1, '([^']+)', '\\1', @page_menu_id")
                .matcher(sql).results().map(match -> match.group(1)).collect(Collectors.toSet());
        // 当前配置的所有接口权限都应出现在菜单和前端产物中，不生成额外权限。
        assertEquals(backendPermissions, sqlPermissions);
        assertEquals(backendPermissions, Pattern.compile("'((?:sample:sampleRecord):[^']+)'")
                .matcher(list + form).results().map(match -> match.group(1)).collect(Collectors.toSet()));
        // 同权限的单删、批删只创建一个菜单按钮。
        assertEquals(backendPermissions.size(), Pattern.compile("VALUES \\(@button_menu_id_\\d+, '")
                .matcher(sql).results().count());
        // 查询表单、刷新工具和分页都隐藏在查询权限后，自动挂载同样先判断权限。
        assertTrue(list.contains("v-if=\"$privilege('sample:sampleRecord:query')\""));
        assertTrue(list.contains("if (!userStore.hasPermission('sample:sampleRecord:query'))"));
        assertTrue(list.indexOf("if (!userStore.hasPermission('sample:sampleRecord:query'))")
                < list.indexOf("await sampleRecordApi.queryPage(queryForm)"));
        assertTrue(list.contains("onMounted(queryData)"));
        // 核对禁用功能的入口确实被裁剪，不留下未替换的权限变量。
        assertFalse(list.contains("${permissions"));
        assertEquals(writeEnabled, list.contains("@click=\"showForm()\""));
        assertFalse(list.contains("showForm(list.single)"));
        assertFalse(list.contains(">编辑</a-button>"));
        assertEquals(!"None".equals(deletion) && !"Batch".equals(deletion), list.contains("@click=\"onDelete\""));
        assertEquals(!"None".equals(deletion) && !"Single".equals(deletion), list.contains("@click=\"confirmBatchDelete\""));
        // 即使禁用写操作，也要允许查询用户定位记录并打开只读详情，操作列不能重新出现。
        assertEquals(!writeEnabled, list.contains("<RecordPreview :list=\"list\""));
        assertEquals(writeEnabled, list.contains("open: row => formRef.value?.show(row)"));
        // 详情与单删共用勾选优先的唯一目标，不能退回其他定位行。
        assertTrue(list.contains(":disabled=\"locked || !list.single\" @click=\"list.single && list.open(list.single)\""));
        assertFalse(list.contains("@click=\"list.open()\""));
        assertTrue(list.contains("v-bind=\"list.table\""));
        assertFalse(list.contains("title: '操作'"));
        assertFalse(list.contains("class=\"table-operate\""));
        // 关闭增改后，列表不得引用表单组件，且后端不应输出写入权限。
        if (!writeEnabled) {
            // 只读页的详情面板不引用增改表单。
            assertFalse(list.contains("from './form.vue'"));
            assertFalse(list.contains("<SampleRecordForm"));
            assertFalse(controller.contains("sample:sampleRecord:add"));
            assertFalse(controller.contains("sample:sampleRecord:update"));
        } else {
            // 查询权限即可看详情。增改和提交入口须随当前主键及热更新权限重新判断。
            assertTrue(list.contains(":navigation=\"list.navigation\""));
            assertTrue(form.contains("rowData ? !rowData.id : !userStore.hasPermission('sample:sampleRecord:add')"));
            assertTrue(form.contains("const readOnly = computed(() => !active() || !userStore.hasPermission(form.id ? 'sample:sampleRecord:update' : 'sample:sampleRecord:add'))"));
            assertTrue(form.contains("<a-form v-if=\"!readOnly\""));
            assertTrue(form.contains("<a-button v-if=\"!readOnly\""));
            assertTrue(form.contains("watch([active, readOnly]"));
            assertTrue(form.contains("column.title && !column.hidden && column.visible !== false"));
            assertTrue(form.contains("<slot name=\"value\""));
            assertTrue(form.contains("if (!userStore.hasPermission(form.id ? 'sample:sampleRecord:update' : 'sample:sampleRecord:add')) return;"));
            assertFalse(form.contains("v-privilege="));
            assertFalse(form.contains("${permissions"));
            // 共用侧栏负责脏数据关闭确认，校验前进入提交锁，列表切行前先保护表单。
            assertTrue(form.contains("<RecordPanel"));
            assertTrue(form.contains(":dirty=\"dirty\""));
            assertTrue(form.contains("saving.value = true;"));
            assertTrue(form.indexOf("saving.value = true;") < form.indexOf("await formRef.value.validateFields()"));
            assertTrue(form.contains(":draft=\"form\""));
            assertTrue(form.contains(":change-labels=\"changeLabels\""));
            assertTrue(form.contains(":save-changes=\"readOnly || blocked ? undefined : onSubmit\""));
            assertTrue(form.contains("if (!response.data) {"));
            assertTrue(form.indexOf("return;", form.indexOf("if (!response.data) {")) < form.indexOf("message.success('保存成功')"));
            assertFalse(form.substring(form.indexOf("} catch (error)")).contains("onClose()"));
            assertTrue(list.contains("beforeLeave: row =>"));
            assertTrue(list.contains("if (!(await formRef.value.requestClose())) return false;"));
            assertTrue(list.contains("await pendingRefresh;"));
        }
        // 单删和批删分别采用自己对应的后端方法权限。
        if (!"None".equals(deletion)) {
            // SQL 权限已与后端匹配，此处检查真实删除按钮带有权限控制。
            assertTrue(list.contains("v-privilege=\"'sample:sampleRecord:delete'\""));
        }
    }

    /**
     * 验证权限提取保留后端任意完整权限，且按权限而不是动作去重。
     *
     * 执行流程：渲染真实 Controller -> 将权限改成另一套实际注解值 ->
     * 提取并核对新权限及按钮数量；再移除注解，检查生成明确失败。
     */
    @Test
    @SuppressWarnings("unchecked")
    void followsControllerAnnotationsAndRejectsMissingPermissions() {
        // 真实模板覆盖泛型返回值、无参数映射、路径变量和两个删除方法。
        String controller = templates().generate("sample_record", "java/controller/Controller.java", config("ts", true, "SingleAndBatch"));
        // 模拟后端模板调整权限前缀和动作值，生成器不能恢复成旧后缀规则。
        String changed = controller.replace("sample:sampleRecord:query", "other:records:read")
                .replace("sample:sampleRecord:add", "other:records:create")
                .replace("sample:sampleRecord:update", "other:records:write")
                .replace("sample:sampleRecord:delete", "other:records:remove");
        // 使用生产提取入口核对后端注解修改是否原样传递。
        Map<String, Object> variables = new MenuVariableService().resolvePermissions(changed);
        // 前端动作通过方法名引用权限，不依赖权限后缀内容。
        Map<String, String> permissions = (Map<String, String>) variables.get("permissions");
        // 两个删除方法保持各自的映射，菜单只保留一条相同权限。
        assertEquals("other:records:read", permissions.get("queryPage"));
        assertEquals("other:records:create", permissions.get("add"));
        assertEquals("other:records:write", permissions.get("update"));
        assertEquals("other:records:remove", permissions.get("delete"));
        assertEquals("other:records:remove", permissions.get("batchDelete"));
        assertEquals(4, ((Iterable<?>) variables.get("menuButtonList")).spliterator().getExactSizeIfKnown());
        // 两个删除端点改用不同权限后，必须分别保留并生成两个菜单按钮。
        Map<String, Object> separateDelete = new MenuVariableService().resolvePermissions(
                changed.replaceFirst("other:records:remove", "other:records:bulkRemove"));
        // Controller 中批删位于单删之前，只修改首次出现的批删注解。
        Map<String, String> separatePermissions = (Map<String, String>) separateDelete.get("permissions");
        // 前端单删和批删通过方法名各取所需权限，不能合并成统一删除后缀。
        assertEquals("other:records:bulkRemove", separatePermissions.get("batchDelete"));
        assertEquals("other:records:remove", separatePermissions.get("delete"));
        assertEquals(5, ((Iterable<?>) separateDelete.get("menuButtonList")).spliterator().getExactSizeIfKnown());
        // 模板少了注解时不允许只生成部分权限并继续输出页面。
        assertThrows(BusinessException.class, () -> new MenuVariableService().resolvePermissions(
                changed.replace("@SaCheckPermission(value = \"other:records:read\", type = \"admin\")", "")));
    }

    /**
     * 创建不启动 Spring 和外部服务的生产模板入口。
     *
     * 执行流程：建立服务 -> 注入生产 JSON 工具 -> 注册全部模板 -> 返回。
     *
     * @return 可直接预览生成物的模板服务
     */
    private CodeGeneratorTemplateService templates() {
        // 模板服务只需要配置转换工具，不访问真实数据库。
        CodeGeneratorTemplateService templates = new CodeGeneratorTemplateService();
        // 注入与线上一致的 JSON Mapper。
        ReflectionTestUtils.setField(templates, "jsonUtil", json);
        // 使用生产模板注册表，防止测试遗漏实际调用链。
        templates.init();
        return templates;
    }

    /**
     * 建立只含主键的最小生成配置。
     *
     * 执行流程：配置命名及主键 -> 设置增改和删除开关 -> 将各分区序列化为保存格式。
     *
     * @param language 前端模板语言
     * @param writeEnabled 是否支持增改
     * @param deletion 删除方式，None 表示关闭
     * @return 可供真实生成入口读取的配置
     */
    private CodeGeneratorConfigEntity config(String language, boolean writeEnabled, String deletion) {
        // 固定命名和日期，使不同配置组合只改变功能开关。
        CodeBasic basic = new CodeBasic();
        // 新命名模型将模块与功能类分开填写。
        basic.setModuleName("sample");
        basic.setJavaClassName("SampleRecord");
        basic.setJavaPackageName("com.diluxue.diplus.boot.module.business");
        basic.setDescription("权限示例");
        basic.setFrontAuthor("Codex");
        basic.setBackendAuthor("Codex");
        basic.setFrontLanguage(language);
        basic.setFrontDate(LocalDateTime.of(2026, 11, 10, 0, 0));
        basic.setBackendDate(LocalDateTime.of(2026, 11, 10, 0, 0));
        // 主键用于生成单删参数和表单新增、编辑状态。
        CodeField id = new CodeField();
        // 只设置模板必需的字段元数据，避免无关业务列影响权限断言。
        id.setColumnName("id");
        id.setColumnComment("主键");
        id.setFieldName("id");
        id.setLabel("编号");
        id.setJavaType("Long");
        id.setJsType("string");
        id.setDataType("bigint");
        id.setPrimaryKeyFlag(true);
        id.setAutoIncreaseFlag(false);
        // 每种测试组合单独决定是否保留新增和修改接口。
        CodeInsertAndUpdate write = new CodeInsertAndUpdate();
        // 空业务字段足以验证权限，表单主键由模板统一生成。
        write.setIsSupportInsertAndUpdate(writeEnabled);
        write.setWidth(85);
        write.setCountPerLine(1);
        write.setFieldList(List.of());
        // 关闭删除时也保留合法删除类型，模拟用户取消功能勾选后的配置。
        CodeDelete delete = new CodeDelete();
        // 删除开关和类型分别控制后端及前端单删、批删的实际输出。
        delete.setIsSupportDelete(!"None".equals(deletion));
        delete.setDeleteEnum("None".equals(deletion) ? "SingleAndBatch" : deletion);
        delete.setIsPhysicallyDeleted(false);
        // 通过真实序列化数据进入生成流程，避免测试绕过配置解析。
        return CodeGeneratorConfigEntity.builder().tableName("sample_record")
                .basic(json.toJson(basic)).fields(json.toJson(List.of(id)))
                .insertAndUpdate(json.toJson(write)).deleteInfo(json.toJson(delete))
                .queryFields("[]").tableFields("[]").build();
    }
}
