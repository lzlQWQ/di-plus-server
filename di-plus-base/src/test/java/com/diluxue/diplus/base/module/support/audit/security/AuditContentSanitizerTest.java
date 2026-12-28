package com.diluxue.diplus.base.module.support.audit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseBodyAdvice;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditContentSanitizerTest {

    private final AuditContentSanitizer sanitizer = new AuditContentSanitizer(new ObjectMapper());

    /**
     * 执行流程：先构造多字节及转义边界 -> 校验每种预算的预览都能解析 -> 检查坏输入仅有安全占位。
     * @throws Exception 返回内容不是合法 JSON 时测试失败
     */
    @Test
    void previewsStayValidAfterMaskingAndEscaping() throws Exception {
        // 使用独立解析器验证输出无需宽松读取选项。
        ObjectMapper mapper = new ObjectMapper();
        // 数组路径凭据和嵌套明文都不能混入预览。
        var source = Map.of("payload[0].token", "blocked", "api_key", "blocked",
                "data", List.of(Map.of("password", "blocked", "title", "批量📦\n\"\\".repeat(3000))));
        // 从极小上限到生产摘要上限逐个检查。
        for (int size : List.of(1, 2, 20, 35, 128, 4000)) {
            // 经过真实清洗入口后再检查实际长度和解析结果。
            SanitizedContent preview = sanitizer.sanitize(source, AuditSanitizationMode.DEFAULT, size);
            // 不能截成非法 JSON 或退回未脱敏值。
            assertTrue(preview.truncated());
            assertTrue(preview.value().length() <= size);
            assertNotNull(mapper.readTree(preview.value()));
            assertFalse(preview.value().contains("blocked"));
        }
        // 验证结构错误的参数和快照不会直接持久化。
        assertEquals(List.of("{\"unavailable\":true}"), sanitizer.parameterParts("{\"token\":\"blocked\""));
        assertNull(sanitizer.storedJson("invalid blocked", AuditSanitizationMode.DATA_CHANGE));
        assertNull(sanitizer.auditDifference("credentials[2].password", "blocked"));
        // 手动事件不依赖 HTTP 上下文，也不允许明文手机号或损坏的嵌套 JSON 直通。
        assertFalse(sanitizer.storedJson("{\"phone\":\"13812345678\"}", AuditSanitizationMode.DATA_CHANGE).contains("13812345678"));
        assertFalse(sanitizer.auditDifference("rows[2].phone", "13812345678").contains("13812345678"));
        assertFalse(sanitizer.auditDifference("rows", "[{\"privateKey\":\"blocked\"").contains("blocked"));
        assertFalse(AuditContentSanitizer.auditMessage("Authorization: Bearer blocked, \"password\":\"blocked value\"").value().contains("blocked"));
    }

    /**
     * 执行流程：恰好占满 TEXT -> 添加一个多字节字符 -> 检查每片长度与序号 -> 拼回完整脱敏内容。
     * @throws Exception JSON 解析异常时失败
     */
    @Test
    void respectsUtf8LimitAndReassemblesOversizedSingleValues() throws Exception {
        // 连同 JSON 双引号，65535 字节恰好能写入一列。
        String edge = "\"" + "a".repeat(65_533) + "\"";
        // 容量以内仍保持单行，避免额外日志。
        assertEquals(List.of(edge), sanitizer.parameterParts(edge));
        // 构造单一超大值，覆盖备用可逆分割路径。
        String value = "批量📦\n\"\\".repeat(12_000);
        // 生成真实转义后的参数，并加入需要删除的敏感字段。
        ObjectMapper mapper = new ObjectMapper();
        // 持久化侧再次复核敏感键，禁止把原文分片写入。
        List<String> parts = sanitizer.parameterParts(mapper.writeValueAsString(Map.of("data", value, "token", "blocked")));
        // 逐段恢复原 JSON 文本，不能依赖数据表返回顺序。
        StringBuilder content = new StringBuilder();
        // 序号从一开始且不重复。
        int index = 0;
        for (String json : parts) {
            // 按 MySQL TEXT 物理容量校验每个分片。
            assertTrue(json.getBytes(StandardCharsets.UTF_8).length <= 65_535);
            // 所有分片都必须能够独立解析。
            var part = mapper.readTree(json);
            // 检查独立编号和总数。
            assertEquals(++index, part.path("auditPart").asInt());
            assertEquals(parts.size(), part.path("auditParts").asInt());
            // 提取字符串内容后拼接，保留引号、反斜杠、换行与代理对。
            content.append(part.path("fragment").asText());
        }
        // 只恢复安全字段，且原始内容应无损。
        assertEquals(mapper.valueToTree(Map.of("data", value)), mapper.readTree(content.toString()));
    }

    @Test
    void hardRejectsCredentialsEvenWhenNested() {
        String json = sanitizer.sanitize(new Payload("13812345678", "secret-value", new Nested("otp")),
                AuditSanitizationMode.DEFAULT, 2000).value();
        assertTrue(json.contains("13812345678"));
        assertFalse(json.contains("secret-value"));
        assertFalse(json.contains("otp"));
    }

    @Test
    void masksPrivacyFieldsInDataChangeModeAndMarksTruncation() {
        SanitizedContent result = sanitizer.sanitize(new Payload("13812345678", null, null),
                AuditSanitizationMode.DATA_CHANGE, 20);
        assertTrue(result.truncated());
        assertTrue(result.value().contains("phone"));
        assertFalse(result.value().contains("13812345678"));
    }

    @Test
    void sanitizesExceptionCredentialPatterns() {
        SanitizedContent result = sanitizer.sanitizeException("password=abc token:xyz", 200);
        assertFalse(result.value().contains("abc"));
        assertFalse(result.value().contains("xyz"));
    }

    /**
     * 验证 HTTP 默认审计清洗模式移除经纬度参数，而数据变更模式保留非脱敏坐标快照。
     *
     * 执行流程：步骤一 -> 分别在 DEFAULT 与 DATA_CHANGE 模式清洗含经纬度的 Map 与门店快照对象 ->
     * 步骤二 -> 断言 DEFAULT 模式移除经纬度字段，DATA_CHANGE 模式继续保留原始经纬度数值。
     */
    @Test
    void ignoresCoordinatesOnlyInDefaultHttpModeAndPreservesInDataChangeMode() {
        // 构造模拟 HTTP 查询参数 Map（含经纬度与城市编码）
        Map<String, Object> httpParams = Map.of(
                "longitude", new String[]{"119.296494"},
                "latitude", new String[]{"26.074507"},
                "cityCode", new String[]{"350100"}
        );
        // 在 DEFAULT 模式下执行 HTTP 参数清洗
        String defaultJson = sanitizer.sanitize(httpParams, AuditSanitizationMode.DEFAULT, 2000).value();
        assertFalse(defaultJson.contains("longitude"));
        assertFalse(defaultJson.contains("latitude"));
        assertFalse(defaultJson.contains("119.296494"));
        assertFalse(defaultJson.contains("26.074507"));
        assertTrue(defaultJson.contains("350100"));

        // 构造模拟门店数据变更快照对象
        ShopSnapshot snapshot = new ShopSnapshot("测试门店", new BigDecimal("119.296494"), new BigDecimal("26.074507"));
        // 在 DATA_CHANGE 模式下执行数据变更快照清洗
        String dataChangeJson = sanitizer.sanitize(snapshot, AuditSanitizationMode.DATA_CHANGE, 2000).value();
        assertTrue(dataChangeJson.contains("longitude"));
        assertTrue(dataChangeJson.contains("latitude"));
        assertTrue(dataChangeJson.contains("119.296494"));
        assertTrue(dataChangeJson.contains("26.074507"));
    }

    /**
     * 验证顶层集合、ResponseDTO 列表包装、嵌套集合与数组均按真实元素类型应用 @AuditField 脱敏与忽略策略，
     * 且 AuditResponseBodyAdvice 保留原响应数据不改写业务返回。
     *
     * 执行流程：步骤一 -> 构造含收件人敏感信息的地址列表、嵌套包装与数组 ->
     * 步骤二 -> 验证直接清洗列表、ResponseDTO、嵌套结构、数组、空列表与含 null 元素的脱敏结果 ->
     * 步骤三 -> 通过真实 AuditResponseBodyAdvice 验证审计摘要已脱敏且原响应正文保持明文。
     */
    @Test
    void masksAnnotatedFieldsInsideCollectionsArraysAndResponseDtoWithoutMutatingResponse() {
        // 构造两条含真实格式收件人姓名、手机号、详细地址、忽略字段与坐标的地址样本
        AddressSample first = new AddressSample(
                "张三", "13812345678", "福建省福州市鼓楼区", "五四路88号示例大厦12楼",
                "内部隐藏备注", new BigDecimal("119.296494"), new BigDecimal("26.074507")
        );
        AddressSample second = new AddressSample(
                "欧阳建国字", "13987654321", "北京市朝阳区", "建国门外大街1号国贸大厦",
                "不应进入审计", null, null
        );

        // 1. 顶层 List 清洗：确认集合元素的 MASK/IGNORE 与默认模式坐标移除全部生效
        List<AddressSample> list = List.of(first, second);
        String listJson = sanitizer.sanitize(list, AuditSanitizationMode.DEFAULT, 4000).value();
        assertFalse(listJson.contains("张三"));
        assertFalse(listJson.contains("13812345678"));
        assertFalse(listJson.contains("五四路88号示例大厦12楼"));
        assertFalse(listJson.contains("内部隐藏备注"));
        assertFalse(listJson.contains("119.296494"));
        assertFalse(listJson.contains("26.074507"));
        assertFalse(listJson.contains("欧阳建国字"));
        assertFalse(listJson.contains("13987654321"));
        assertFalse(listJson.contains("建国门外大街1号国贸大厦"));
        assertTrue(listJson.contains("福建省福州市鼓楼区"));
        assertTrue(listJson.contains("北京市朝阳区"));
        assertTrue(listJson.contains("****"));

        // 2. 真实 ResponseDTO<List<T>> 及嵌套对象与原生数组清洗
        ResponseDTO<List<AddressSample>> responseDto = ResponseDTO.ok(list);
        String dtoJson = sanitizer.sanitize(responseDto, AuditSanitizationMode.DEFAULT, 4000).value();
        assertFalse(dtoJson.contains("张三"));
        assertFalse(dtoJson.contains("13812345678"));
        assertFalse(dtoJson.contains("五四路88号示例大厦12楼"));
        assertTrue(dtoJson.contains("福建省福州市鼓楼区"));

        NestedCollectionWrapper wrapper = new NestedCollectionWrapper(
                Arrays.asList(first, null),
                new AddressSample[]{second},
                Map.of("primary", first)
        );
        String nestedJson = sanitizer.sanitize(wrapper, AuditSanitizationMode.DEFAULT, 4000).value();
        assertFalse(nestedJson.contains("张三"));
        assertFalse(nestedJson.contains("13812345678"));
        assertFalse(nestedJson.contains("五四路88号示例大厦12楼"));
        assertFalse(nestedJson.contains("欧阳建国字"));
        assertFalse(nestedJson.contains("13987654321"));
        assertFalse(nestedJson.contains("建国门外大街1号国贸大厦"));
        assertTrue(nestedJson.contains("福建省福州市鼓楼区"));
        assertTrue(nestedJson.contains("北京市朝阳区"));

        // 空列表保持合法 JSON 空数组
        assertEquals("[]", sanitizer.sanitize(List.of(), AuditSanitizationMode.DEFAULT, 4000).value());

        // 3. 经真实 AuditResponseBodyAdvice#beforeBodyWrite 回归：原 ResponseDTO 数据不变，审计摘要不含隐私明文
        AuditResponseBodyAdvice advice = new AuditResponseBodyAdvice(sanitizer);
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/user/user/addresses");
        AuditRequestState state = new AuditRequestState("req-address-list", null, null, false, null, null, null, "test");
        servletRequest.setAttribute(AuditRequestState.ATTRIBUTE, state);
        Object returned = advice.beforeBodyWrite(
                responseDto,
                null,
                MediaType.APPLICATION_JSON,
                MappingJackson2HttpMessageConverter.class,
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(new MockHttpServletResponse())
        );
        assertSame(responseDto, returned);
        // 确认原响应对象中的明文收件信息完整保留供本人使用
        assertEquals("张三", responseDto.getData().get(0).contactName());
        assertEquals("13812345678", responseDto.getData().get(0).contactPhone());
        assertEquals("五四路88号示例大厦12楼", responseDto.getData().get(0).detailAddress());
        // 确认审计摘要已脱敏，不含原姓名、手机号、详细地址与经纬度
        assertNotNull(state.getResponseSummary());
        String summary = state.getResponseSummary().dataSummary();
        assertNotNull(summary);
        assertFalse(summary.contains("张三"));
        assertFalse(summary.contains("13812345678"));
        assertFalse(summary.contains("五四路88号示例大厦12楼"));
        assertFalse(summary.contains("119.296494"));
        assertTrue(summary.contains("福建省福州市鼓楼区"));
    }

    /**
     * 验证带 @FieldResource 受控模型在分页响应与 AuditResponseBodyAdvice 采集阶段即受 @AuditField 独立保护。
     *
     * <p>执行流程：步骤一 -> 构造带受控字段的分页 ResponseDTO ->
     * 步骤二 -> 通过 AuditResponseBodyAdvice 生成审计摘要 ->
     * 步骤三 -> 断言摘要保留非受控定位主键、省略或脱敏全部受控字段且原响应明文不变。</p>
     */
    @Test
    void protectsFieldControlledResponseModelsInAuditSummaryBeforeFinalSerialization() {
        ControlledRecord item = new ControlledRecord(
                1001L, "张三", "13812345678", "zhangsan@example.com", List.of(10L, 20L));
        PageResult<ControlledRecord> page = new PageResult<>();
        page.setTotal(1L);
        page.setList(List.of(item));
        ResponseDTO<PageResult<ControlledRecord>> responseDto = ResponseDTO.ok(page);

        AuditResponseBodyAdvice advice = new AuditResponseBodyAdvice(sanitizer);
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/admin/user/page");
        AuditRequestState state = new AuditRequestState("req-controlled-page", null, null, false, null, null, null, "test");
        servletRequest.setAttribute(AuditRequestState.ATTRIBUTE, state);
        Object returned = advice.beforeBodyWrite(
                responseDto,
                null,
                MediaType.APPLICATION_JSON,
                MappingJackson2HttpMessageConverter.class,
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(new MockHttpServletResponse())
        );

        assertSame(responseDto, returned);
        // 原对象明文保留供后续主 ObjectMapper 按当前用户查看权输出。
        assertEquals("张三", item.realName());
        assertEquals("13812345678", item.phone());
        assertNotNull(state.getResponseSummary());
        String summary = state.getResponseSummary().dataSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("1001"));
        assertFalse(summary.contains("张三"));
        assertFalse(summary.contains("13812345678"));
        assertFalse(summary.contains("zhangsan@example.com"));
        assertFalse(summary.contains("roleIdList"));
    }

    record Payload(String phone, String password, Nested nested) {
    }

    record Nested(String captchaCode) {
    }

    record ShopSnapshot(String shopName, BigDecimal longitude, BigDecimal latitude) {
    }

    @FieldResource(value = "auditSample", name = "审计测试", purpose = FieldResource.Purpose.OUTPUT)
    record ControlledRecord(
            @FieldProperty(kind = FieldProperty.Kind.PLAIN) Long id,
            @AuditField(policy = AuditFieldPolicy.IGNORE)
            @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true) String realName,
            @AuditField(policy = AuditFieldPolicy.MASK)
            @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手机号", editable = true) String phone,
            @AuditField(policy = AuditFieldPolicy.IGNORE)
            @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱", editable = true) String email,
            @AuditField(policy = AuditFieldPolicy.IGNORE)
            @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "角色", editable = true) List<Long> roleIdList
    ) {
    }

    record AddressSample(
            @AuditField(policy = AuditFieldPolicy.MASK) String contactName,
            @AuditField(policy = AuditFieldPolicy.MASK) String contactPhone,
            String regionName,
            @AuditField(policy = AuditFieldPolicy.MASK) String detailAddress,
            @AuditField(policy = AuditFieldPolicy.IGNORE) String internalSecret,
            BigDecimal longitude,
            BigDecimal latitude
    ) {
    }

    record NestedCollectionWrapper(
            List<AddressSample> items,
            AddressSample[] backups,
            Map<String, AddressSample> named
    ) {
    }
}
