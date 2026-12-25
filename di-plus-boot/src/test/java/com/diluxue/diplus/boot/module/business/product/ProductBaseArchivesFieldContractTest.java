package com.diluxue.diplus.boot.module.business.product;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.controller.admin.ProductCraftController;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftExcelVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
import com.diluxue.diplus.boot.module.business.product.sizepart.controller.admin.ProductSizePartController;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchRowDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartValueItemVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartImporter;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import com.diluxue.diplus.boot.module.business.product.suitpart.controller.admin.ProductSuitPartController;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartExcelVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.ProductSuitPartService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 产品基础 3 档案（5 套字段资源）全字段权限生产契约测试。
 *
 * <p>直接复用生产 {@link MvcConfig#fieldAccess()}、主 {@link ObjectMapper}、{@link FieldRequestAdvice}
 * 与 {@link ExcelUtil}，验证 5 套资源注册零冲突、目录计数准确、无权/只读/可改序列化省略、
 * 写过滤与未知字段拦截、批量行 {@code submittedFields} 真实 Jackson 绑定跟踪以及动态尺码列导出裁剪。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProductBaseArchivesFieldContractTest {

    /** 生产字段权限注册表实例。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 每次测试结束后清理线程上下文，避免权限源污染同线程后续用例。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理请求线程上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 5 套产品基础资源在 MvcConfig.fieldAccess() 注册零冲突且可改/只读目录精确对齐设计。
     *
     * <p>执行流程：步骤一 -> 逐套核验 5 套资源目录总数、可改数、只读数及只读字段集合 ->
     * 步骤二 -> 核验 autoCode 不作为独立授权项。</p>
     */
    @Test
    void registersFiveProductBaseResourcesWithExactCatalogCounts() {
        // 1. 套装部位档案：11 项（7 可改 + 4 只读审计）
        assertCatalogCounts(ProductArchiveEnums.RESOURCE_SUIT_PART, 11, 7, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 2. 工艺说明分类：9 项（5 可改 + 4 只读审计）
        assertCatalogCounts(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, 9, 5, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 3. 工艺说明：11 项（7 可改 + 4 只读审计）
        assertCatalogCounts(ProductArchiveEnums.RESOURCE_CRAFT, 11, 7, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 4. 尺寸部位分类：14 项（10 可改 + 4 只读审计）
        assertCatalogCounts(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, 14, 10, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
        // 5. 尺寸部位档案：20 项（16 可改 + 4 只读审计）
        assertCatalogCounts(ProductArchiveEnums.RESOURCE_SIZE_PART, 20, 16, 4,
                Set.of("createBy", "createTime", "updateBy", "updateTime"));
    }

    /**
     * 验证套装部位、工艺说明、尺寸部位分类与矩阵视图在主 ObjectMapper 下的字段省略与字符串序列化契约。
     *
     * <p>执行流程：步骤一 -> 构造生产主 ObjectMapper 并绑定受限普通用户权限 ->
     * 步骤二 -> 核对无查看权字段整键省略、autoCode 随 code 权、跨资源关联名受来源查看权保护、Long/BigDecimal 序列化为字符串。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void omitsUnauthorizedFieldsAndSerializesIdsAndDecimalsAsStrings() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        bindNormalUser(List.of(
                grant(ProductArchiveEnums.RESOURCE_SUIT_PART, "code", true, false),
                grant(ProductArchiveEnums.RESOURCE_CRAFT, "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "name", true, false),
                grant("productSizeGroup", "name", true, false),
                grant("productSize", "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "positiveError", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, false)
        ));

        // 1. 套装部位：仅授予 code 查看权 -> id/version/code/autoCode 可见，name/remark 省略
        ProductSuitPartVO suitPart = new ProductSuitPartVO();
        suitPart.setId(9007199254740993L);
        suitPart.setVersion(2);
        suitPart.setCode("SP001");
        suitPart.setAutoCode(1);
        suitPart.setName("上衣");
        suitPart.setRemark("隐藏备注");
        JsonNode spNode = mapper.readTree(mapper.writeValueAsString(suitPart));
        assertEquals("9007199254740993", spNode.get("id").asText());
        assertEquals("SP001", spNode.get("code").asText());
        assertEquals(1, spNode.get("autoCode").asInt());
        assertFalse(spNode.has("name"));
        assertFalse(spNode.has("remark"));

        // 2. 工艺说明：授予 name 与 productCraftCategory.name，不授予 imageFileIds/attachmentFileIds -> imageFiles/attachmentFiles 省略
        ProductCraftVO craft = new ProductCraftVO();
        craft.setId(101L);
        craft.setVersion(0);
        craft.setCategoryId(10L);
        craft.setCategoryName("缝制工艺");
        craft.setName("平缝");
        craft.setImageFileIds(List.of(501L));
        craft.setAttachmentFileIds(List.of(502L));
        ProductCraftVO.FileItem fileItem = new ProductCraftVO.FileItem();
        fileItem.setId(501L);
        fileItem.setFileName("a.png");
        fileItem.setFileSize(1024L);
        fileItem.setFileType("png");
        ProductCraftVO.FileItem attItem = new ProductCraftVO.FileItem();
        attItem.setId(502L);
        attItem.setFileName("spec.pdf");
        attItem.setFileSize(2048L);
        attItem.setFileType("pdf");
        craft.setImageFiles(List.of(fileItem));
        craft.setAttachmentFiles(List.of(attItem));
        JsonNode craftNode = mapper.readTree(mapper.writeValueAsString(craft));
        assertEquals("缝制工艺", craftNode.get("categoryName").asText());
        assertEquals("平缝", craftNode.get("name").asText());
        assertFalse(craftNode.has("categoryId"));
        assertFalse(craftNode.has("imageFileIds"));
        assertFalse(craftNode.has("imageFiles"));
        assertFalse(craftNode.has("attachmentFileIds"));
        assertFalse(craftNode.has("attachmentFiles"));

        // 3. 尺寸部位矩阵：positiveError 与 sizeValue 必须序列化为字符串，尺码列使用 sizeId 且按 productSize 裁剪
        ProductSizePartCategoryVO cat = new ProductSizePartCategoryVO();
        cat.setId(20L);
        cat.setVersion(1);
        cat.setName("上装尺寸");
        cat.setSizeGroupId(30L);
        cat.setSizeGroupName("常规码");
        cat.setBaseSizeCode("M");
        cat.setBaseSizeName("中码");

        ProductSizePartMatrixVO.SizeColumnVO sizeCol = new ProductSizePartMatrixVO.SizeColumnVO();
        sizeCol.setSizeId(301L);
        sizeCol.setCode("M");
        sizeCol.setName("中码");
        sizeCol.setSortOrder(1);

        ProductSizePartVO part = new ProductSizePartVO();
        part.setId(401L);
        part.setVersion(0);
        part.setName("胸围");
        part.setPositiveError(new BigDecimal("-0.5000"));
        ProductSizePartValueItemVO valItem = new ProductSizePartValueItemVO();
        valItem.setSizeId(301L);
        valItem.setSizeValue(new BigDecimal("102.5000"));
        valItem.setSkipValue(new BigDecimal("-2.0000"));
        part.setSizeValues(List.of(valItem));

        ProductSizePartMatrixVO matrix = new ProductSizePartMatrixVO();
        matrix.setCategory(cat);
        matrix.setSizes(List.of(sizeCol));
        matrix.setRows(List.of(part));

        JsonNode matrixNode = mapper.readTree(mapper.writeValueAsString(matrix));
        assertEquals("常规码", matrixNode.get("category").get("sizeGroupName").asText());
        assertFalse(matrixNode.get("category").has("baseSizeCode"));
        assertEquals("中码", matrixNode.get("category").get("baseSizeName").asText());
        assertEquals("301", matrixNode.get("sizes").get(0).get("sizeId").asText());
        assertFalse(matrixNode.get("sizes").get(0).has("id"));
        assertFalse(matrixNode.get("sizes").get(0).has("code"));
        assertEquals("中码", matrixNode.get("sizes").get(0).get("name").asText());
        assertTrue(matrixNode.get("rows").get(0).get("positiveError").isTextual());
        assertEquals("-0.5000", matrixNode.get("rows").get(0).get("positiveError").asText());
        assertEquals("102.5000", matrixNode.get("rows").get(0).get("sizeValues").get(0).get("sizeValue").asText());

        // 4. 授予 5 个受保护文件字段查看权 -> 验证跨端字段名严格序列化为 imageFiles/attachmentFiles/frontImageFile/backImageFile/measureImageFile
        bindNormalUser(List.of(
                grant(ProductArchiveEnums.RESOURCE_CRAFT, "imageFileIds", true, false),
                grant(ProductArchiveEnums.RESOURCE_CRAFT, "attachmentFileIds", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "frontImageFileId", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "backImageFileId", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "measureImageFileId", true, false)
        ));
        JsonNode craftFileNode = mapper.readTree(mapper.writeValueAsString(craft));
        assertEquals("501", craftFileNode.get("imageFiles").get(0).get("id").asText());
        assertEquals("a.png", craftFileNode.get("imageFiles").get(0).get("fileName").asText());
        assertEquals("502", craftFileNode.get("attachmentFiles").get(0).get("id").asText());
        assertEquals("spec.pdf", craftFileNode.get("attachmentFiles").get(0).get("fileName").asText());

        ProductSizePartCategoryVO.FileItem frontItem = new ProductSizePartCategoryVO.FileItem();
        frontItem.setId(601L);
        frontItem.setFileName("front.png");
        frontItem.setFileSize(512L);
        frontItem.setFileType("png");
        ProductSizePartCategoryVO.FileItem backItem = new ProductSizePartCategoryVO.FileItem();
        backItem.setId(602L);
        backItem.setFileName("back.png");
        backItem.setFileSize(640L);
        backItem.setFileType("png");
        ProductSizePartCategoryVO.FileItem measureItem = new ProductSizePartCategoryVO.FileItem();
        measureItem.setId(603L);
        measureItem.setFileName("measure.png");
        measureItem.setFileSize(768L);
        measureItem.setFileType("png");
        cat.setFrontImageFileId(601L);
        cat.setFrontImageFile(frontItem);
        cat.setBackImageFileId(602L);
        cat.setBackImageFile(backItem);
        part.setMeasureImageFileId(603L);
        part.setMeasureImageFile(measureItem);

        JsonNode catFileNode = mapper.readTree(mapper.writeValueAsString(cat));
        assertEquals("601", catFileNode.get("frontImageFile").get("id").asText());
        assertEquals("front.png", catFileNode.get("frontImageFile").get("fileName").asText());
        assertEquals("602", catFileNode.get("backImageFile").get("id").asText());
        assertEquals("back.png", catFileNode.get("backImageFile").get("fileName").asText());

        JsonNode partFileNode = mapper.readTree(mapper.writeValueAsString(part));
        assertEquals("603", partFileNode.get("measureImageFile").get("id").asText());
        assertEquals("measure.png", partFileNode.get("measureImageFile").get("fileName").asText());
    }

    /**
     * 通过真实 MockMvc + FieldRequestAdvice 验证普通表单写过滤、未知属性拒绝及批量行 submittedFields 跟踪。
     *
     * <p>执行流程：步骤一 -> 装配真实 FieldRequestAdvice 与主 ObjectMapper 的 MockMvc ->
     * 步骤二 -> 验证套装部位新增缺 name 改权报 30005、越权夹带被过滤、未知字段报 30001 ->
     * 步骤三 -> 验证 ProductSizePartBatchSaveDTO 真实 Jackson 反序列化精准区分省略、显式清空与 0 值。</p>
     *
     * @throws Exception MockMvc 执行异常
     */
    @Test
    void enforcesWriteFilteringAndTracksBatchRowSubmittedFieldsThroughRealJacksonBinding() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        AtomicReference<ProductSuitPartAddDTO> capturedAdd = new AtomicReference<>();
        AtomicReference<ProductSizePartBatchSaveDTO> capturedBatch = new AtomicReference<>();

        @RestController
        class StubController {
            @PostMapping("/test/suit-part")
            ResponseDTO<Void> create(@Valid @RequestBody ProductSuitPartAddDTO input) {
                capturedAdd.set(input);
                return ResponseDTO.ok();
            }

            @PutMapping("/test/suit-part")
            ResponseDTO<Void> update(@Valid @RequestBody ProductSuitPartUpdateDTO input) {
                return ResponseDTO.ok();
            }

            @PutMapping("/test/size-part/batch")
            ResponseDTO<Void> saveBatch(@Valid @RequestBody ProductSizePartBatchSaveDTO input) {
                capturedBatch.set(input);
                return ResponseDTO.ok();
            }
        }

        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StubController())
                .setControllerAdvice(new FieldRequestAdvice(fieldAccess, mapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // 1. 缺少 requiredOnCreate 字段 name 的修改权 -> 30005
        bindNormalUser(List.of(grant(ProductArchiveEnums.RESOURCE_SUIT_PART, "remark", true, true)));
        mockMvc.perform(post("/test/suit-part")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"上衣\",\"remark\":\"备注\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        // 2. 仅授予 name 改权、夹带无权 remark -> remark 被静默过滤，name 正常通过
        bindNormalUser(List.of(grant(ProductArchiveEnums.RESOURCE_SUIT_PART, "name", true, true)));
        mockMvc.perform(post("/test/suit-part")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"上衣\",\"remark\":\"越权夹带\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertNotNull(capturedAdd.get());
        assertEquals("上衣", capturedAdd.get().getName());
        assertNull(capturedAdd.get().getRemark());

        // 3. 未知字段 -> 30001
        mockMvc.perform(post("/test/suit-part")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"上衣\",\"unknownField\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 4. 尺寸部位批量保存真实 Jackson 绑定：验证 submittedFields 精准区分省略、显式清空与 0 值
        String batchJson = """
                {
                  "categoryId": "10",
                  "categoryVersion": 2,
                  "baseSizeId": null,
                  "detailSkipFlag": 0,
                  "rows": [
                    {
                      "id": "101",
                      "version": 3,
                      "name": "胸围",
                      "positiveError": null,
                      "errorText": "",
                      "status": 0,
                      "sortOrder": 0,
                      "sizeValues": []
                    }
                  ],
                  "deleteItems": [
                    { "id": "102", "version": 1 }
                  ]
                }
                """;
        mockMvc.perform(put("/test/size-part/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        ProductSizePartBatchSaveDTO bound = capturedBatch.get();
        assertNotNull(bound);
        assertEquals(10L, bound.getCategoryId());
        assertTrue(bound.isSubmitted("baseSizeId"));
        assertNull(bound.getBaseSizeId());
        assertTrue(bound.isSubmitted("detailSkipFlag"));
        assertEquals(0, bound.getDetailSkipFlag());

        ProductSizePartBatchRowDTO boundRow = bound.getRows().get(0);
        assertTrue(boundRow.isSubmitted("name"));
        assertTrue(boundRow.isSubmitted("positiveError"));
        assertNull(boundRow.getPositiveError());
        assertTrue(boundRow.isSubmitted("errorText"));
        assertEquals("", boundRow.getErrorText());
        assertTrue(boundRow.isSubmitted("status"));
        assertEquals(0, boundRow.getStatus());
        assertTrue(boundRow.isSubmitted("sortOrder"));
        assertEquals(0, boundRow.getSortOrder());
        assertTrue(boundRow.isSubmitted("sizeValues"));
        assertTrue(boundRow.getSizeValues().isEmpty());
        // 未提交的字段不得出现在 submittedFields 中
        assertFalse(boundRow.isSubmitted("code"));
        assertFalse(boundRow.isSubmitted("unit"));
        assertFalse(boundRow.isSubmitted("measureMethod"));
        assertFalse(boundRow.isSubmitted("measureImageFileId"));
    }

    /**
     * 验证尺寸部位受控导出在固定列裁剪、动态尺码列拼接及全无可见列 30005 拒绝场景下的契约。
     *
     * <p>执行流程：步骤一 -> 全部固定列无查看权且无动态列时验证抛出 30005 且不写响应流 ->
     * 步骤二 -> 授予 name 查看权并传入动态尺码列 S/M，验证输出工作簿仅包含名称与 S/M 三列。</p>
     *
     * @throws Exception 工作簿解析失败时抛出
     */
    @Test
    void enforcesDynamicSizeColumnExportPermissionsAndHeaderTrimming() throws Exception {
        ProductSizePartExcelVO row = new ProductSizePartExcelVO();
        row.setCode("ZP01");
        row.setName("衣长");
        row.setUnit("cm");

        // 1. 固定列全无权且无动态列 -> 30005
        bindNormalUser(List.of());
        MockHttpServletResponse deniedResp = new MockHttpServletResponse();
        BusinessException ex = assertThrows(BusinessException.class, () ->
                ExcelUtil.exportExcelWithDynamicColumns(deniedResp, "尺寸部位.xlsx",
                        ProductSizePartExcelVO.class, List.of(row), List.of()));
        assertEquals(UserErrorCode.NO_PERMISSION, ex.getErrorCode());
        assertEquals(0, deniedResp.getContentAsByteArray().length);

        // 2. 仅授权 name 固定列 + 2 个已授权动态尺码列 S/M
        bindNormalUser(List.of(grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, false)));
        List<ExcelUtil.DynamicColumn> dynamicColumns = List.of(
                new ExcelUtil.DynamicColumn("S", List.of("68")),
                new ExcelUtil.DynamicColumn("M", List.of("70.5"))
        );
        MockHttpServletResponse okResp = new MockHttpServletResponse();
        ExcelUtil.exportExcelWithDynamicColumns(okResp, "尺寸部位.xlsx",
                ProductSizePartExcelVO.class, List.of(row), dynamicColumns);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(okResp.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            Row dataRow = sheet.getRow(1);
            assertEquals(3, header.getLastCellNum());
            assertEquals("名称", header.getCell(0).getStringCellValue());
            assertEquals("S", header.getCell(1).getStringCellValue());
            assertEquals("M", header.getCell(2).getStringCellValue());
            assertEquals("衣长", dataRow.getCell(0).getStringCellValue());
            assertEquals("68", dataRow.getCell(1).getStringCellValue());
            assertEquals("70.5", dataRow.getCell(2).getStringCellValue());
        }
    }

    /**
     * 验证尺寸部位矩阵与产品基础 3 档案导出端点在不传分页参数时通过校验，同时保留非分页过滤校验与分页端点强制分页约束。
     *
     * <p>执行流程：步骤一 -> 装配含真实控制器、全局异常处理与 Bean 校验器的 MockMvc ->
     * 步骤二 -> 验证 GET /admin/product/size-part/matrix 仅传 categoryId 即可返回动态矩阵，非法枚举/超长编码/负数分类/非法表头排序仍报 30001 ->
     * 步骤三 -> 验证尺寸部位、套装部位与工艺说明 /exports 不传分页参数可正常导出且过滤字段越界仍报 30001 ->
     * 步骤四 -> 验证三大模块 /page 缺分页参数仍报 30001。</p>
     *
     * @throws Exception MockMvc 执行或响应校验失败时抛出
     */
    @Test
    void allowsNonPagedMatrixAndExportsWithoutPaginationWhileKeepingFilterValidation() throws Exception {
        // 构造生产一致的序列化器与 Bean Validation 校验器，复现真实 Spring MVC 参数校验链路
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        // 模拟三大产品基础档案服务与导入器，仅用于验证控制器参数绑定与分组校验结果
        ProductSizePartService sizePartService = mock(ProductSizePartService.class);
        ProductSizePartImporter sizePartImporter = mock(ProductSizePartImporter.class);
        ProductSuitPartService suitPartService = mock(ProductSuitPartService.class);
        ProductCraftService craftService = mock(ProductCraftService.class);

        // 构造尺寸部位矩阵返回样本（分类 + 尺码列 + 部位行）
        ProductSizePartCategoryVO matrixCategory = new ProductSizePartCategoryVO();
        matrixCategory.setId(20L);
        matrixCategory.setVersion(1);
        matrixCategory.setName("上装尺寸");
        ProductSizePartMatrixVO.SizeColumnVO matrixSize = new ProductSizePartMatrixVO.SizeColumnVO();
        matrixSize.setSizeId(301L);
        matrixSize.setCode("M");
        matrixSize.setName("中码");
        ProductSizePartVO matrixRow = new ProductSizePartVO();
        matrixRow.setId(401L);
        matrixRow.setVersion(0);
        matrixRow.setCode("ZP01");
        matrixRow.setName("胸围");
        ProductSizePartMatrixVO matrixVO = new ProductSizePartMatrixVO();
        matrixVO.setCategory(matrixCategory);
        matrixVO.setSizes(List.of(matrixSize));
        matrixVO.setRows(List.of(matrixRow));
        when(sizePartService.queryMatrix(eq(20L), any())).thenReturn(matrixVO);

        // 构造三模块最小合法导出样本，验证不传分页参数可完整流经控制器与 ExcelUtil 写出工作簿
        ProductSizePartExcelVO sizePartExcelRow = new ProductSizePartExcelVO();
        sizePartExcelRow.setCode("ZP01");
        sizePartExcelRow.setName("胸围");
        when(sizePartService.queryExportData(any()))
                .thenReturn(new ProductSizePartService.ExportData(List.of(sizePartExcelRow), List.of()));

        ProductSuitPartExcelVO suitPartExcelRow = new ProductSuitPartExcelVO();
        suitPartExcelRow.setCode("SP01");
        suitPartExcelRow.setName("上衣");
        when(suitPartService.queryExport(any())).thenReturn(List.of(suitPartExcelRow));

        ProductCraftExcelVO craftExcelRow = new ProductCraftExcelVO();
        craftExcelRow.setCode("CR01");
        craftExcelRow.setName("平缝");
        when(craftService.queryExport(any())).thenReturn(List.of(craftExcelRow));

        // 装配真实全局异常处理器，使校验失败返回与生产一致的 HTTP 200 + code 30001 结构
        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));

        // 构建覆盖三个真实管理端控制器的独立 MockMvc
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                        new ProductSizePartController(sizePartService, sizePartImporter),
                        new ProductSuitPartController(suitPartService),
                        new ProductCraftController(craftService)
                )
                .setControllerAdvice(exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setValidator(validator)
                .build();

        // 绑定具备可见字段授权的测试账号，确保矩阵序列化与导出列裁剪均有可见字段
        bindNormalUser(List.of(
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "name", true, false),
                grant("productSize", "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "code", true, false),
                grant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_SUIT_PART, "code", true, false),
                grant(ProductArchiveEnums.RESOURCE_SUIT_PART, "name", true, false),
                grant(ProductArchiveEnums.RESOURCE_CRAFT, "code", true, false),
                grant(ProductArchiveEnums.RESOURCE_CRAFT, "name", true, false)
        ));

        // 1. 回归核心缺陷 E2E-ZP-01：不传 pageNum / pageSize 调用 /matrix 成功通过校验并返回矩阵数据
        mockMvc.perform(get("/admin/product/size-part/matrix").param("categoryId", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.data.category.id").value("20"))
                .andExpect(jsonPath("$.data.sizes[0].sizeId").value("301"))
                .andExpect(jsonPath("$.data.rows[0].code").value("ZP01"));
        verify(sizePartService).queryMatrix(eq(20L), any());

        // 2. 校验 /matrix 在 PageParam.Filter 分组下未丢失业务筛选与父类表头排序约束
        mockMvc.perform(get("/admin/product/size-part/matrix")
                        .param("categoryId", "20")
                        .param("status", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("启用状态取值不合法")));
        mockMvc.perform(get("/admin/product/size-part/matrix")
                        .param("categoryId", "20")
                        .param("code", "A".repeat(51)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("尺寸部位编码最多 50 字符")));
        mockMvc.perform(get("/admin/product/size-part/matrix")
                        .param("categoryId", "-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("分类 ID 必须为正数")));
        mockMvc.perform(get("/admin/product/size-part/matrix")
                        .param("categoryId", "20")
                        .param("headerSort.field", "code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 3. 验证三个产品基础档案 /exports 不传 pageNum / pageSize 均能正常导出工作簿
        MvcResult sizePartExportResult = mockMvc.perform(get("/admin/product/size-part/exports")
                        .param("categoryId", "20"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(sizePartExportResult.getResponse().getContentAsByteArray().length > 0);
        verify(sizePartService).queryExportData(any());

        MvcResult suitPartExportResult = mockMvc.perform(get("/admin/product/suit-part/exports")
                        .param("code", "SP01"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(suitPartExportResult.getResponse().getContentAsByteArray().length > 0);
        verify(suitPartService).queryExport(any());

        MvcResult craftExportResult = mockMvc.perform(get("/admin/product/craft/exports")
                        .param("categoryId", "10"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(craftExportResult.getResponse().getContentAsByteArray().length > 0);
        verify(craftService).queryExport(any());

        // 4. 验证 /exports 的非分页过滤约束仍生效（超长编码与负数分类被 30001 拦截）
        mockMvc.perform(get("/admin/product/suit-part/exports")
                        .param("code", "B".repeat(51)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("套装部位编码最多 50 字符")));
        mockMvc.perform(get("/admin/product/craft/exports")
                        .param("categoryId", "-5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()))
                .andExpect(jsonPath("$.msg", containsString("分类 ID 必须为正数")));

        // 5. 验证三大模块分页端点 /page 不传分页参数依然强制触发 PageParam 默认非空校验
        mockMvc.perform(get("/admin/product/size-part/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(get("/admin/product/suit-part/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(get("/admin/product/craft/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 校验 PageParam.Filter 分组标记接口可见性并释放校验器资源
        assertNotNull(PageParam.Filter.class);
        validator.destroy();
    }

    /** 断言指定资源在 FieldAccess 目录中的总数、可改数、只读数及只读字段集合完全准确。 */
    private void assertCatalogCounts(String resourceCode,
                                     int expectedTotal,
                                     int expectedEditable,
                                     int expectedReadOnly,
                                     Set<String> expectedReadOnlyFields) {
        List<FieldAccess.Definition> definitions = fieldAccess.catalog().stream()
                .filter(d -> resourceCode.equals(d.resourceCode()))
                .toList();
        assertEquals(expectedTotal, definitions.size(), "资源字段总数不符：" + resourceCode);
        Map<Boolean, List<FieldAccess.Definition>> partitioned = definitions.stream()
                .collect(Collectors.partitioningBy(FieldAccess.Definition::editable));
        assertEquals(expectedEditable, partitioned.get(true).size(), "资源可改字段数不符：" + resourceCode);
        assertEquals(expectedReadOnly, partitioned.get(false).size(), "资源只读字段数不符：" + resourceCode);
        Set<String> actualReadOnlyFields = partitioned.get(false).stream()
                .map(FieldAccess.Definition::fieldCode)
                .collect(Collectors.toSet());
        assertEquals(expectedReadOnlyFields, actualReadOnlyFields, "资源只读字段集合不符：" + resourceCode);
        assertFalse(definitions.stream().anyMatch(d -> "autoCode".equals(d.fieldCode())),
                "autoCode 不应独立占用字段权限目录：" + resourceCode);
    }

    /** 构建与生产一致的主 ObjectMapper（含 FieldAccess 序列化修饰器与 Long/BigDecimal 转字符串）。 */
    private ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    /** 绑定普通非管理员用户上下文与指定字段授权集合。 */
    private void bindNormalUser(List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(stubUser(2001L, "测试员工", false));

        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(grants);
        permission.setPermissionList(List.of());
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 构造测试用户上下文。 */
    private RequestUser stubUser(Long userId, String userName, boolean admin) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return userName;
            }

            @Override
            public Boolean getAdministratorFlag() {
                return admin;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }

    /** 构造单条字段权限授予记录。 */
    private UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        return new UserPermission.FieldGrant(resource, field, canView, canEdit);
    }
}
