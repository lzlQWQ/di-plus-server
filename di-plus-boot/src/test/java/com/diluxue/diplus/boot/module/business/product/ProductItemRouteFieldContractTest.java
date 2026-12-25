package com.diluxue.diplus.boot.module.business.product;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.route.controller.admin.ProductItemRouteController;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteAuditDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteCopyDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteRowDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteSaveDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.query.ProductItemRouteItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 款工艺路线字段权限生产契约、JSON 序列化及控制器安全注解测试。
 *
 * <p>复用生产 {@link MvcConfig#fieldAccess()} 与主 {@link ObjectMapper}，验证 {@code productItemRoute}
 * 资源注册零冲突与目录精确计数（19 可改 + 7 只读）、无权字段整键省略、{@code Long}/{@code BigDecimal}
 * 字符串序列化（含 10 位高精度汇率）、{@code colorIds} 不依赖 {@code productColor}、真实 Jackson 链路
 * {@code submittedFields} 精确跟踪以及控制器 8 端点权限与防重契约。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProductItemRouteFieldContractTest {

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 每次测试结束后清理请求线程上下文，防止权限状态污染后续用例。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 productItemRoute 在 MvcConfig.fieldAccess() 注册零冲突且可改/只读目录精确对齐设计。
     *
     * <p>执行流程：步骤一 -> 过滤 productItemRoute 全部字段定义 ->
     * 步骤二 -> 断言总数 26 项、可改 19 项、只读 7 项（3 项审核 + 4 项审计）。</p>
     */
    @Test
    void registersProductItemRouteResourceWithExactCatalogCounts() {
        List<FieldAccess.Definition> definitions = fieldAccess.catalog().stream()
                .filter(d -> ProductArchiveEnums.RESOURCE_ITEM_ROUTE.equals(d.resourceCode()))
                .toList();
        assertEquals(26, definitions.size(), "productItemRoute 应包含 19 可改 + 7 只读共 26 项字段");

        Set<String> editableFields = definitions.stream()
                .filter(FieldAccess.Definition::editable)
                .map(FieldAccess.Definition::fieldCode)
                .collect(Collectors.toSet());
        Set<String> readonlyFields = definitions.stream()
                .filter(d -> !d.editable())
                .map(FieldAccess.Definition::fieldCode)
                .collect(Collectors.toSet());

        assertEquals(19, editableFields.size());
        assertEquals(Set.of("checkState", "checkBy", "checkTime", "createBy", "createTime", "updateBy", "updateTime"),
                readonlyFields);
        // 定位与版本号属于 PLAIN，不得进入字段权限目录
        assertFalse(editableFields.contains("id"));
        assertFalse(editableFields.contains("itemId"));
        assertFalse(editableFields.contains("version"));
    }

    /**
     * 验证主 ObjectMapper 下的字段省略、Long/BigDecimal(24,10) 字符串序列化与跨资源权限隔离。
     *
     * <p>执行流程：步骤一 -> 构造生产主 ObjectMapper 并绑定受限普通用户（刻意不授 productColor 任何权限） ->
     * 步骤二 -> 序列化详情、摘要与路线行，断言无权字段整键省略、汇率与金额为字符串、colorOptions/colorIds 不受 productColor 撤销影响。</p>
     *
     * @throws Exception JSON 序列化或解析失败时抛出
     */
    @Test
    void enforcesFieldOmissionStringSerializationAndProductColorIndependence() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        // 仅授予有限权限：不授 productColor 任何字段，但授予 productItem.colors 与 productItemRoute.colorIds
        bindNormalUser(List.of(
                grant("productItem", "code", true, false),
                grant("productItem", "name", true, false),
                grant("productItem", "colors", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "checkState", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "checkBy", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "outsourceId", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "exchangeRate", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "price", true, false),
                grant(ProductArchiveEnums.RESOURCE_ITEM_ROUTE, "colorIds", true, false)
        ));

        ProductItemRouteHeaderVO header = new ProductItemRouteHeaderVO();
        header.setItemId(9007199254740993L);
        header.setVersion(3);
        header.setCheckState(1);
        header.setCheckBy(null);
        header.setCheckByName("审核员甲");
        header.setCheckTime(LocalDateTime.of(2026, 12, 24, 10, 0, 0));

        ProductItemRouteVO route = new ProductItemRouteVO();
        route.setId(9007199254740995L);
        route.setItemId(9007199254740993L);
        route.setVersion(1);
        route.setOutsourceId(3001L);
        route.setOutsourceCode("OW001");
        route.setExchangeRate(new BigDecimal("7.2345678901"));
        route.setPrice(new BigDecimal("12.3400"));
        route.setOtherCost(new BigDecimal("1.5000"));
        route.setColorIds(List.of(5001L));
        route.setColorNames(List.of("本款定制黑"));
        route.setRemark("应被隐藏的备注");

        ProductItemRouteDetailVO.ColorOptionVO colorOption = new ProductItemRouteDetailVO.ColorOptionVO();
        colorOption.setId(5001L);
        colorOption.setCode("C01");
        colorOption.setName("本款定制黑");

        ProductItemRouteDetailVO detail = new ProductItemRouteDetailVO();
        detail.setItemId(9007199254740993L);
        detail.setItemCode("KH001");
        detail.setItemName("春季外套");
        detail.setSetFlag(false);
        detail.setHeader(header);
        detail.setRoutes(List.of(route));
        detail.setColorOptions(List.of(colorOption));

        JsonNode root = mapper.readTree(mapper.writeValueAsString(detail));
        assertEquals("9007199254740993", root.get("itemId").asText());
        assertEquals("KH001", root.get("itemCode").asText());
        assertFalse(root.has("setFlag"), "未授 productItem.setFlag 时应整键省略");
        assertFalse(root.has("subItemOptions"), "未授 productItem.parts 时应整键省略");
        assertTrue(root.has("colorOptions"), "授予 productItem.colors 后不依赖 productColor 也应输出 colorOptions");
        assertEquals("5001", root.get("colorOptions").get(0).get("id").asText());

        JsonNode headerNode = root.get("header");
        assertEquals(1, headerNode.get("checkState").asInt());
        assertEquals("审核员甲", headerNode.get("checkByName").asText());
        assertFalse(headerNode.has("checkBy"), "普通用户详情审核人主键必须省略");
        assertFalse(headerNode.has("checkTime"), "未授 checkTime 查看权时应省略");

        JsonNode routeNode = root.get("routes").get(0);
        assertEquals("9007199254740995", routeNode.get("id").asText());
        assertEquals("7.2345678901", routeNode.get("exchangeRate").asText());
        assertTrue(routeNode.get("exchangeRate").isTextual(), "exchangeRate 必须以字符串输出避免精度丢失");
        assertEquals("12.3400", routeNode.get("price").asText());
        assertTrue(routeNode.get("price").isTextual(), "price 必须以字符串输出");
        assertEquals("5001", routeNode.get("colorIds").get(0).asText());
        assertEquals("本款定制黑", routeNode.get("colorNames").get(0).asText());
        assertFalse(routeNode.has("outsourceCode"), "未授 processOutsource.code 时应省略");
        assertFalse(routeNode.has("otherCost"), "未授 otherCost 时应省略");
        assertFalse(routeNode.has("remark"), "未授 remark 时应省略");

        // 左侧摘要视图同样按跨资源查看权裁剪
        ProductItemRouteItemSummaryVO summary = new ProductItemRouteItemSummaryVO();
        summary.setId(9007199254740993L);
        summary.setCode("KH001");
        summary.setCategoryName("外套类");
        summary.setRouteCount(2);
        summary.setRouteCheckState(1);
        JsonNode summaryNode = mapper.readTree(mapper.writeValueAsString(summary));
        assertEquals("KH001", summaryNode.get("code").asText());
        assertEquals(2, summaryNode.get("routeCount").asInt());
        assertEquals(1, summaryNode.get("routeCheckState").asInt());
        assertFalse(summaryNode.has("categoryName"), "未授 productCategory.name 时应省略");
    }

    /**
     * 验证真实 MockMvc + Jackson 绑定下 ProductItemRouteRowDTO.submittedFields 精确跟踪提交键。
     *
     * <p>执行流程：步骤一 -> 构造带主 ObjectMapper 的 MockMvc ->
     * 步骤二 -> 发送混合省略、显式 null、空串、空数组、数值 0 与 10 位小数汇率的 JSON 请求 ->
     * 步骤三 -> 断言 submittedFields 精确区分已提交与未提交键，且小数精度完整保留。</p>
     *
     * @throws Exception MockMvc 请求执行失败时抛出
     */
    @Test
    void tracksSubmittedFieldsAccuratelyThroughRealJacksonBinding() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        AtomicReference<ProductItemRouteSaveDTO> captured = new AtomicReference<>();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CaptureController(captured))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        String payload = """
                {
                  "itemId": "1001",
                  "headerVersion": 2,
                  "rows": [
                    {
                      "id": "2001",
                      "version": 1,
                      "sortOrder": 0,
                      "price": "0",
                      "exchangeRate": "7.2345678901",
                      "factoryId": null,
                      "patternCode": "",
                      "colorIds": []
                    }
                  ],
                  "deleteItems": [
                    { "id": "2002", "version": 0 }
                  ]
                }
                """;

        mockMvc.perform(put("/test/item-route-capture")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        ProductItemRouteSaveDTO dto = captured.get();
        assertNotNull(dto);
        assertEquals(1001L, dto.getItemId());
        assertEquals(2, dto.getHeaderVersion());
        assertEquals(1, dto.getRows().size());
        assertEquals(1, dto.getDeleteItems().size());

        ProductItemRouteRowDTO row = dto.getRows().get(0);
        assertEquals(2001L, row.getId());
        assertEquals(1, row.getVersion());
        assertTrue(row.isSubmitted("sortOrder"));
        assertEquals(0, row.getSortOrder());
        assertTrue(row.isSubmitted("price"));
        assertEquals(0, BigDecimal.ZERO.compareTo(row.getPrice()));
        assertTrue(row.isSubmitted("exchangeRate"));
        assertEquals(new BigDecimal("7.2345678901"), row.getExchangeRate());
        assertTrue(row.isSubmitted("factoryId"));
        assertNull(row.getFactoryId());
        assertTrue(row.isSubmitted("patternCode"));
        assertEquals("", row.getPatternCode());
        assertTrue(row.isSubmitted("colorIds"));
        assertTrue(row.getColorIds().isEmpty());
        // 未出现在 JSON 中的字段绝不得被误标记为已提交
        assertFalse(row.isSubmitted("outsourceId"));
        assertFalse(row.isSubmitted("remark"));
        assertFalse(row.isSubmitted("imageFileIds"));
    }

    /**
     * 验证 ProductItemRouteController 全部 8 个端点的操作权限、防重提交与操作审计注解。
     *
     * <p>执行流程：步骤一 -> 检查类级 @OperateLog ->
     * 步骤二 -> 逐一检查 8 个端点的 @SaCheckPermission 权限码、权限域及写端点 @RepeatSubmit。</p>
     *
     * @throws NoSuchMethodException 控制器方法签名不匹配时使测试失败
     */
    @Test
    void verifiesControllerSecurityPermissionsAndRepeatSubmitContract() throws NoSuchMethodException {
        assertNotNull(ProductItemRouteController.class.getAnnotation(OperateLog.class));

        Method itemPage = ProductItemRouteController.class.getMethod("queryItemPage", ProductItemRouteItemQueryDTO.class);
        SaCheckPermission itemPagePerm = itemPage.getAnnotation(SaCheckPermission.class);
        assertNotNull(itemPagePerm);
        assertEquals("admin", itemPagePerm.type());
        assertEquals(SaMode.AND, itemPagePerm.mode());
        assertArrayEquals(new String[]{ProductArchiveEnums.PERM_ROUTE_QUERY, "product:item:query"}, itemPagePerm.value());

        Method update = ProductItemRouteController.class.getMethod("update", ProductItemRouteSaveDTO.class);
        assertArrayEquals(new String[]{ProductArchiveEnums.PERM_ROUTE_SAVE}, update.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(update.getAnnotation(RepeatSubmit.class));

        Method copy = ProductItemRouteController.class.getMethod("createCopy", ProductItemRouteCopyDTO.class);
        assertArrayEquals(new String[]{ProductArchiveEnums.PERM_ROUTE_COPY}, copy.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(copy.getAnnotation(RepeatSubmit.class));

        Method audit = ProductItemRouteController.class.getMethod("updateAudit", ProductItemRouteAuditDTO.class);
        assertArrayEquals(new String[]{ProductArchiveEnums.PERM_ROUTE_AUDIT}, audit.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(audit.getAnnotation(RepeatSubmit.class));

        Method unaudit = ProductItemRouteController.class.getMethod("updateUnaudit", ProductItemRouteAuditDTO.class);
        assertArrayEquals(new String[]{ProductArchiveEnums.PERM_ROUTE_UNAUDIT}, unaudit.getAnnotation(SaCheckPermission.class).value());
        assertNotNull(unaudit.getAnnotation(RepeatSubmit.class));
    }

    /** 构造与生产环境完全一致的主 ObjectMapper（含 FieldAccess 输出过滤器与 BigDecimal/Long 字符串规则）。 */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    /** 绑定受限普通用户上下文与指定字段授权集合。 */
    private static void bindNormalUser(List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(new RequestUser() {
            @Override
            public Long getId() {
                return 88L;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "route_tester";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return false;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        });
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of());
        permission.setFieldPermissions(grants);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 构造单条字段授权项。 */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /** 用于真实 Jackson 请求体绑定捕获的最小测试控制器。 */
    @RestController
    static class CaptureController {

        private final AtomicReference<ProductItemRouteSaveDTO> captured;

        CaptureController(AtomicReference<ProductItemRouteSaveDTO> captured) {
            this.captured = captured;
        }

        @PutMapping("/test/item-route-capture")
        public ResponseDTO<Void> capture(@Valid @RequestBody ProductItemRouteSaveDTO input) {
            captured.set(input);
            return ResponseDTO.ok();
        }
    }
}
