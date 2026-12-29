package com.diluxue.diplus.base.common.permission;

import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.apiencrypt.advice.DecryptRequestAdvice;
import com.diluxue.diplus.base.module.support.apiencrypt.advice.EncryptResponseAdvice;
import com.diluxue.diplus.base.module.support.apiencrypt.annotation.ApiDecrypt;
import com.diluxue.diplus.base.module.support.apiencrypt.annotation.ApiEncrypt;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.datamasking.DataMasking;
import com.diluxue.diplus.base.module.support.datamasking.DataMaskingTypeEnum;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 字段级权限公共基础设施核心能力单元测试。
 *
 * <p>覆盖启动校验、请求上下文缓存与异常不放行、普通与解密输入过滤、原值合并、
 * 并发输出过滤、加密前过滤以及四个真实 Excel 导出入口。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
class FieldAccessTest {

    /** 合法测试手机号样本。 */
    private static final String VALID_PHONE = "13812345678";

    /** 测试用的超出 JS 安全整数范围的雪花主键。 */
    private static final long SNOWFLAKE_ID = 1933058779095904256L;

    /**
     * 每次测试结束后清理请求线程上下文，防止用例间权限或输入记录相互干扰。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 释放全部线程本地变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 校验来源同步不得部分成功。先向同一接口分别提交无权、只读及合法字段，
     * 再模拟下游收窄与线程复用，确认普通管理端请求仍过滤无权字段。
     *
     * @throws Exception 模拟请求失败
     */
    @Test
    void sourceSyncRejectsUnauthorizedOrInapplicableFieldsBeforeUpdating() throws Exception {
        // 使用实际 MVC 转换器及通用异常处理器，检查绑定失败时控制器没有收到部分数据。
        FieldAccess access = new FieldAccess(SampleVO.class, SampleCreateDTO.class, SampleUpdateDTO.class);
        ObjectMapper mapper = buildPrimaryMapper(access);
        GlobalExceptionHandler errors = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(errors, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));
        TestInputController controller = new TestInputController(access);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new FieldRequestAdvice(access, mapper), errors)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper)).build();
        // 只有已鉴权的应用才能标记当前请求为来源同步。
        assertThrows(BusinessException.class, RequestUtil::markOpenSync);
        RequestUtil.setOpenAccount(2L);
        RequestUtil.markOpenSync();
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "remark", true, true))));
        String mixed = "{\"id\":10,\"note\":\"本次修改\",\"mobile\":null}";
        for (String payload : List.of(mixed, "{\"id\":10,\"enabled\":false}")) {
            mvc.perform(put("/test/sample").contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));
        }
        mvc.perform(put("/test/sample").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":10,\"remark\":\"合法\",\"readOnlyAlias\":1}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        assertNull(controller.lastMerged);
        mvc.perform(put("/test/sample").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":10,\"remark\":\"合法\"}"))
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("合法", controller.lastMerged.getRemark());
        // 业务合并前权限进一步收窄时同样拒绝。
        SampleUpdateDTO submitted = new SampleUpdateDTO();
        submitted.setRemark("后续受限");
        RequestUtil.recordSubmittedProperties(submitted, Set.of("remark"));
        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        assertThrows(BusinessException.class, () -> access.merge(controller.lastOriginal, submitted));
        // 普通页面继续沿用无权字段过滤策略。
        RequestUtil.remove();
        assertFalse(RequestUtil.isOpenSync());
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "remark", true, true))));
        mvc.perform(put("/test/sample").contentType(MediaType.APPLICATION_JSON).content(mixed))
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("本次修改", controller.lastMerged.getRemark());
        assertEquals(VALID_PHONE, controller.lastMerged.getPhone());
    }

    /**
     * 验证启动期严格拒绝漏分类、未知字段、冲突别名及为只读字段声明写入口。
     *
     * <p>执行流程：步骤一 -> 分别构造含上述四类声明缺陷的类型集合 ->
     * 步骤二 -> 断言构造 FieldAccess 均立即抛出 IllegalStateException 阻止启动。</p>
     */
    @Test
    void rejectsInvalidFieldDeclarationsAtStartup() {
        // 漏分类：存在既无 @FieldProperty 也未写入 plain 的实例属性。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(UnclassifiedVO.class));
        // 继承漏分类：子类未对父类字段分类时同样拒绝注册。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(SampleVO.class, InheritedUnclassifiedVO.class));
        // 映射到未在目录中定义的未知业务字段标识。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(SampleVO.class, UnknownMappingVO.class));
        // 同一类型内两个不同属性声明了冲突的 JSON 别名。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(SampleVO.class, ConflictingAliasDTO.class));
        // 为业务声明只读（editable=false）的字段开放编辑写入口。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(SampleVO.class, ReadOnlyWriteDTO.class));
        // 字段标识超出 64 字符上限。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(TooLongCodeVO.class));
        // 排除项必须能在来源目录找到，否则业务专用字段可能被误授权。
        var unknown = new FieldAccess.Variant("sample", "copy", "复用示例", () -> true, Set.of("unknown"));
        assertThrows(IllegalStateException.class, () -> new FieldAccess(List.of(unknown), SampleVO.class));
    }

    /** 排除来源专用字段 -> 模拟过期授权与管理员 -> 核对复用入口拒绝读写，原始目录保持可用。 */
    @Test
    void variantRejectsExcludedFieldsEvenForAdministrators() {
        // 模拟共用视图，但目标业务不提供金额。
        var copy = new FieldAccess.Variant("sample", "copy", "复用示例", () -> true, Set.of("amount"));
        // 共用同一套授权与序列化元数据。
        var access = new FieldAccess(List.of(copy), SampleVO.class);
        // 即使历史授权残留也不能打开目标目录缺失的字段。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("copy", "amount", true, true),
                new UserPermission.FieldGrant("copy", "remark", true, true))));
        assertTrue(access.canEdit("sample", "remark"));
        assertFalse(access.canView("sample", "amount"));
        assertFalse(access.canEdit("sample", "amount"));
        // 超级管理员也只能访问复用后的合法字段，来源目录本身未被修改。
        RequestUtil.setRequestUser(new StubRequestUser(1L, true));
        assertTrue(access.definition("sample", "amount").editable());
        assertFalse(access.canView("sample", "amount"));
        assertFalse(access.canEdit("sample", "amount"));
        assertTrue(access.canView("sample", "remark"));
    }

    /** 指定目标专属金额 -> 切换三个入口 -> 核对管理员、旧授权及错误配置。 */
    @Test
    void exclusiveFieldCanOnlyBeUsedInItsDeclaredVariant() {
        // 一个模型同时承载默认、指定和其他三个入口。
        var active = new AtomicInteger();
        var variants = List.of(
                new FieldAccess.Variant("sample", "first", "第一入口", () -> active.get() == 1),
                new FieldAccess.Variant("sample", "other", "其他入口", () -> active.get() == 2));
        // 共用模型的字段必须保留映射，但只登记指定目标的授权键。
        var access = new FieldAccess(variants, Map.of("first", Set.of("amount")), SampleVO.class);
        assertNull(access.definition("sample", "amount"));
        assertNull(access.definition("other", "amount"));
        assertTrue(access.definition("first", "amount").editable());
        assertEquals(List.of("first"), access.catalog().stream().filter(d -> d.fieldCode().equals("amount"))
                .map(FieldAccess.Definition::resourceCode).toList());
        // 旧授权不能使专属字段回到来源入口。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(new UserPermission.FieldGrant("sample", "amount", true, true))));
        assertFalse(access.canEdit("sample", "amount"));
        // 管理员也只能在目标入口查看和修改。
        RequestUtil.setRequestUser(new StubRequestUser(1L, true));
        for (int index = 0; index <= 2; index++) {
            active.set(index);
            assertEquals(index == 1, access.canView("sample", "amount"));
            assertEquals(index == 1, access.canEdit("sample", "amount"));
            assertTrue(access.canEdit("sample", "remark"));
        }
        // 错误的字段、目标或相互冲突的专属声明均应中止启动。
        assertThrows(IllegalStateException.class, () -> new FieldAccess(variants, Map.of("unknown", Set.of("amount")), SampleVO.class));
        assertThrows(IllegalStateException.class, () -> new FieldAccess(variants, Map.of("first", Set.of("unknown")), SampleVO.class));
        assertThrows(IllegalStateException.class, () -> new FieldAccess(variants,
                Map.of("first", Set.of("amount"), "other", Set.of("amount")), SampleVO.class));
    }

    /** 登记固定及动态人员关联 -> 按字段核对目录与实际查看权 -> 即使是管理员也不能授予关联修改权。 */
    @Test
    void resolvesOnlyRegisteredReadOnlyPersonLinks() {
        // 模拟页面发布的款号人员关联目录，原业务动态字段另有独立的可写定义。
        var access = new FieldAccess(SampleVO.class);
        var fixed = new FieldAccess.Definition("productItemRelated", "本人关联只读·款号", "draftsmanId", "绘图师", false);
        var dynamic = new FieldAccess.Definition("productItemRelated", "本人关联只读·款号", "ext_123", "跟单员", false);
        var business = new FieldAccess.Definition("productItem", "款号", "ext_123", "跟单员", true);
        access.setExtensionDefinitions(() -> List.of(fixed, dynamic, business));
        // 角色及个人授权保存均按目录提供的二元标识回查。
        for (var definition : access.catalog()) {
            assertEquals(definition, access.definition(definition.resourceCode(), definition.fieldCode()));
        }
        // 用户仅获内置人员关联，不应因此获动态关联或原字段的读写权限。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("productItemRelated", "draftsmanId", true, false))));
        assertTrue(access.canView("productItemRelated", "draftsmanId"));
        assertFalse(access.canView("productItemRelated", "ext_123"));
        assertFalse(access.canView("productItem", "ext_123"));
        // 超级管理员也只能查看目录已登记的关联项，原业务字段仍按自身声明可写。
        RequestUtil.setRequestUser(new StubRequestUser(1L, true));
        assertFalse(access.canEdit("productItemRelated", "draftsmanId"));
        assertFalse(access.canEdit("productItemRelated", "ext_123"));
        assertTrue(access.canEdit("productItem", "ext_123"));
        assertFalse(access.canView("productionOrderRelated", "draftsmanId"));
        assertFalse(access.canView("productItemRelated", "unknown"));
        assertFalse(access.canView("productItemRelated", "ext_123_new"));
        // 模拟目录撤销和错误发布，禁止沿用旧关联或将带后缀的可写定义当作关联权限。
        access.setExtensionDefinitions(() -> List.of(
                new FieldAccess.Definition("productItemRelated", "本人关联只读·款号", "draftsmanId", "绘图师", true)));
        assertNull(access.definition("productItemRelated", "ext_123"));
        assertNull(access.definition("productItemRelated", "draftsmanId"));
    }

    /**
     * 验证请求内权限延迟加载复用一次、异常不放行及超级管理员对只读字段的写保护。
     *
     * <p>执行流程：步骤一 -> 绑定计数权限来源并连续多次调用 canView，验证只触发一次读取 ->
     * 步骤二 -> 绑定抛异常的权限来源，验证 canView 与 requireEdit 均原样抛出异常不放行 ->
     * 步骤三 -> 切换超级管理员身份，验证查看全放行、可写字段允许修改而只读字段仍拒绝。</p>
     */
    @Test
    void cachesPermissionPerRequestFailsClosedOnErrorAndGuardsReadOnlyForAdmin() {
        FieldAccess access = new FieldAccess(SampleVO.class, SampleCreateDTO.class, SampleUpdateDTO.class);
        AtomicInteger loads = new AtomicInteger();
        RequestUtil.setPermissionSource(() -> {
            loads.incrementAndGet();
            return permissionOf(List.of(
                    new UserPermission.FieldGrant("sample", "remark", true, true)
            ));
        });

        // 同一请求内多次判断只加载一次权限来源。
        assertTrue(access.canView("sample", "remark"));
        assertFalse(access.canView("sample", "phone"));
        assertTrue(access.canEdit("sample", "remark"));
        assertFalse(access.canEdit("sample", "phone"));
        assertEquals(1, loads.get());

        // 权限来源读取异常不得被捕获放行。
        RequestUtil.setPermissionSource(() -> {
            throw new IllegalStateException("权限存储读取失败");
        });
        assertThrows(IllegalStateException.class, () -> access.canView("sample", "remark"));
        assertThrows(IllegalStateException.class, () -> access.requireEdit("sample", "remark"));

        // 超级管理员可查看全部已登记字段、修改可写字段，但业务只读字段仍禁止修改。
        RequestUtil.remove();
        RequestUtil.setRequestUser(new StubRequestUser(1L, true));
        assertTrue(access.canView("sample", "readOnlyCode"));
        assertTrue(access.canEdit("sample", "remark"));
        BusinessException readOnlyDenied = assertThrows(BusinessException.class,
                () -> access.requireEdit("sample", "readOnlyCode"));
        assertEquals(UserErrorCode.NO_PERMISSION, readOnlyDenied.getErrorCode());
    }

    /**
     * 验证普通与解密两条输入路径、别名重复、未知键、重复键、新增缺权、合并校验与原对象不可变。
     *
     * <p>执行流程：步骤一 -> 核实 DecryptRequestAdvice 优先级高于 FieldRequestAdvice 并装配 MockMvc ->
     * 步骤二 -> 通过普通与解密入口提交合法备注加错误类型无权手机号，确认仅绑定备注并正确记录 submitted ->
     * 步骤三 -> 验证未知键、重复键、多别名重复赋值返回 30001，新增缺必填修改权先返回 30005 ->
     * 步骤四 -> 验证未传、false、0、null、空列表合并覆盖、原对象不变及合法属性非法值报 30001。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void filtersPlainAndDecryptedInputsAndMergesSubmittedValuesSafely() throws Exception {
        // 核对执行顺序：解密必须先于字段权限输入过滤。
        Order decryptOrder = DecryptRequestAdvice.class.getAnnotation(Order.class);
        Order fieldOrder = FieldRequestAdvice.class.getAnnotation(Order.class);
        assertNotNull(decryptOrder);
        assertNotNull(fieldOrder);
        assertTrue(decryptOrder.value() < fieldOrder.value());

        FieldAccess access = new FieldAccess(SampleVO.class, SampleCreateDTO.class, SampleUpdateDTO.class, OtherResourceVO.class);
        ObjectMapper mapper = buildPrimaryMapper(access);
        Base64ApiEncryptService encryptService = new Base64ApiEncryptService();
        DecryptRequestAdvice decryptAdvice = new DecryptRequestAdvice();
        ReflectionTestUtils.setField(decryptAdvice, "apiEncryptService", encryptService);
        ReflectionTestUtils.setField(decryptAdvice, "objectMapper", mapper);

        EncryptResponseAdvice encryptAdvice = new EncryptResponseAdvice();
        ReflectionTestUtils.setField(encryptAdvice, "apiEncryptService", encryptService);
        ReflectionTestUtils.setField(encryptAdvice, "objectMapper", mapper);

        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));

        TestInputController controller = new TestInputController(access);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(decryptAdvice, new FieldRequestAdvice(access, mapper), encryptAdvice, exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // 仅授予 remark 修改权，不授予 phone 修改权。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "remark", true, true)
        )));

        // 1. 普通路径：夹带错误 JSON 类型的无权手机号，仅绑定合法备注。
        String mixedPayload = "{\"id\":\"10\",\"remark\":\"普通备注\",\"phone\":{\"bad\":123}}";
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mixedPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("普通备注", controller.lastMerged.getRemark());
        assertEquals(VALID_PHONE, controller.lastMerged.getPhone());
        assertTrue(controller.lastSubmittedRemark);
        assertFalse(controller.lastSubmittedPhone);
        // 原对象保持完全不变。
        assertEquals("原备注", controller.lastOriginal.getRemark());
        assertEquals(List.of("old"), controller.lastOriginal.getTags());

        // 2. 解密路径：密文内同样夹带错误类型无权手机号，先解密再过滤只绑定备注。
        String encryptedJson = "{\"encryptData\":\"" + encryptService.encrypt(
                "{\"id\":\"10\",\"note\":\"解密别名备注\",\"mobile\":[\"wrong\"]}") + "\"}";
        mockMvc.perform(put("/test/sample/decrypted")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(encryptedJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("解密别名备注", controller.lastMerged.getRemark());
        assertEquals(VALID_PHONE, controller.lastMerged.getPhone());
        assertTrue(controller.lastSubmittedRemark);
        assertFalse(controller.lastSubmittedPhone);

        // 3. 夹带同资源只读/不可写业务字段（即使值为错误类型数组或对象）应被忽略，不影响合法修改。
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"remark\":\"带只读夹带\",\"readOnlyCode\":[\"bad\"],\"aliasField\":{\"bad\":1}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("带只读夹带", controller.lastMerged.getRemark());
        assertEquals(VALID_PHONE, controller.lastMerged.getPhone());

        // 4. 未知键、跨资源键、PLAIN 键、重复键与同属性多别名重复赋值（含只读字段重复/多别名）均返回 30001。
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"unknownKey\":\"x\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"otherSecret\":\"cross-resource\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"otherPlain\":\"plain-key\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"remark\":\"a\",\"remark\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"remark\":\"a\",\"note\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"readOnlyCode\":\"a\",\"readOnlyCode\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"readOnlyCode\":\"a\",\"readOnlyAlias\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 5. 新增缺必要填写权先返回 30005（即使同时夹带同资源只读字段），而非被 @Valid 抢先报 30001。
        mockMvc.perform(post("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remark\":\"仅有备注权\",\"readOnlyCode\":{\"bad\":1}}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        // 新增具备必填修改权且夹带同资源只读字段错误类型时，只读字段被忽略，新增正常绑定成功。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "phone", true, true),
                new UserPermission.FieldGrant("sample", "remark", true, true)
        )));
        mockMvc.perform(post("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13812345678\",\"remark\":\"合法新增\",\"readOnlyCode\":[1,2,3]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // 5. 授予全部可写权限，验证 false、0、null、[] 均被识别为已提交并合并，原对象不变。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "remark", true, true),
                new UserPermission.FieldGrant("sample", "phone", true, true),
                new UserPermission.FieldGrant("sample", "enabled", true, true),
                new UserPermission.FieldGrant("sample", "level", true, true),
                new UserPermission.FieldGrant("sample", "tags", true, true)
        )));
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"enabled\":false,\"level\":0,\"remark\":null,\"tags\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals(Boolean.FALSE, controller.lastMerged.getEnabled());
        assertEquals(0, controller.lastMerged.getLevel());
        assertNull(controller.lastMerged.getRemark());
        assertEquals(List.of(), controller.lastMerged.getTags());
        // 核对原对象字段与原集合均未被篡改。
        assertEquals(Boolean.TRUE, controller.lastOriginal.getEnabled());
        assertEquals(2, controller.lastOriginal.getLevel());
        assertEquals("原备注", controller.lastOriginal.getRemark());
        assertEquals(List.of("old"), controller.lastOriginal.getTags());

        // 6. 有效属性的非法值触发更新组校验返回 30001。
        mockMvc.perform(put("/test/sample")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\",\"phone\":\"12000000000\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 7. 验证加密响应在加密前同样走主 ObjectMapper 的字段权限过滤。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "remark", true, false)
        )));
        String encryptedResponse = mockMvc.perform(get("/test/sample/encrypted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        JsonNode envelope = mapper.readTree(encryptedResponse);
        String decryptedData = encryptService.decrypt(envelope.get("data").asText());
        JsonNode decryptedNode = mapper.readTree(decryptedData);
        assertTrue(decryptedNode.has("id"));
        assertTrue(decryptedNode.has("remark"));
        assertFalse(decryptedNode.has("phone"));
        assertFalse(decryptedNode.has("amount"));
    }

    /**
     * 验证两种权限交替并发序列化同一对象时零串扰，并保留分页、嵌套、别名、脱敏、大数字符串及非受控契约。
     *
     * <p>执行流程：步骤一 -> 使用无参 JsonConfig.customizer 构建主 ObjectMapper 并构造共享受控对象 ->
     * 步骤二 -> 双权限交替并发序列化同一对象并逐次校验结果与原对象不变 ->
     * 步骤三 -> 验证分页、嵌套、别名、脱敏、Long/BigDecimal 字符串及非受控对象输出。</p>
     *
     * @throws Exception 并发或序列化异常时抛出
     */
    @Test
    void serializesSharedObjectConcurrentlyUnderDifferentPermissionsAndPreservesFormatting() throws Exception {
        FieldAccess access = new FieldAccess(SampleVO.class);
        ObjectMapper mapper = buildPrimaryMapper(access);

        SampleVO shared = new SampleVO();
        shared.setId(SNOWFLAKE_ID);
        shared.setRemark("共享备注");
        shared.setPhone(VALID_PHONE);
        shared.setAmount(new BigDecimal("12.30"));
        shared.setSnowflakeRef(SNOWFLAKE_ID);
        shared.setSmallLongRef(42L);
        shared.setReadOnlyCode("RO-01");
        shared.setNullableAlias(null);

        // 并发交替使用两套互斥权限序列化同一共享实例。
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int index = 0; index < 40; index++) {
                boolean viewGroupA = (index % 2 == 0);
                tasks.add(() -> {
                    try {
                        RequestUtil.setPermissionSource(() -> viewGroupA
                                ? permissionOf(List.of(
                                new UserPermission.FieldGrant("sample", "phone", true, false),
                                new UserPermission.FieldGrant("sample", "amount", true, false)))
                                : permissionOf(List.of(
                                new UserPermission.FieldGrant("sample", "remark", true, false),
                                new UserPermission.FieldGrant("sample", "snowflakeRef", true, false),
                                new UserPermission.FieldGrant("sample", "nullableAlias", true, false))));
                        String json = mapper.writeValueAsString(shared);
                        JsonNode node = mapper.readTree(json);
                        // 主键普通字段始终存在且保持字符串格式。
                        assertEquals(String.valueOf(SNOWFLAKE_ID), node.get("id").asText());
                        if (viewGroupA) {
                            // 组 A 可见脱敏手机号与 BigDecimal 字符串，不可见备注与别名。
                            assertTrue(node.has("phone"));
                            assertFalse(node.get("phone").asText().contains("1234"));
                            assertTrue(node.get("amount").isTextual());
                            assertEquals("12.30", node.get("amount").asText());
                            assertFalse(node.has("remark"));
                            assertFalse(node.has("aliasField"));
                            assertFalse(node.has("snowflakeRef"));
                        } else {
                            // 组 B 可见备注、超安全整数 Long 字符串及保留空值策略的别名字段，不可见手机号与金额。
                            assertEquals("共享备注", node.get("remark").asText());
                            assertTrue(node.get("snowflakeRef").isTextual());
                            assertEquals(String.valueOf(SNOWFLAKE_ID), node.get("snowflakeRef").asText());
                            assertTrue(node.has("aliasField"));
                            assertTrue(node.get("aliasField").isNull());
                            assertFalse(node.has("phone"));
                            assertFalse(node.has("amount"));
                        }
                        return null;
                    } finally {
                        RequestUtil.remove();
                    }
                });
            }
            for (Future<Void> future : pool.invokeAll(tasks)) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        // 确认并发序列化从未修改共享对象本身。
        assertEquals(VALID_PHONE, shared.getPhone());
        assertEquals("共享备注", shared.getRemark());

        // 验证分页与嵌套对象中的受控字段同步生效，且未登记普通对象不受影响。
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                new UserPermission.FieldGrant("sample", "smallLongRef", true, false)
        )));
        PageResult<SampleVO> page = new PageResult<>();
        page.setTotal(1L);
        page.setList(List.of(shared));
        NestedContainer container = new NestedContainer(page, new UncontrolledPayload("保留明文", new BigDecimal("88.50")));
        JsonNode nestedNode = mapper.readTree(mapper.writeValueAsString(container));
        JsonNode itemNode = nestedNode.get("page").get("list").get(0);
        assertEquals(String.valueOf(SNOWFLAKE_ID), itemNode.get("id").asText());
        assertEquals(42L, itemNode.get("smallLongRef").asLong());
        assertFalse(itemNode.has("phone"));
        assertFalse(itemNode.has("remark"));
        // 非受控对象保持原契约完整输出。
        assertEquals("保留明文", nestedNode.get("uncontrolled").get("label").asText());
        assertEquals("88.50", nestedNode.get("uncontrolled").get("price").asText());
    }

    /**
     * 验证四个真实 Excel 导出入口均按查看权裁剪列名与单元格，并在会话失效、无可见列与空数据时不写文件流。
     *
     * <p>执行流程：步骤一 -> 注册导出表头并授予姓名与金额查看权（隐藏手机号） ->
     * 步骤二 -> 逐一调用四个真实导出方法并读回 XSSFWorkbook 断言表头列名、单元格值与会话复核次数 ->
     * 步骤三 -> 分别验证无可见列报 30005、空数据报 30002、会话失效中止均无文件流且无下载头 ->
     * 步骤四 -> 验证未登记普通导出表头保持原行为。</p>
     *
     * @throws Exception POI 或导出失败时抛出
     */
    @Test
    void filtersAllFourExcelExportMethodsAndBlocksEmptyOrNoVisibleColumnsWithoutWritingStream() throws Exception {
        FieldAccess access = new FieldAccess(SampleVO.class, SampleExportVO.class);
        SampleExportVO row = new SampleExportVO();
        row.setRemark("导出备注");
        row.setPhone(VALID_PHONE);
        row.setAmount("199.00");

        try (FieldAccess.Scope ignored = access.activate()) {
            AtomicInteger verifyCount = new AtomicInteger();
            RequestUtil.setSessionVerifier(verifyCount::incrementAndGet);
            RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                    new UserPermission.FieldGrant("sample", "remark", true, false),
                    new UserPermission.FieldGrant("sample", "amount", true, false)
            )));

            // 1. 逐一验证四个真实导出入口的列名与单元格值，确认手机号列已彻底裁剪。
            assertFilteredWorkbook(exportWith(1, SampleExportVO.class, List.of(row)));
            assertFilteredWorkbook(exportWith(2, SampleExportVO.class, List.of(row)));
            assertFilteredWorkbook(exportWith(3, SampleExportVO.class, List.of(row)));
            assertFilteredWorkbook(exportWith(4, SampleExportVO.class, List.of(row)));
            assertEquals(4, verifyCount.get());

            // 2. 空数据：四个入口均抛 DATA_NOT_EXIST 且不设置下载头、不写入任何字节。
            for (int mode = 1; mode <= 4; mode++) {
                int currentMode = mode;
                MockHttpServletResponse response = new MockHttpServletResponse();
                BusinessException emptyError = assertThrows(BusinessException.class,
                        () -> invokeExport(currentMode, response, SampleExportVO.class, List.of()));
                assertEquals(UserErrorCode.DATA_NOT_EXIST, emptyError.getErrorCode());
                assertEquals(0, response.getContentAsByteArray().length);
                assertNull(response.getHeader("Content-Disposition"));
            }

            // 3. 无可见列：四个入口均抛 NO_PERMISSION(30005) 且不写文件流。
            RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
            for (int mode = 1; mode <= 4; mode++) {
                int currentMode = mode;
                MockHttpServletResponse response = new MockHttpServletResponse();
                BusinessException noPermission = assertThrows(BusinessException.class,
                        () -> invokeExport(currentMode, response, SampleExportVO.class, List.of(row)));
                assertEquals(UserErrorCode.NO_PERMISSION, noPermission.getErrorCode());
                assertEquals(0, response.getContentAsByteArray().length);
                assertNull(response.getHeader("Content-Disposition"));
            }

            // 4. 会话复核失败：开流前即中止，不写任何字节也不设下载头。
            RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                    new UserPermission.FieldGrant("sample", "remark", true, false)
            )));
            RequestUtil.setSessionVerifier(() -> {
                throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
            });
            MockHttpServletResponse revokedResponse = new MockHttpServletResponse();
            BusinessException sessionExpired = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(revokedResponse, "revoked.xlsx", "sheet", SampleExportVO.class, List.of(row)));
            assertEquals(UserErrorCode.LOGIN_STATE_INVALID, sessionExpired.getErrorCode());
            assertEquals(0, revokedResponse.getContentAsByteArray().length);
            assertNull(revokedResponse.getHeader("Content-Disposition"));

            // 5. 未登记导出表头保持原用法，不触发受控过滤或会话复核拦截。
            UncontrolledExportVO plainRow = new UncontrolledExportVO();
            plainRow.setTitle("未受控标题");
            MockHttpServletResponse plainResponse = new MockHttpServletResponse();
            ExcelUtil.exportExcel(plainResponse, "plain.xlsx", "sheet", UncontrolledExportVO.class, List.of(plainRow));
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(plainResponse.getContentAsByteArray()))) {
                Sheet sheet = workbook.getSheetAt(0);
                assertEquals("标题", sheet.getRow(0).getCell(0).getStringCellValue());
                assertEquals("未受控标题", sheet.getRow(1).getCell(0).getStringCellValue());
            }
        }
    }

    /**
     * 验证动态有序列导出按请求顺序重排可见列、裁剪隐藏列、以文件基础名作页签名，并拦截非法列与未登记模型。
     *
     * <p>执行流程：步骤一 -> 授予备注与金额查看权（隐藏手机号）并请求交换列序 [amount, phone, remark] ->
     * 步骤二 -> 读回工作簿验证页签名、列数、表头顺序与对应单元格同步移动且不含手机号 ->
     * 步骤三 -> 分别验证未知列、重复列、全隐藏列、空列、空数据、会话失效与未登记模型均不写流、不设下载头。</p>
     *
     * @throws Exception POI 或导出失败时抛出
     */
    @Test
    void exportsDynamicOrderedColumnsAndRejectsInvalidColumnRequestsWithoutWritingStream() throws Exception {
        FieldAccess access = new FieldAccess(SampleVO.class, SampleExportVO.class);
        SampleExportVO row = new SampleExportVO();
        row.setRemark("导出备注");
        row.setPhone(VALID_PHONE);
        row.setAmount("199.00");

        try (FieldAccess.Scope ignored = access.activate()) {
            // 统计受控动态列导出触发的会话复核次数。
            AtomicInteger verifyCount = new AtomicInteger();
            RequestUtil.setSessionVerifier(verifyCount::incrementAndGet);
            RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                    new UserPermission.FieldGrant("sample", "remark", true, false),
                    new UserPermission.FieldGrant("sample", "amount", true, false)
            )));

            // 1. 交换金额与备注顺序并夹带无权查看的手机号列，验证隐藏列被裁剪且表头与单元格同步交换。
            MockHttpServletResponse reorderedResponse = new MockHttpServletResponse();
            ExcelUtil.exportExcel(reorderedResponse, "往来单位导出.xlsx", SampleExportVO.class,
                    List.of(row), List.of("amount", "phone", "remark"));
            assertEquals(1, verifyCount.get());
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(reorderedResponse.getContentAsByteArray()))) {
                assertEquals("往来单位导出", workbook.getSheetName(0));
                Sheet sheet = workbook.getSheetAt(0);
                Row header = sheet.getRow(0);
                Row firstData = sheet.getRow(1);
                assertEquals(2, header.getPhysicalNumberOfCells());
                assertEquals("金额", header.getCell(0).getStringCellValue());
                assertEquals("备注", header.getCell(1).getStringCellValue());
                assertEquals(2, firstData.getPhysicalNumberOfCells());
                assertEquals("199.00", firstData.getCell(0).getStringCellValue());
                assertEquals("导出备注", firstData.getCell(1).getStringCellValue());
            }

            // 2. 未知列键报 PARAM_ERROR(30001) 且不写流。
            MockHttpServletResponse unknownResponse = new MockHttpServletResponse();
            BusinessException unknownError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(unknownResponse, "bad.xlsx", SampleExportVO.class,
                            List.of(row), List.of("remark", "unknownCol")));
            assertEquals(UserErrorCode.PARAM_ERROR, unknownError.getErrorCode());
            assertEquals(0, unknownResponse.getContentAsByteArray().length);
            assertNull(unknownResponse.getHeader("Content-Disposition"));

            // 3. 重复列键报 PARAM_ERROR(30001) 且不写流。
            MockHttpServletResponse dupResponse = new MockHttpServletResponse();
            BusinessException dupError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(dupResponse, "dup.xlsx", SampleExportVO.class,
                            List.of(row), List.of("remark", "remark")));
            assertEquals(UserErrorCode.PARAM_ERROR, dupError.getErrorCode());
            assertEquals(0, dupResponse.getContentAsByteArray().length);
            assertNull(dupResponse.getHeader("Content-Disposition"));

            // 4. 仅请求无查看权的列或空列集合均报 NO_PERMISSION(30005) 且不写流。
            MockHttpServletResponse hiddenOnlyResponse = new MockHttpServletResponse();
            BusinessException hiddenOnlyError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(hiddenOnlyResponse, "hidden.xlsx", SampleExportVO.class,
                            List.of(row), List.of("phone")));
            assertEquals(UserErrorCode.NO_PERMISSION, hiddenOnlyError.getErrorCode());
            assertEquals(0, hiddenOnlyResponse.getContentAsByteArray().length);
            assertNull(hiddenOnlyResponse.getHeader("Content-Disposition"));

            MockHttpServletResponse emptyColumnsResponse = new MockHttpServletResponse();
            BusinessException emptyColumnsError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(emptyColumnsResponse, "empty-col.xlsx", SampleExportVO.class,
                            List.of(row), List.of()));
            assertEquals(UserErrorCode.NO_PERMISSION, emptyColumnsError.getErrorCode());
            assertEquals(0, emptyColumnsResponse.getContentAsByteArray().length);
            assertNull(emptyColumnsResponse.getHeader("Content-Disposition"));

            // 5. 空数据报 DATA_NOT_EXIST(30002) 且不写流。
            MockHttpServletResponse emptyDataResponse = new MockHttpServletResponse();
            BusinessException emptyDataError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(emptyDataResponse, "empty-data.xlsx", SampleExportVO.class,
                            List.of(), List.of("remark")));
            assertEquals(UserErrorCode.DATA_NOT_EXIST, emptyDataError.getErrorCode());
            assertEquals(0, emptyDataResponse.getContentAsByteArray().length);
            assertNull(emptyDataResponse.getHeader("Content-Disposition"));

            // 6. 未登记受控表头调用动态列重载报 PARAM_ERROR(30001) 且不写流。
            UncontrolledExportVO plainRow = new UncontrolledExportVO();
            plainRow.setTitle("未受控标题");
            MockHttpServletResponse unregisteredResponse = new MockHttpServletResponse();
            BusinessException unregisteredError = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(unregisteredResponse, "unregistered.xlsx", UncontrolledExportVO.class,
                            List.of(plainRow), List.of("title")));
            assertEquals(UserErrorCode.PARAM_ERROR, unregisteredError.getErrorCode());
            assertEquals(0, unregisteredResponse.getContentAsByteArray().length);
            assertNull(unregisteredResponse.getHeader("Content-Disposition"));

            // 7. 会话失效时动态列导出立即中止，不写任何字节也不设下载头。
            RequestUtil.setSessionVerifier(() -> {
                throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
            });
            MockHttpServletResponse revokedResponse = new MockHttpServletResponse();
            BusinessException sessionExpired = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(revokedResponse, "revoked.xlsx", SampleExportVO.class,
                            List.of(row), List.of("remark")));
            assertEquals(UserErrorCode.LOGIN_STATE_INVALID, sessionExpired.getErrorCode());
            assertEquals(0, revokedResponse.getContentAsByteArray().length);
            assertNull(revokedResponse.getHeader("Content-Disposition"));
        }
    }

    /**
     * 使用无参 JsonConfig.customizer 构建主 ObjectMapper，并绑定测试注册表。
     *
     * <p>执行流程：步骤一 -> 构造 JsonConfig 并注入 FieldAccess ->
     * 步骤二 -> 通过 Jackson2ObjectMapperBuilder 应用无参 customizer 并返回 ObjectMapper。</p>
     *
     * @param access 测试字段权限注册表
     * @return 与生产配置一致的主 ObjectMapper
     */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig config = new JsonConfig();
        ReflectionTestUtils.setField(config, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        config.customizer().customize(builder);
        return builder.build();
    }

    /**
     * 构造仅包含指定字段授权集合的测试 UserPermission。
     *
     * <p>执行流程：步骤一 -> 创建 UserPermission 实例并写入字段授权列表后返回。</p>
     *
     * @param grants 字段授权项列表
     * @return 权限对象
     */
    private static UserPermission permissionOf(List<UserPermission.FieldGrant> grants) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(grants);
        return permission;
    }

    /**
     * 按编号执行四个真实 ExcelUtil 导出方法并返回生成的字节数组。
     *
     * <p>执行流程：步骤一 -> 创建模拟响应 -> 步骤二 -> 调用目标导出方法 -> 步骤三 -> 返回响应字节。</p>
     *
     * @param mode 导出方法序号（1~4）
     * @param head 导出表头类型
     * @param data 导出数据
     * @return 工作簿字节数组
     * @throws Exception 导出异常时抛出
     */
    private static byte[] exportWith(int mode, Class<?> head, List<?> data) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        invokeExport(mode, response, head, data);
        return response.getContentAsByteArray();
    }

    /**
     * 按序号分发调用四个真实 ExcelUtil 导出入口。
     *
     * <p>执行流程：步骤一 -> 根据序号分别调用普通、自适应列宽、水印或水印加自适应列宽导出。</p>
     *
     * @param mode     导出方法序号（1~4）
     * @param response 模拟 HTTP 响应
     * @param head     导出表头类型
     * @param data     待导出数据
     * @throws Exception 导出失败时抛出
     */
    private static void invokeExport(int mode, MockHttpServletResponse response, Class<?> head, List<?> data) throws Exception {
        switch (mode) {
            case 1 -> ExcelUtil.exportExcel(response, "test.xlsx", "数据", head, data);
            case 2 -> ExcelUtil.exportExcelWithAutoWidth(response, "test.xlsx", "数据", head, data);
            case 3 -> ExcelUtil.exportExcelWithWatermark(response, "test.xlsx", "数据", head, data, "测试水印");
            case 4 -> ExcelUtil.exportExcelWithWatermarkAndAutoWidth(response, "test.xlsx", "数据", head, data, "测试水印");
            default -> throw new IllegalArgumentException("未知导出模式：" + mode);
        }
    }

    /**
     * 使用 POI 读回工作簿并断言仅保留了可见列“备注”与“金额”，完全排除无权的“手机号”。
     *
     * <p>执行流程：步骤一 -> 解析 XLSX 字节流读取首张工作表 ->
     * 步骤二 -> 断言表头恰有两列（备注、金额）且首行单元格值严格匹配且不含手机号。</p>
     *
     * @param bytes 导出的 XLSX 文件字节
     * @throws Exception POI 解析失败时抛出
     */
    private static void assertFilteredWorkbook(byte[] bytes) throws Exception {
        assertTrue(bytes.length > 0);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            Row firstData = sheet.getRow(1);
            assertEquals(2, header.getPhysicalNumberOfCells());
            assertEquals("备注", header.getCell(0).getStringCellValue());
            assertEquals("金额", header.getCell(1).getStringCellValue());
            assertEquals(2, firstData.getPhysicalNumberOfCells());
            assertEquals("导出备注", firstData.getCell(0).getStringCellValue());
            assertEquals("199.00", firstData.getCell(1).getStringCellValue());
        }
    }

    /** 仅用于测试输入与加密响应链路的局部控制器。 */
    @RestController
    static class TestInputController {

        private final FieldAccess fieldAccess;
        private SampleUpdateDTO lastOriginal;
        private SampleUpdateDTO lastMerged;
        private boolean lastSubmittedRemark;
        private boolean lastSubmittedPhone;

        TestInputController(FieldAccess fieldAccess) {
            this.fieldAccess = fieldAccess;
        }

        @PostMapping("/test/sample")
        public ResponseDTO<String> create(@Valid @RequestBody SampleCreateDTO input) {
            return ResponseDTO.ok(input.getPhone());
        }

        @PutMapping("/test/sample")
        public ResponseDTO<String> update(@Valid @RequestBody SampleUpdateDTO input) {
            return mergeAndRecord(input);
        }

        @PutMapping("/test/sample/decrypted")
        @ApiDecrypt
        public ResponseDTO<String> updateDecrypted(@Valid @RequestBody SampleUpdateDTO input) {
            return mergeAndRecord(input);
        }

        @GetMapping("/test/sample/encrypted")
        @ApiEncrypt
        public ResponseDTO<SampleVO> encryptedOutput() {
            SampleVO vo = new SampleVO();
            vo.setId(SNOWFLAKE_ID);
            vo.setRemark("可见备注");
            vo.setPhone(VALID_PHONE);
            vo.setAmount(new BigDecimal("50.00"));
            return ResponseDTO.ok(vo);
        }

        private ResponseDTO<String> mergeAndRecord(SampleUpdateDTO input) {
            SampleUpdateDTO original = new SampleUpdateDTO();
            original.setId(10L);
            original.setRemark("原备注");
            original.setPhone(VALID_PHONE);
            original.setEnabled(Boolean.TRUE);
            original.setLevel(2);
            original.setTags(new ArrayList<>(List.of("old")));
            this.lastOriginal = original;
            this.lastSubmittedRemark = fieldAccess.submitted(input, "remark");
            this.lastSubmittedPhone = fieldAccess.submitted(input, "phone");
            this.lastMerged = fieldAccess.merge(original, input);
            return ResponseDTO.ok();
        }
    }

    /** 使用 Base64 模拟接口加解密的轻量测试替身。 */
    static class Base64ApiEncryptService implements ApiEncryptService {

        @Override
        public String encrypt(String data) {
            return Base64.getEncoder().encodeToString(data.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public String decrypt(String data) {
            return new String(Base64.getDecoder().decode(data), StandardCharsets.UTF_8);
        }
    }

    /** 测试用请求用户实现。 */
    record StubRequestUser(Long id, Boolean administratorFlag) implements RequestUser {

        @Override
        public Long getId() {
            return id;
        }

        @Override
        public String getUserName() {
            return "测试用户";
        }

        @Override
        public UserTypeEnum getUserType() {
            return UserTypeEnum.ADMIN_USER;
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "JUnit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return administratorFlag;
        }
    }

    /** 合法的测试主视图，覆盖可写、只读、脱敏、别名、Long 与 BigDecimal。 */
    @Data
    @FieldResource(value = "sample", name = "测试资源", purpose = FieldResource.Purpose.OUTPUT)
    static class SampleVO {

        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 1)
        private String remark;

        @DataMasking(DataMaskingTypeEnum.PHONE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手机号", editable = true, order = 2)
        private String phone;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = true, order = 3)
        private BigDecimal amount;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "雪花引用", editable = false, order = 4)
        private Long snowflakeRef;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "短长整型", editable = false, order = 5)
        private Long smallLongRef;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用", editable = true, order = 6)
        private Boolean enabled;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级", editable = true, order = 7)
        private Integer level;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标签", editable = true, order = 8)
        private List<String> tags;

        @JsonProperty("aliasField")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可空别名", editable = false, order = 9)
        private String nullableAlias;

        @JsonAlias({"readOnlyAlias"})
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "只读编码", editable = false, order = 10)
        private String readOnlyCode;
    }

    /** 其他业务资源视图，用于验证写入口忽略只读字段时不混入跨资源键或 PLAIN 键。 */
    @Data
    @FieldResource(value = "otherResource", name = "其他资源", purpose = FieldResource.Purpose.OUTPUT)
    static class OtherResourceVO {

        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private String otherPlain;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他字段", editable = false)
        private String otherSecret;
    }

    /** 测试用新增输入 DTO。 */
    @Data
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.CREATE)
    static class SampleCreateDTO {

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        private String phone;

        @Size(max = 50, message = "备注过长")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;
    }

    /** 测试用编辑输入 DTO，含别名与更新校验组。 */
    @Data
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.UPDATE)
    static class SampleUpdateDTO {

        @NotNull(message = "ID不能为空")
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        @JsonAlias({"note"})
        @Size(max = 50, message = "备注过长", groups = FieldAccess.Update.class)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;

        @JsonAlias({"mobile"})
        @NotBlank(message = "手机号不能为空", groups = FieldAccess.Update.class)
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确", groups = FieldAccess.Update.class)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String phone;

        @NotNull(message = "启用状态不能为空", groups = FieldAccess.Update.class)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Boolean enabled;

        @NotNull(message = "等级不能为空", groups = FieldAccess.Update.class)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Integer level;

        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private List<String> tags;
    }

    /** 测试用受控导出表头模型。 */
    @Data
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.EXPORT)
    static class SampleExportVO {

        @ExcelProperty(value = "备注", index = 0)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;

        @ExcelProperty(value = "手机号", index = 1)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String phone;

        @ExcelProperty(value = "金额", index = 2)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String amount;
    }

    /** 未接入字段权限的普通导出表头模型。 */
    @Data
    static class UncontrolledExportVO {

        @ExcelProperty("标题")
        private String title;
    }

    /** 用于验证分页嵌套与未受控响应共存的容器模型。 */
    record NestedContainer(PageResult<SampleVO> page, UncontrolledPayload uncontrolled) {
    }

    /** 未接入字段权限的普通响应模型。 */
    record UncontrolledPayload(String label, BigDecimal price) {
    }

    /** 启动失败用例：存在漏分类字段。 */
    @FieldResource(value = "bad1", name = "坏资源1", purpose = FieldResource.Purpose.OUTPUT)
    static class UnclassifiedVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true)
        private String name;
        private String forgottenField;
    }

    /** 父类含未分类字段的基类。 */
    static class PlainBase {
        private Long baseId;
    }

    /** 启动失败用例：继承父类字段未在 plain 声明也无 @FieldProperty。 */
    @EqualsAndHashCode(callSuper = true)
    @Data
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.OUTPUT)
    static class InheritedUnclassifiedVO extends PlainBase {
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;
    }

    /** 启动失败用例：映射到未知业务字段。 */
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.OUTPUT)
    static class UnknownMappingVO {
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "notExistsField")
        private String remark;
    }

    /** 启动失败用例：两个属性声明了冲突别名。 */
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.UPDATE)
    static class ConflictingAliasDTO {
        @JsonAlias({"dupKey"})
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;

        @JsonAlias({"dupKey"})
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String phone;
    }

    /** 启动失败用例：为只读业务字段声明了更新写入口。 */
    @FieldResource(value = "sample", purpose = FieldResource.Purpose.UPDATE)
    static class ReadOnlyWriteDTO {
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String readOnlyCode;
    }

    /** 启动失败用例：字段标识超过 64 个字符。 */
    @FieldResource(value = "badLen", name = "超长测试", purpose = FieldResource.Purpose.OUTPUT)
    static class TooLongCodeVO {
        @FieldProperty(
                kind = FieldProperty.Kind.DEFINE,
                value = "a1234567890123456789012345678901234567890123456789012345678901234",
                name = "超长字段"
        )
        private String field;
    }
    @Test
    void protectedHeaderMissingFromRegistryNeverOpensStream() {
        try (FieldAccess.Scope ignored = new FieldAccess(SampleVO.class).activate()) {
            for (int mode = 1; mode <= 4; mode++) {
                int entry = mode;
                var response = new MockHttpServletResponse();
                BusinessException denied = assertThrows(BusinessException.class,
                        () -> invokeExport(entry, response, SampleExportVO.class, List.of(new SampleExportVO())));
                assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
                assertNull(response.getHeader("Content-Disposition"));
                assertEquals(0, response.getContentAsByteArray().length);
            }
        }
    }
}
