package com.diluxue.diplus.boot.module.business.partner;

import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.Data;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 往来单位领域字段级权限生产契约测试。
 *
 * <p>直接复用生产 {@link MvcConfig#fieldAccess()}、主 {@link ObjectMapper}、{@link FieldRequestAdvice}
 * 与 {@link ExcelUtil} 验证全部受控模型注册完整性、业务资源目录与未开放字段绝对排除、
 * 只读系统字段写保护、JSON 序列化省略与跨端字符串契约、请求绑定过滤与双树隔离，以及授权叠加/撤销实时联动。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerFieldContractTest {

    /** 字段权限资源标识常量：加工厂分类。 */
    private static final String RESOURCE_FACTORY_CATEGORY = "partnerFactoryCategory";

    /** 字段权限资源标识常量：供应商分类。 */
    private static final String RESOURCE_SUPPLIER_CATEGORY = "partnerSupplierCategory";

    /** 字段权限资源标识常量：加工类型。 */
    private static final String RESOURCE_FACTORY_TYPE = "partnerFactoryType";

    /** 字段权限资源标识常量：银行目录。 */
    private static final String RESOURCE_BANK = "partnerBank";

    /** 字段权限资源标识常量：收款账户。 */
    private static final String RESOURCE_ACCOUNT = "partnerAccount";

    /** 字段权限资源标识常量：加工厂档案。 */
    private static final String RESOURCE_FACTORY = PartnerFactoryEnum.RESOURCE_FACTORY;

    /** 字段权限资源标识常量：加工厂生产线。 */
    private static final String RESOURCE_FACTORY_LINE = PartnerFactoryEnum.RESOURCE_FACTORY_LINE;

    /** 字段权限资源标识常量：供应商档案。 */
    private static final String RESOURCE_SUPPLIER = "partnerSupplier";

    /** 字段权限资源标识常量：供应商付款方式。 */
    private static final String RESOURCE_SUPPLIER_PAY_TYPE = "partnerSupplierPayType";

    /** 字段权限资源标识常量：供应商附件列表。 */
    private static final String RESOURCE_SUPPLIER_ATTACHMENT = "partnerSupplierAttachment";

    /** 跨资源复用的系统员工资源标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 超出 JavaScript 安全整数范围的雪花主键测试样本。 */
    private static final long SNOWFLAKE_ID = 1933058779095904256L;

    /** 生产字段权限注册表实例，直接复用 MvcConfig.fieldAccess() 验证启动期装配结果。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /**
     * 每次测试结束后清理请求线程上下文，防止用例间权限或提交记录串扰。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 释放全部线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        // 清理线程上下文中的请求用户、权限源、会话校验器与已提交属性映射
        RequestUtil.remove();
    }

    /**
     * 验证 MvcConfig.fieldAccess() 启动无冲突，受控模型与往来单位资源目录完整，
     * 未标注公共基类未误注册，且绝对不包含证书、跟单人及备用 4-15/数字/日期未开放字段。
     *
     * <p>执行流程：步骤一 -> 校验受控模型全部已注册且 3 个分类基类未注册 ->
     * 步骤二 -> 校验全部往来单位资源的资源名称、字段总数及可写/只读分类准确 ->
     * 步骤三 -> 断言整个目录绝不包含已明确排除的证书资源及未开放字段。</p>
     */
    @Test
    void registersAllControlledModelsAndExcludesUnopenedPartnerFields() {
        // 核对往来单位领域实际受控模型均已纳入生产注册表
        List<Class<?>> expectedControlledTypes = List.of(
                PartnerLogVO.class,
                PartnerFactoryCategoryVO.class,
                PartnerFactoryCategoryAddDTO.class,
                PartnerFactoryCategoryUpdateDTO.class,
                PartnerSupplierCategoryVO.class,
                PartnerSupplierCategoryAddDTO.class,
                PartnerSupplierCategoryUpdateDTO.class,
                PartnerFactoryTypeVO.class,
                PartnerFactoryTypeAddDTO.class,
                PartnerFactoryTypeUpdateDTO.class,
                PartnerBankVO.class,
                PartnerBankAddDTO.class,
                PartnerBankUpdateDTO.class,
                PartnerAccountVO.class,
                PartnerAccountAddDTO.class,
                PartnerAccountUpdateDTO.class,
                PartnerAccountChangeVO.class,
                PartnerAccountChangeVO.Creation.class,
                PartnerAccountChangeAddDTO.class,
                PartnerAccountChangeUpdateDTO.class,
                PartnerFactoryVO.class,
                PartnerFactoryVO.CreateFields.class,
                PartnerFactoryAddDTO.class,
                PartnerFactoryUpdateDTO.class,
                PartnerFactoryExcelVO.class,
                PartnerFactoryLineVO.class,
                PartnerFactoryLineAddDTO.class,
                PartnerFactoryLineUpdateDTO.class,
                PartnerSupplierVO.class,
                PartnerSupplierVO.CreateFields.class,
                PartnerSupplierAddDTO.class,
                PartnerSupplierExternalAddDTO.class,
                PartnerSupplierExternalUpdateDTO.class,
                PartnerSupplierUpdateDTO.class,
                PartnerSupplierExcelVO.class,
                PartnerTranslationExcelVO.class,
                PartnerSupplierPayTypeVO.class,
                PartnerSupplierPayTypeAddDTO.class,
                PartnerSupplierPayTypeUpdateDTO.class,
                PartnerSupplierAttachmentVO.class,
                PartnerSupplierAttachmentAddDTO.class,
                PartnerSupplierAttachmentUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO.class,
                com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO.Creation.class,
                com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressExcelVO.class,
                com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO.class,
                com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressUpdateDTO.class
        );
        assertEquals(47, expectedControlledTypes.size());
        for (Class<?> type : expectedControlledTypes) {
            assertTrue(fieldAccess.isRegistered(type), "缺少受控模型注册：" + type.getSimpleName());
        }

        // 未标注 @FieldResource 的分类公共属性基类严禁直接注册，防止两棵分类树串权
        assertFalse(fieldAccess.isRegistered(PartnerCategoryVO.class));
        assertFalse(fieldAccess.isRegistered(PartnerCategoryAddDTO.class));
        assertFalse(fieldAccess.isRegistered(PartnerCategoryUpdateDTO.class));

        // 读取全量字段目录并按资源分组，核对往来单位资源名称与字段规模
        List<FieldAccess.Definition> allCatalog = fieldAccess.catalog();
        Map<String, List<FieldAccess.Definition>> byResource = allCatalog.stream()
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode, LinkedHashMap::new, Collectors.toList()));

        Map<String, String> expectedResourceNames = new LinkedHashMap<>();
        expectedResourceNames.put(RESOURCE_FACTORY_CATEGORY, "加工厂分类");
        expectedResourceNames.put(RESOURCE_SUPPLIER_CATEGORY, "供应商分类");
        expectedResourceNames.put(RESOURCE_FACTORY_TYPE, "加工类型");
        expectedResourceNames.put(RESOURCE_BANK, "银行目录");
        expectedResourceNames.put(RESOURCE_ACCOUNT, "收款账户");
        expectedResourceNames.put("partnerAccountChange", "收款账户变更");
        expectedResourceNames.put("partnerAccountChangeCreate", "收款账户变更·新增");
        expectedResourceNames.put(RESOURCE_FACTORY, "加工厂档案");
        expectedResourceNames.put(RESOURCE_FACTORY_LINE, "加工厂生产线");
        expectedResourceNames.put(RESOURCE_SUPPLIER, "供应商档案");
        expectedResourceNames.put(RESOURCE_SUPPLIER_PAY_TYPE, "供应商付款方式");
        expectedResourceNames.put("partnerSupplierAddressCreate", "供应商地址档案·新增");
        expectedResourceNames.put("partnerSupplierAddress", "供应商地址档案");
        expectedResourceNames.put(RESOURCE_SUPPLIER_ATTACHMENT, "供应商附件列表");

        // 校验全部资源均存在、资源名一致，且工厂分类与供应商分类字段列表结构对称但独立归属
        expectedResourceNames.put("partnerFactoryCreate", "加工厂档案·新增");
        expectedResourceNames.put("partnerSupplierCreate", "供应商档案·新增");
        assertEquals(16, expectedResourceNames.size());
        for (String code : List.of(RESOURCE_FACTORY, RESOURCE_SUPPLIER, "partnerFactoryCreate", "partnerSupplierCreate")) {
            assertTrue(byResource.get(code).stream().anyMatch(def -> "covenantId".equals(def.fieldCode()) && def.editable()));
        }
        for (Map.Entry<String, String> entry : expectedResourceNames.entrySet()) {
            List<FieldAccess.Definition> defs = byResource.get(entry.getKey());
            assertNotNull(defs, "缺少字段资源目录：" + entry.getKey());
            assertFalse(defs.isEmpty(), "字段资源目录不能为空：" + entry.getKey());
            for (FieldAccess.Definition def : defs) {
                assertEquals(entry.getValue(), def.resourceName(), "资源名称不一致：" + entry.getKey());
            }
        }
        for (String category : List.of(RESOURCE_FACTORY_CATEGORY, RESOURCE_SUPPLIER_CATEGORY)) {
            var definitions = byResource.get(category);
            assertEquals(19, definitions.size());
            for (String key : List.of("industryCode", "customized", "remark")) {
                assertTrue(definitions.stream().anyMatch(field -> key.equals(field.fieldCode()) && field.editable()),
                        category + " 未独立登记可编辑字段 " + key);
            }
        }
        assertEquals(7, byResource.get(RESOURCE_FACTORY_TYPE).size());
        assertEquals(7, byResource.get(RESOURCE_BANK).size());
        // 账户本体的新增和复核落账共用字段权。普通修改另由账户服务限制为仅改备注。
        assertEquals(24, byResource.get(RESOURCE_ACCOUNT).size());
        Set<String> accountFields = Set.of("payee", "bankAccount", "receivingBank", "bankName", "bankCode",
                "bankNumber", "status", "accountType", "swiftCode", "taxpayerNumber", "address", "phone",
                "invoiceType", "invoiceTaxRate", "actualTaxRate", "remark");
        assertEquals(accountFields, byResource.get(RESOURCE_ACCOUNT).stream().filter(FieldAccess.Definition::editable)
                .map(FieldAccess.Definition::fieldCode).collect(Collectors.toSet()));
        // 更新仅可提交拟变更资料、凭据和原因，历史快照、来源版本与复核信息不可编辑。
        Set<String> changeFields = new LinkedHashSet<>(accountFields);
        changeFields.add("imageId");
        assertEquals(44, byResource.get("partnerAccountChange").size());
        assertEquals(changeFields, byResource.get("partnerAccountChange").stream().filter(FieldAccess.Definition::editable)
                .map(FieldAccess.Definition::fieldCode).collect(Collectors.toSet()));
        // 只有新建单据可选择来源，原值由服务端按档案、账户和版本读取。
        Set<String> createFields = new LinkedHashSet<>(changeFields);
        createFields.addAll(List.of("supplier", "archiveId", "accountId"));
        assertEquals(20, byResource.get("partnerAccountChangeCreate").size());
        assertEquals(createFields, byResource.get("partnerAccountChangeCreate").stream().filter(FieldAccess.Definition::editable)
                .map(FieldAccess.Definition::fieldCode).collect(Collectors.toSet()));
        assertEquals(86, byResource.get(RESOURCE_FACTORY).size());
        assertTrue(fieldAccess.definition(RESOURCE_FACTORY, "nodeIds").editable());
        assertEquals(13, byResource.get(RESOURCE_FACTORY_LINE).size());
        assertTrue(fieldAccess.definition(RESOURCE_FACTORY, "isGenCustomer").editable());
        assertFalse(fieldAccess.definition(RESOURCE_FACTORY, "customerId").editable());
        assertEquals(100, byResource.get(RESOURCE_SUPPLIER).size());
        assertTrue(fieldAccess.definition(RESOURCE_SUPPLIER, "voucherSubjectId").editable());
        assertTrue(fieldAccess.definition("partnerSupplierCreate", "voucherSubjectId").editable());
        assertFalse(byResource.get(RESOURCE_SUPPLIER).stream().anyMatch(def -> "voucherSubjectName".equals(def.fieldCode())));
        assertEquals(6, byResource.get(RESOURCE_SUPPLIER_PAY_TYPE).size());
        assertEquals(10, byResource.get(RESOURCE_SUPPLIER_ATTACHMENT).size());

        // 核对往来单位资源集合严格限定为上述资源，绝不包含已取消的证书资源
        Set<String> partnerResources = byResource.keySet().stream()
                .filter(code -> code.startsWith("partner"))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        assertEquals(expectedResourceNames.keySet(), partnerResources);
        assertFalse(byResource.containsKey("partnerSupplierCertificate"));

        // 构造本期明令禁止开放的字段黑名单，逐项断言在全量目录中零出现
        Set<String> forbiddenFieldCodes = new LinkedHashSet<>(List.of(
                "certificates",
                "merchandiserUserCode",
                "merchandiserNickName"
        ));
        for (int index = 4; index <= 15; index++) {
            forbiddenFieldCodes.add("extendStr" + index);
        }
        for (int index = 1; index <= 10; index++) {
            forbiddenFieldCodes.add("extendNum" + index);
        }
        for (int index = 1; index <= 5; index++) {
            forbiddenFieldCodes.add("extendDate" + index);
        }
        for (FieldAccess.Definition def : allCatalog) {
            if (def.resourceCode().startsWith("partner")) {
                assertFalse(forbiddenFieldCodes.contains(def.fieldCode()),
                        "未开放字段误入字段权限目录：" + def.resourceCode() + "." + def.fieldCode());
            }
        }
    }

    /**
     * 验证全部 14 个资源的只读系统字段不可授改、超管亦不可写，且启动期拒绝将只读字段映射为写入口。
     *
     * <p>执行流程：步骤一 -> 逐资源核对全部只读系统字段在目录中 editable=false ->
     * 步骤二 -> 切换超级管理员身份断言对只读字段调用 canEdit 为 false、requireEdit 抛 30005 ->
     * 步骤三 -> 构造试图将供应商审核人或来源字段映射到写 DTO 的违规类型，断言 FieldAccess 启动校验抛异常 ->
     * 步骤四 -> 核对分类更新 DTO 的编码按各自分类字段权限映射。</p>
     */
    @Test
    void protectsReadOnlySystemFieldsFromEditableMappingAndWriteAccess() throws NoSuchFieldException {
        // 按资源列出全部系统只读字段（身份、来源、审核状态/审核人/审核时间、外部同步与创建修改记录）
        Map<String, List<String>> readOnlyFieldsByResource = new LinkedHashMap<>();
        readOnlyFieldsByResource.put(RESOURCE_FACTORY_CATEGORY,
                List.of("categoryType", "sourceTenantId", "sourceId", "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_SUPPLIER_CATEGORY,
                List.of("categoryType", "sourceTenantId", "sourceId", "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_FACTORY_TYPE,
                List.of("createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_BANK,
                List.of("createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_ACCOUNT,
                List.of("erpId", "sourceTenantId", "sourceId", "externalSync", "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put("partnerAccountChange",
                List.of("number", "supplier", "archiveId", "accountId", "sourceVersion",
                        "beforePayee", "beforeBankAccount", "beforeReceivingBank", "beforeBankName", "beforeBankCode",
                        "beforeBankNumber", "beforeStatus", "beforeAccountType", "beforeSwiftCode", "beforeTaxpayerNumber",
                        "beforeAddress", "beforePhone", "beforeInvoiceType", "beforeInvoiceTaxRate", "beforeActualTaxRate",
                        "approved", "approvedName", "approvedTime", "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_FACTORY,
                List.of("archiveType", "sourceTenantId", "sourceId", "customerId", "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_FACTORY_LINE,
                List.of("createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_SUPPLIER,
                List.of("archiveType", "erpId", "erpSubsidiaryId", "sourceTenantId", "sourceId",
                        "checkState", "checkBy", "checkTime",
                        "financeState", "financeName", "financeTime",
                        "filesState", "filesName", "filesTime",
                        "createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_SUPPLIER_PAY_TYPE,
                List.of("createTime", "updateTime"));
        readOnlyFieldsByResource.put("partnerSupplierAddress", List.of("createBy", "createTime", "updateBy", "updateTime"));
        readOnlyFieldsByResource.put(RESOURCE_SUPPLIER_ATTACHMENT,
                List.of("uploadBy", "uploadTime", "sourceId", "createTime", "updateTime"));

        // 模拟超级管理员会话，验证即使超管也不能对只读系统字段获得修改权
        RequestUtil.setRequestUser(new StubAdminUser(1L, true));
        for (Map.Entry<String, List<String>> entry : readOnlyFieldsByResource.entrySet()) {
            String resourceCode = entry.getKey();
            for (String fieldCode : entry.getValue()) {
                FieldAccess.Definition definition = fieldAccess.definition(resourceCode, fieldCode);
                assertNotNull(definition, "缺少只读系统字段定义：" + resourceCode + "." + fieldCode);
                assertFalse(definition.editable(), "只读系统字段不得声明为可写：" + resourceCode + "." + fieldCode);
                assertTrue(fieldAccess.canView(resourceCode, fieldCode), "超管应可查看已登记只读字段：" + fieldCode);
                assertFalse(fieldAccess.canEdit(resourceCode, fieldCode), "超管不得修改只读字段：" + fieldCode);
                BusinessException denied = assertThrows(BusinessException.class,
                        () -> fieldAccess.requireEdit(resourceCode, fieldCode));
                assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
            }
        }

        // 启动期防护：任何 CREATE/UPDATE DTO 试图映射只读字段（如 checkBy/sourceTenantId）均立即阻断启动
        assertThrows(IllegalStateException.class,
                () -> new FieldAccess(ProfileVO.class, PartnerSupplierVO.class,
                PartnerSupplierVO.CreateFields.class, IllegalReadOnlyWriteDTO.class));

        // 编码沿用现有两棵分类树各自的授权，不允许将改码声明为免授权字段。
        assertEquals(FieldProperty.Kind.MAP, PartnerCategoryUpdateDTO.class.getDeclaredField("code")
                .getAnnotation(FieldProperty.class).kind());
    }

    /**
     * 验证主 ObjectMapper 下往来单位受控模型严格省略无权字段、跨资源复用员工姓名、
     * 且 Long 雪花主键与 BigDecimal 数值统一输出为 JSON 字符串。
     *
     * <p>执行流程：步骤一 -> 使用生产 JsonConfig 构建主 ObjectMapper ->
     * 步骤二 -> 授予加工厂与生产线部分字段查看权，验证无权键省略、Long 与 BigDecimal（含 '0.00'）输出字符串 ->
     * 步骤三 -> 验证供应商分页输出、成对字段同权显隐与 systemUser.realName 跨资源复用 ->
     * 步骤四 -> 验证 PartnerLogVO 仅按 systemUser.realName 控 operatorUserName 且审计清洗隐藏受控明文。</p>
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void omitsUnauthorizedFieldsAndSerializesLongAndBigDecimalAsJsonStrings() throws Exception {
        // 使用生产 JsonConfig 无参 customizer 构造与运行期完全一致的主 ObjectMapper
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);

        // 1. 加工厂 VO：仅授予 code、name、produceEfficiency、taxRate、invoiceTax、typeIds、createBy 查看权（不含 systemUser.realName 与 contactPhone）
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_FACTORY, "code", true, false),
                grant(RESOURCE_FACTORY, "name", true, false),
                grant(RESOURCE_FACTORY, "produceEfficiency", true, false),
                grant(RESOURCE_FACTORY, "taxRate", true, false),
                grant(RESOURCE_FACTORY, "invoiceTax", true, false),
                grant(RESOURCE_FACTORY, "typeIds", true, false),
                grant(RESOURCE_FACTORY, "createBy", true, false)
        )));
        PartnerFactoryVO factory = sampleFactoryVO();
        JsonNode factoryNode = mapper.readTree(mapper.writeValueAsString(factory));

        // 技术定位主键 Long 与关联 ID 集合必须序列化为 JSON 字符串
        assertTrue(factoryNode.get("id").isTextual());
        assertEquals(String.valueOf(SNOWFLAKE_ID), factoryNode.get("id").asText());
        assertEquals(2, factoryNode.get("version").asInt());
        assertEquals(3, factoryNode.get("extensionVersion").asInt());
        assertEquals("PF2612230001", factoryNode.get("code").asText());
        assertEquals("示例加工厂", factoryNode.get("name").asText());
        // BigDecimal 数值字段（含 '0.00'）必须序列化为 JSON 字符串，严禁落为 JS 浮点数
        assertTrue(factoryNode.get("produceEfficiency").isTextual());
        assertEquals("1.25", factoryNode.get("produceEfficiency").asText());
        assertTrue(factoryNode.get("taxRate").isTextual());
        assertEquals("13.0000", factoryNode.get("taxRate").asText());
        assertTrue(factoryNode.get("invoiceTax").isTextual());
        assertEquals("0.00", factoryNode.get("invoiceTax").asText());
        // 成对字段 typeIds/typeNames 同权可见且元素为字符串 ID
        assertTrue(factoryNode.get("typeIds").get(0).isTextual());
        assertEquals(String.valueOf(SNOWFLAKE_ID + 1), factoryNode.get("typeIds").get(0).asText());
        assertEquals("车缝外发", factoryNode.get("typeNames").get(0).asText());
        assertTrue(factoryNode.get("createBy").isTextual());
        assertEquals(String.valueOf(SNOWFLAKE_ID + 9), factoryNode.get("createBy").asText());
        // 创建人姓名只依赖业务创建人权，其他未授权字段省略
        assertFalse(factoryNode.has("contactPhone"));
        assertFalse(factoryNode.has("bankAccount1"));
        assertFalse(factoryNode.has("discountRate"));
        assertEquals("创建人张三", factoryNode.get("createByName").asText());
        assertFalse(factoryNode.has("updateByName"));
        assertFalse(factoryNode.has("categoryIds"));
        assertFalse(factoryNode.has("categoryNames"));
        assertFalse(factoryNode.has("isGenCustomer"));
        assertFalse(factoryNode.has("customerId"));
        assertFalse(factoryNode.has("customerCode"));
        assertFalse(factoryNode.has("customerName"));

        // 1b. 加工厂 B02 关联客户字段：授予 partnerFactory.isGenCustomer/customerId 与 customer.code/name 后正确序列化
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_FACTORY, "isGenCustomer", true, false),
                grant(RESOURCE_FACTORY, "customerId", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "name", true, false)
        )));
        JsonNode factoryCustomerNode = mapper.readTree(mapper.writeValueAsString(factory));
        assertEquals(1, factoryCustomerNode.get("isGenCustomer").asInt());
        assertTrue(factoryCustomerNode.get("customerId").isTextual());
        assertEquals(String.valueOf(SNOWFLAKE_ID + 8), factoryCustomerNode.get("customerId").asText());
        assertEquals("CU2612230001", factoryCustomerNode.get("customerCode").asText());
        assertEquals("示例客户", factoryCustomerNode.get("customerName").asText());

        // 2. 加工厂生产线 VO：校验 BigDecimal 工时/效率字段输出字符串且无权列省略
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_FACTORY_LINE, "factoryPremises", true, false),
                grant(RESOURCE_FACTORY_LINE, "defaultWorkingHours", true, false),
                grant(RESOURCE_FACTORY_LINE, "averageEfficiency", true, false)
        )));
        PartnerFactoryLineVO line = new PartnerFactoryLineVO();
        line.setId(SNOWFLAKE_ID + 11);
        line.setFactoryId(SNOWFLAKE_ID);
        line.setVersion(1);
        line.setFactoryPremises("一厂区");
        line.setGroupName("A组");
        line.setDefaultWorkingHours(new BigDecimal("8.50"));
        line.setAverageEfficiency(new BigDecimal("0.00"));
        line.setCreateByName("管理员张三");
        JsonNode lineNode = mapper.readTree(mapper.writeValueAsString(line));
        assertTrue(lineNode.get("id").isTextual());
        assertTrue(lineNode.get("factoryId").isTextual());
        assertEquals("一厂区", lineNode.get("factoryPremises").asText());
        assertTrue(lineNode.get("defaultWorkingHours").isTextual());
        assertEquals("8.50", lineNode.get("defaultWorkingHours").asText());
        assertTrue(lineNode.get("averageEfficiency").isTextual());
        assertEquals("0.00", lineNode.get("averageEfficiency").asText());
        assertFalse(lineNode.has("groupName"));
        assertFalse(lineNode.has("createByName"));

        // 3. 供应商分页与日志 VO：验证 systemUser.realName 跨资源联动与 BigDecimal 字符串格式
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_SUPPLIER, "code", true, false),
                grant(RESOURCE_SUPPLIER, "name", true, false),
                grant(RESOURCE_SUPPLIER, "taxRate", true, false),
                grant(RESOURCE_SUPPLIER, "score", true, false),
                grant(RESOURCE_SUPPLIER, "createBy", true, false),
                grant(RESOURCE_SUPPLIER, "checkBy", true, false),
                grant(RESOURCE_SUPPLIER, "payTypeId", true, false),
                grant(RESOURCE_SYSTEM_USER, "realName", true, false)
        )));
        PartnerSupplierVO supplier = sampleSupplierVO();
        PageResult<PartnerSupplierVO> supplierPage = new PageResult<>();
        supplierPage.setTotal(1L);
        supplierPage.setList(List.of(supplier));
        JsonNode supplierNode = mapper.readTree(mapper.writeValueAsString(supplierPage)).get("list").get(0);
        assertTrue(supplierNode.get("id").isTextual());
        assertEquals(String.valueOf(SNOWFLAKE_ID + 20), supplierNode.get("id").asText());
        assertTrue(supplierNode.get("taxRate").isTextual());
        assertEquals("6.0000", supplierNode.get("taxRate").asText());
        assertTrue(supplierNode.get("score").isTextual());
        assertEquals("0.00", supplierNode.get("score").asText());
        assertTrue(supplierNode.get("payTypeId").isTextual());
        assertEquals("月结30天", supplierNode.get("payTypeName").asText());
        assertEquals("审核人李四", supplierNode.get("checkByName").asText());
        assertEquals("创建人张三", supplierNode.get("createByName").asText());
        assertFalse(supplierNode.has("enterpriseTaxNumber"));
        assertFalse(supplierNode.has("bankAccount1"));
        assertFalse(supplierNode.has("nameTw"));

        // PartnerLogVO：有 systemUser.realName 时输出 operatorUserName，撤权后立即省略
        PartnerLogVO logVo = new PartnerLogVO();
        logVo.setId(SNOWFLAKE_ID + 30);
        logVo.setTargetDataId(SNOWFLAKE_ID);
        logVo.setBusinessType(PartnerArchiveEnum.FACTORY.getAuditBusinessType().getValue());
        logVo.setOperation("修改加工厂");
        logVo.setChangeSummary("修改加工厂资料");
        logVo.setOperatorUserId(SNOWFLAKE_ID + 31);
        logVo.setOperatorUserName("操作员王五");
        JsonNode visibleLogNode = mapper.readTree(mapper.writeValueAsString(logVo));
        assertTrue(visibleLogNode.get("id").isTextual());
        assertTrue(visibleLogNode.get("targetDataId").isTextual());
        assertTrue(visibleLogNode.get("operatorUserId").isTextual());
        assertEquals("操作员王五", visibleLogNode.get("operatorUserName").asText());

        RequestUtil.setPermissionSource(() -> permissionOf(List.of()));
        JsonNode hiddenLogNode = mapper.readTree(mapper.writeValueAsString(logVo));
        assertTrue(hiddenLogNode.has("operation"));
        assertTrue(hiddenLogNode.has("changeSummary"));
        assertFalse(hiddenLogNode.has("operatorUserName"));

        // 4. 审计清洗验证：受控财务与联系敏感字段在审计摘要中独立忽略，不泄露明文
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(new LegacyJsonConfig().legacyJsonMapper());
        String supplierAudit = sanitizer.sanitize(supplier, AuditSanitizationMode.DEFAULT, 4000).value();
        assertFalse(supplierAudit.contains("13900008888"));
        assertFalse(supplierAudit.contains("91310000MA1K88888X"));
        assertFalse(supplierAudit.contains("6222021001123456789"));
    }

    /**
     * 验证真实 FieldRequestAdvice 请求绑定：未知键/重复键/重复别名报 30001、新增缺必填修改权报 30005、
     * 普通更新夹带无权与只读字段静默过滤，以及两棵分类树资源严格隔离不串权。
     *
     * <p>执行流程：步骤一 -> 装配真实 FieldRequestAdvice、GlobalExceptionHandler 与测试控制器 ->
     * 步骤二 -> 验证未知字段、未开放字段、重复 JSON 键与别名重复赋值均返回 30001 ->
     * 步骤三 -> 验证加工厂 6 项必填与供应商 2 项必填任缺一项修改权即先报 30005 ->
     * 步骤四 -> 验证普通更新夹带无权/只读字段（含错误类型）静默忽略且仅合并合法字段 ->
     * 步骤五 -> 验证仅授加工厂分类权时无法查看或新增供应商分类，反之亦然，双树彻底隔离。</p>
     *
     * @throws Exception MockMvc 执行失败时抛出
     */
    @Test
    void enforcesRequestBindingFilteringValidationErrorsAndDualCategoryTreeIsolation() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(exceptionHandler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus-server", SystemEnvironmentEnum.TEST));

        PartnerContractTestController controller = new PartnerContractTestController(fieldAccess);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new FieldRequestAdvice(fieldAccess, mapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // 1. 加工厂新增：6 项必填（name/shortName/email/contactName/contactPhone/address）任缺一项修改权先报 30005
        List<String> factoryRequiredCreate = List.of(
                "name", "shortName", "email", "contactName", "contactPhone", "address"
        );
        String fullFactoryCreateJson = """
                {
                  "name": "测试工厂",
                  "shortName": "测厂",
                  "email": "factory@example.com",
                  "contactName": "王主管",
                  "contactPhone": "13800001111",
                  "address": "浙江省杭州市余杭区1号"
                }
                """;
        for (String missing : factoryRequiredCreate) {
            List<UserPermission.FieldGrant> partialGrants = factoryRequiredCreate.stream()
                    .filter(code -> !code.equals(missing))
                    .map(code -> grant(RESOURCE_FACTORY, code, true, true))
                    .toList();
            RequestUtil.setPermissionSource(() -> permissionOf(partialGrants));
            mockMvc.perform(post("/contract/partner/factory")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fullFactoryCreateJson))
                    .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));
        }

        // 供应商新增：2 项必填（name/supplierType）任缺一项修改权先报 30005
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_SUPPLIER, "name", true, true)
        )));
        mockMvc.perform(post("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"测试供应商\",\"supplierType\":1}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        // 2. 未知键、未开放保留字段键（如 extendStr4/certificates）与重复键报 30001
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_SUPPLIER, "remark", true, true)
        )));
        mockMvc.perform(put("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"extensionVersion\":1,\"remark\":\"正常\",\"unknownKey\":\"x\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"extensionVersion\":1,\"extendStr4\":\"forbidden\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"extensionVersion\":1,\"certificates\":[]}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));
        mockMvc.perform(put("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1001\",\"version\":1,\"extensionVersion\":1,\"remark\":\"a\",\"remark\":\"b\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 独立别名重复提交契约：同一受控字段通过主名与 @JsonAlias 别名重复赋值必须报 30001
        FieldAccess aliasAccess = new FieldAccess(AliasCheckVO.class, AliasCheckUpdateDTO.class);
        ObjectMapper aliasMapper = buildPrimaryMapper(aliasAccess);
        MockMvc aliasMockMvc = MockMvcBuilders.standaloneSetup(new AliasCheckController())
                .setControllerAdvice(new FieldRequestAdvice(aliasAccess, aliasMapper), exceptionHandler)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(aliasMapper))
                .build();
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant("partnerAliasCheck", "remark", true, true)
        )));
        aliasMockMvc.perform(put("/contract/partner/alias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\",\"remark\":\"新备注\",\"memo\":\"冲突别名\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.PARAM_ERROR.getCode()));

        // 3. 普通更新夹带无修改权字段、只读系统字段与专用动作状态字段（甚至带错误 JSON 类型）：静默过滤不写入，原对象不变
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_SUPPLIER, "remark", true, true)
        )));
        mockMvc.perform(put("/contract/partner/supplier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "1001",
                                  "version": 1,
                                  "extensionVersion": 1,
                                  "remark": "已获权更新备注",
                                  "taxRate": {"forged": true},
                                  "status": [0],
                                  "checkState": ["forged"],
                                  "financeName": {"bad": 1},
                                  "sourceTenantId": {"bad": 2},
                                  "createTime": [2026, 12, 23]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("已获权更新备注", controller.lastMergedSupplier.getRemark());
        assertEquals(new BigDecimal("13.0000"), controller.lastMergedSupplier.getTaxRate());
        assertEquals("原备注", controller.lastOriginalSupplier.getRemark());
        assertTrue(controller.lastSubmittedSupplierRemark);
        assertFalse(controller.lastSubmittedSupplierTaxRate);

        // 4. 双分类树严格隔离：仅授加工厂分类权（partnerFactoryCategory），严禁串权到供应商分类（partnerSupplierCategory）
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_FACTORY_CATEGORY, "code", true, true),
                grant(RESOURCE_FACTORY_CATEGORY, "name", true, true)
        )));
        // 序列化隔离：加工厂分类可见 code/name，供应商分类彻底省略 code/name
        PartnerFactoryCategoryVO factoryCategory = new PartnerFactoryCategoryVO();
        factoryCategory.setId(SNOWFLAKE_ID + 40);
        factoryCategory.setVersion(0);
        factoryCategory.setCode("FC-01");
        factoryCategory.setName("华东外发厂");
        PartnerSupplierCategoryVO supplierCategory = new PartnerSupplierCategoryVO();
        supplierCategory.setId(SNOWFLAKE_ID + 41);
        supplierCategory.setVersion(0);
        supplierCategory.setCode("SC-01");
        supplierCategory.setName("华南面料商");

        JsonNode factoryCatNode = mapper.readTree(mapper.writeValueAsString(factoryCategory));
        JsonNode supplierCatNode = mapper.readTree(mapper.writeValueAsString(supplierCategory));
        assertEquals("FC-01", factoryCatNode.get("code").asText());
        assertEquals("华东外发厂", factoryCatNode.get("name").asText());
        assertFalse(supplierCatNode.has("code"));
        assertFalse(supplierCatNode.has("name"));

        // 写入隔离：加工厂分类新增成功，供应商分类新增报 30005；加工厂分类更新夹带建后只读 code 被静默过滤
        mockMvc.perform(post("/contract/partner/factory/category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"FC-02\",\"name\":\"华北加工厂\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("FC-02", controller.lastFactoryCategoryAdded.getCode());

        mockMvc.perform(post("/contract/partner/supplier/category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SC-02\",\"name\":\"华北面料商\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));

        mockMvc.perform(put("/contract/partner/factory/category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"100\",\"version\":1,\"name\":\"改名分类\",\"code\":\"FORGED_CODE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertEquals("改名分类", controller.lastMergedFactoryCategory.getName());

        // 反向验证：仅授供应商分类权时，供应商分类新增放行，加工厂分类新增报 30005
        RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                grant(RESOURCE_SUPPLIER_CATEGORY, "code", true, true),
                grant(RESOURCE_SUPPLIER_CATEGORY, "name", true, true)
        )));
        mockMvc.perform(post("/contract/partner/supplier/category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SC-03\",\"name\":\"华东辅料商\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(post("/contract/partner/factory/category")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"FC-03\",\"name\":\"越权工厂分类\"}"))
                .andExpect(jsonPath("$.code").value(UserErrorCode.NO_PERMISSION.getCode()));
    }

    /**
     * 验证授权叠加与撤销后实时反映至主 ObjectMapper 序列化与三类受控 Excel 导出结果。
     *
     * <p>执行流程：步骤一 -> 构造可变权限源，初始仅授基础编码与名称查看权 ->
     * 步骤二 -> 叠加新增税率、联系人电话与译名授权，核对序列化立即显示且导出工作簿按请求列序输出 ->
     * 步骤三 -> 撤销联系人电话、税率与英语译名授权，核对序列化立即省略且导出自动裁剪已撤权列 ->
     * 步骤四 -> 撤销全部查看权后核对动态列与多语言导出均抛 30005 且零字节输出、不设下载响应头。</p>
     *
     * @throws Exception 序列化或 POI 解析失败时抛出
     */
    @Test
    void reflectsGrantAdditionsAndRevocationsImmediatelyInSerializationAndExcelExports() throws Exception {
        ObjectMapper mapper = buildPrimaryMapper(fieldAccess);
        // 模拟角色与个人授权叠加及撤销的动态权限快照，每次新请求上下文切换均实时生效
        AtomicReference<List<UserPermission.FieldGrant>> activeGrants = new AtomicReference<>(List.of());

        PartnerFactoryVO factoryVo = sampleFactoryVO();
        PartnerFactoryExcelVO factoryExportRow = new PartnerFactoryExcelVO();
        factoryExportRow.setCode("PF2612230001");
        factoryExportRow.setName("示例加工厂");
        factoryExportRow.setTaxRate("13.0000");
        factoryExportRow.setContactPhone("13800001111");

        PartnerSupplierExcelVO supplierExportRow = new PartnerSupplierExcelVO();
        supplierExportRow.setCode("PS2612230001");
        supplierExportRow.setName("示例供应商");
        supplierExportRow.setTaxRate("6.0000");
        supplierExportRow.setContactPhone("13900008888");

        PartnerTranslationExcelVO translationRow = new PartnerTranslationExcelVO();
        translationRow.setCode("PS2612230001");
        translationRow.setName("示例供应商");
        translationRow.setNameTw("示例供應商");
        translationRow.setNameEn("Sample Supplier");
        translationRow.setNameVi("Nha cung cap mau");
        translationRow.setNameJa("サンプル仕入先");

        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            // 阶段一：初始仅授基础编码与名称查看权
            activeGrants.set(List.of(
                    grant(RESOURCE_FACTORY, "code", true, false),
                    grant(RESOURCE_FACTORY, "name", true, false),
                    grant(RESOURCE_SUPPLIER, "code", true, false),
                    grant(RESOURCE_SUPPLIER, "name", true, false)
            ));
            bindRequestPermission(activeGrants);

            JsonNode initialFactory = mapper.readTree(mapper.writeValueAsString(factoryVo));
            assertTrue(initialFactory.has("code"));
            assertTrue(initialFactory.has("name"));
            assertFalse(initialFactory.has("taxRate"));
            assertFalse(initialFactory.has("contactPhone"));

            // 阶段二：模拟个人/角色授权叠加（新增工厂税率与电话、供应商税率及繁/英译名查看权）
            activeGrants.set(List.of(
                    grant(RESOURCE_FACTORY, "code", true, false),
                    grant(RESOURCE_FACTORY, "name", true, false),
                    grant(RESOURCE_FACTORY, "taxRate", true, false),
                    grant(RESOURCE_FACTORY, "contactPhone", true, false),
                    grant(RESOURCE_SUPPLIER, "code", true, false),
                    grant(RESOURCE_SUPPLIER, "name", true, false),
                    grant(RESOURCE_SUPPLIER, "taxRate", true, false),
                    grant(RESOURCE_SUPPLIER, "nameTw", true, false),
                    grant(RESOURCE_SUPPLIER, "nameEn", true, false)
            ));
            bindRequestPermission(activeGrants);

            // 序列化立即反映新叠加字段
            JsonNode expandedFactory = mapper.readTree(mapper.writeValueAsString(factoryVo));
            assertEquals("13.0000", expandedFactory.get("taxRate").asText());
            assertEquals("13800001111", expandedFactory.get("contactPhone").asText());

            // 工厂当前页动态列导出按请求列序 [taxRate, name, contactPhone] 完整输出 3 列
            MockHttpServletResponse expandedFactoryResp = new MockHttpServletResponse();
            ExcelUtil.exportExcel(expandedFactoryResp, "加工厂导出.xlsx", PartnerFactoryExcelVO.class,
                    List.of(factoryExportRow), List.of("taxRate", "name", "contactPhone"));
            assertWorkbookRow(expandedFactoryResp.getContentAsByteArray(), "加工厂导出",
                    List.of("税率(%)", "名称", "联系电话"),
                    List.of("13.0000", "示例加工厂", "13800001111"));

            // 供应商多语言导出输出获权的 4 列（编号、名称、繁体中文、英语）
            MockHttpServletResponse expandedTransResp = new MockHttpServletResponse();
            ExcelUtil.exportExcel(expandedTransResp, "供应商多语言.xlsx", "多语言", PartnerTranslationExcelVO.class,
                    List.of(translationRow));
            assertWorkbookRow(expandedTransResp.getContentAsByteArray(), "多语言",
                    List.of("编号", "名称", "繁体中文", "英语"),
                    List.of("PS2612230001", "示例供应商", "示例供應商", "Sample Supplier"));

            // 阶段三：撤销工厂 contactPhone、供应商 taxRate 与 nameEn 查看权，核对序列化与导出实时裁剪
            activeGrants.set(List.of(
                    grant(RESOURCE_FACTORY, "code", true, false),
                    grant(RESOURCE_FACTORY, "name", true, false),
                    grant(RESOURCE_FACTORY, "taxRate", true, false),
                    grant(RESOURCE_SUPPLIER, "code", true, false),
                    grant(RESOURCE_SUPPLIER, "name", true, false),
                    grant(RESOURCE_SUPPLIER, "nameTw", true, false)
            ));
            bindRequestPermission(activeGrants);

            JsonNode revokedFactory = mapper.readTree(mapper.writeValueAsString(factoryVo));
            assertEquals("13.0000", revokedFactory.get("taxRate").asText());
            assertFalse(revokedFactory.has("contactPhone"));

            // 客户端即使沿用旧列序请求导出，已撤权的 contactPhone 立即被服务端裁剪
            MockHttpServletResponse revokedFactoryResp = new MockHttpServletResponse();
            ExcelUtil.exportExcel(revokedFactoryResp, "加工厂导出.xlsx", PartnerFactoryExcelVO.class,
                    List.of(factoryExportRow), List.of("taxRate", "contactPhone", "name"));
            assertWorkbookRow(revokedFactoryResp.getContentAsByteArray(), "加工厂导出",
                    List.of("税率(%)", "名称"),
                    List.of("13.0000", "示例加工厂"));

            // 供应商当前页导出裁剪已撤权的 taxRate 与未授的 contactPhone，仅留 name 与 code（保持请求顺序）
            MockHttpServletResponse revokedSupplierResp = new MockHttpServletResponse();
            ExcelUtil.exportExcel(revokedSupplierResp, "供应商导出.xlsx", PartnerSupplierExcelVO.class,
                    List.of(supplierExportRow), List.of("name", "taxRate", "contactPhone", "code"));
            assertWorkbookRow(revokedSupplierResp.getContentAsByteArray(), "供应商导出",
                    List.of("名称", "编码"),
                    List.of("示例供应商", "PS2612230001"));

            // 多语言导出同步裁剪已撤权的英语列
            MockHttpServletResponse revokedTransResp = new MockHttpServletResponse();
            ExcelUtil.exportExcel(revokedTransResp, "供应商多语言.xlsx", "多语言", PartnerTranslationExcelVO.class,
                    List.of(translationRow));
            assertWorkbookRow(revokedTransResp.getContentAsByteArray(), "多语言",
                    List.of("编号", "名称", "繁体中文"),
                    List.of("PS2612230001", "示例供应商", "示例供應商"));

            // 阶段四：全部查看权撤销后，导出立即抛出 30005 且不写文件流、不设下载头
            activeGrants.set(List.of());
            bindRequestPermission(activeGrants);

            MockHttpServletResponse deniedFactoryResp = new MockHttpServletResponse();
            BusinessException factoryDenied = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(deniedFactoryResp, "无权.xlsx", PartnerFactoryExcelVO.class,
                            List.of(factoryExportRow), List.of("code", "name")));
            assertEquals(UserErrorCode.NO_PERMISSION, factoryDenied.getErrorCode());
            assertEquals(0, deniedFactoryResp.getContentAsByteArray().length);
            assertNull(deniedFactoryResp.getHeader("Content-Disposition"));

            MockHttpServletResponse deniedTransResp = new MockHttpServletResponse();
            BusinessException transDenied = assertThrows(BusinessException.class,
                    () -> ExcelUtil.exportExcel(deniedTransResp, "无权多语.xlsx", "多语言", PartnerTranslationExcelVO.class,
                            List.of(translationRow)));
            assertEquals(UserErrorCode.NO_PERMISSION, transDenied.getErrorCode());
            assertEquals(0, deniedTransResp.getContentAsByteArray().length);
            assertNull(deniedTransResp.getHeader("Content-Disposition"));
        }
    }

    /**
     * 使用生产 JsonConfig 无参 customizer 构建主 ObjectMapper。
     *
     * <p>执行流程：步骤一 -> 构造 JsonConfig 并注入字段权限注册表 ->
     * 步骤二 -> 应用 customizer 构建主 ObjectMapper 返回。</p>
     *
     * @param access 字段权限注册表
     * @return 主 ObjectMapper 实例
     */
    private static ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig config = new JsonConfig();
        ReflectionTestUtils.setField(config, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        config.customizer().customize(builder);
        return builder.build();
    }

    /**
     * 刷新当前请求上下文以模拟一次新请求进入，并绑定最新权限快照与有效会话校验器。
     *
     * <p>执行流程：步骤一 -> 清理旧请求线程上下文（清除请求内权限缓存） ->
     * 步骤二 -> 注册最新权限源与通过校验的会话校验器。</p>
     *
     * @param activeGrants 当前最新授权快照引用
     */
    private static void bindRequestPermission(AtomicReference<List<UserPermission.FieldGrant>> activeGrants) {
        RequestUtil.remove();
        RequestUtil.setSessionVerifier(() -> {
            // 模拟有效登录态复核通过
        });
        RequestUtil.setPermissionSource(() -> permissionOf(activeGrants.get()));
    }

    /**
     * 使用 Apache POI 读回导出工作簿并核对页签名、表头列序与首行数据值。
     *
     * <p>执行流程：步骤一 -> 解析 XLSX 字节流获取首张工作表 ->
     * 步骤二 -> 核对工作表名称、列数、每列表头标题与首行单元格内容完全一致。</p>
     *
     * @param workbookBytes  导出的 XLSX 文件字节
     * @param expectedSheet  预期工作表名称
     * @param expectedHeads  预期表头标题有序列表
     * @param expectedValues 预期首行数据值有序列表
     * @throws Exception POI 解析工作簿失败时抛出
     */
    private static void assertWorkbookRow(byte[] workbookBytes, String expectedSheet,
                                          List<String> expectedHeads, List<String> expectedValues) throws Exception {
        assertTrue(workbookBytes.length > 0, "导出工作簿字节流不能为空");
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(workbookBytes))) {
            assertEquals(expectedSheet, workbook.getSheetName(0));
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            Row dataRow = sheet.getRow(1);
            assertEquals(expectedHeads.size(), headerRow.getPhysicalNumberOfCells());
            assertEquals(expectedValues.size(), dataRow.getPhysicalNumberOfCells());
            for (int index = 0; index < expectedHeads.size(); index++) {
                assertEquals(expectedHeads.get(index), headerRow.getCell(index).getStringCellValue());
                assertEquals(expectedValues.get(index), dataRow.getCell(index).getStringCellValue());
            }
        }
    }

    /**
     * 构造包含雪花主键、小数数值与敏感联系信息的测试加工厂 VO 样本。
     *
     * <p>执行流程：步骤一 -> 填充定位字段、基础资料、高精度小数与派生名称后返回。</p>
     *
     * @return 测试加工厂 VO
     */
    private static PartnerFactoryVO sampleFactoryVO() {
        PartnerFactoryVO vo = new PartnerFactoryVO();
        vo.setId(SNOWFLAKE_ID);
        vo.setVersion(2);
        vo.setExtensionVersion(3);
        vo.setArchiveType(PartnerArchiveEnum.FACTORY_VALUE);
        vo.setCode("PF2612230001");
        vo.setName("示例加工厂");
        vo.setShortName("示例厂");
        vo.setTypeIds(List.of(SNOWFLAKE_ID + 1));
        vo.setTypeNames(List.of("车缝外发"));
        vo.setCategoryIds(List.of(SNOWFLAKE_ID + 2));
        vo.setCategoryNames(List.of("华东分类"));
        vo.setContactPhone("13800001111");
        vo.setBankAccount1("6222021001999999999");
        vo.setProduceEfficiency(new BigDecimal("1.25"));
        vo.setTaxRate(new BigDecimal("13.0000"));
        vo.setInvoiceTax(new BigDecimal("0.00"));
        vo.setDiscountRate(new BigDecimal("9.5000"));
        vo.setCreateBy(SNOWFLAKE_ID + 9);
        vo.setCreateByName("创建人张三");
        vo.setUpdateByName("修改人李四");
        vo.setCreateTime(LocalDateTime.of(2026, 12, 23, 10, 0, 0));
        vo.setIsGenCustomer(1);
        vo.setCustomerId(SNOWFLAKE_ID + 8);
        vo.setCustomerCode("CU2612230001");
        vo.setCustomerName("示例客户");
        return vo;
    }

    /**
     * 构造包含雪花主键、小数数值、审核信息与敏感税号账号的测试供应商 VO 样本。
     *
     * <p>执行流程：步骤一 -> 填充定位字段、财务税务字段、审核人姓名与敏感账号后返回。</p>
     *
     * @return 测试供应商 VO
     */
    private static PartnerSupplierVO sampleSupplierVO() {
        PartnerSupplierVO vo = new PartnerSupplierVO();
        vo.setId(SNOWFLAKE_ID + 20);
        vo.setVersion(1);
        vo.setExtensionVersion(1);
        vo.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        vo.setCode("PS2612230001");
        vo.setName("示例供应商");
        vo.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        vo.setNameTw("示例供應商");
        vo.setContactPhone("13900008888");
        vo.setEnterpriseTaxNumber("91310000MA1K88888X");
        vo.setBankAccount1("6222021001123456789");
        vo.setPayTypeId(SNOWFLAKE_ID + 21);
        vo.setPayTypeName("月结30天");
        vo.setTaxRate(new BigDecimal("6.0000"));
        vo.setScore(new BigDecimal("0.00"));
        vo.setCheckState(PartnerSupplierEnum.AUDIT_CHECKED);
        vo.setCheckBy(SNOWFLAKE_ID + 22);
        vo.setCheckByName("审核人李四");
        vo.setCreateBy(SNOWFLAKE_ID + 23);
        vo.setCreateByName("创建人张三");
        vo.setStatus(PartnerAccountEnum.STATUS_ENABLED);
        return vo;
    }

    /**
     * 构造单个资源字段授权项。
     *
     * <p>执行流程：步骤一 -> 创建并返回 FieldGrant 实例。</p>
     *
     * @param resourceCode 业务资源标识
     * @param fieldCode    业务字段标识
     * @param canView      是否可查看
     * @param canEdit      是否可修改
     * @return 字段授权项
     */
    private static UserPermission.FieldGrant grant(String resourceCode, String fieldCode, boolean canView, boolean canEdit) {
        return new UserPermission.FieldGrant(resourceCode, fieldCode, canView, canEdit);
    }

    /**
     * 构造仅包含指定字段授权列表的测试权限对象。
     *
     * <p>执行流程：步骤一 -> 创建 UserPermission 并写入字段授权列表返回。</p>
     *
     * @param grants 字段授权列表
     * @return 测试权限对象
     */
    private static UserPermission permissionOf(List<UserPermission.FieldGrant> grants) {
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(new ArrayList<>(grants));
        return permission;
    }

    /**
     * 用于验证启动期拒绝为只读系统字段（checkBy/sourceTenantId）声明写入口的违规测试 DTO。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    @FieldResource(value = RESOURCE_SUPPLIER, purpose = FieldResource.Purpose.UPDATE)
    static class IllegalReadOnlyWriteDTO {

        /** 定位主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 违规映射只读系统字段 checkBy 到编辑入口。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Long checkBy;
    }

    /**
     * 用于验证受控字段多别名重复提交报 30001 的测试输出模型。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    @FieldResource(value = "partnerAliasCheck", name = "别名测试资源", purpose = FieldResource.Purpose.OUTPUT)
    static class AliasCheckVO {

        /** 主键 ID。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 可编辑备注字段定义。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 1)
        private String remark;
    }

    /**
     * 用于验证同一受控字段主名与 @JsonAlias 别名同时出现报 30001 的测试更新模型。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    @FieldResource(value = "partnerAliasCheck", purpose = FieldResource.Purpose.UPDATE)
    static class AliasCheckUpdateDTO {

        /** 主键 ID。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 带 JSON 别名的备注字段。 */
        @JsonAlias("memo")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String remark;
    }

    /**
     * 别名冲突测试局部控制器。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @RestController
    static class AliasCheckController {

        /**
         * 接收别名更新请求并返回成功响应。
         *
         * <p>执行流程：步骤一 -> 直接返回成功响应。</p>
         *
         * @param dto 别名更新请求体
         * @return 空成功响应
         */
        @PutMapping("/contract/partner/alias")
        public ResponseDTO<String> update(@RequestBody AliasCheckUpdateDTO dto) {
            return ResponseDTO.ok();
        }
    }

    /**
     * 测试往来单位各类真实 DTO 经 FieldRequestAdvice 绑定及原值合并行为的局部控制器。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @RestController
    static class PartnerContractTestController {

        private final FieldAccess fieldAccess;

        /** 最近一次成功绑定的加工厂分类新增参数。 */
        private PartnerFactoryCategoryAddDTO lastFactoryCategoryAdded;

        /** 最近一次合并后的加工厂分类更新副本。 */
        private PartnerFactoryCategoryUpdateDTO lastMergedFactoryCategory;

        /** 最近一次供应商编辑使用的原值快照。 */
        private PartnerSupplierUpdateDTO lastOriginalSupplier;

        /** 最近一次供应商编辑合并后的副本。 */
        private PartnerSupplierUpdateDTO lastMergedSupplier;

        /** 最近一次供应商编辑中 remark 是否被标记为合法已提交。 */
        private boolean lastSubmittedSupplierRemark;

        /** 最近一次供应商编辑中 taxRate 是否被标记为合法已提交。 */
        private boolean lastSubmittedSupplierTaxRate;

        /**
         * 构造绑定真实 FieldAccess 的契约测试控制器。
         *
         * <p>执行流程：步骤一 -> 保存生产 FieldAccess 注册表引用。</p>
         *
         * @param fieldAccess 字段权限注册表
         */
        PartnerContractTestController(FieldAccess fieldAccess) {
            this.fieldAccess = fieldAccess;
        }

        /**
         * 模拟加工厂新增入口。
         *
         * <p>执行流程：步骤一 -> 接收经 FieldRequestAdvice 过滤与 @Valid 校验后的新增参数并返回成功。</p>
         *
         * @param dto 加工厂新增请求参数
         * @return 成功响应
         */
        @PostMapping("/contract/partner/factory")
        public ResponseDTO<String> addFactory(@Valid @RequestBody PartnerFactoryAddDTO dto) {
            return ResponseDTO.ok();
        }

        /**
         * 模拟供应商新增入口。
         *
         * <p>执行流程：步骤一 -> 接收经 FieldRequestAdvice 过滤与 @Valid 校验后的新增参数并返回成功。</p>
         *
         * @param dto 供应商新增请求参数
         * @return 成功响应
         */
        @PostMapping("/contract/partner/supplier")
        public ResponseDTO<String> addSupplier(@Valid @RequestBody PartnerSupplierAddDTO dto) {
            return ResponseDTO.ok();
        }

        /**
         * 模拟供应商普通更新入口并执行真实 fieldAccess.merge 与 submitted 记录。
         *
         * <p>执行流程：步骤一 -> 构造含原备注与原税率的原值对象 ->
         * 步骤二 -> 调用 fieldAccess.merge 合并合法已提交字段并记录提交标志 -> 步骤三 -> 返回成功响应。</p>
         *
         * @param dto 供应商更新请求参数
         * @return 成功响应
         */
        @PutMapping("/contract/partner/supplier")
        public ResponseDTO<String> updateSupplier(@Valid @RequestBody PartnerSupplierUpdateDTO dto) {
            // 构造原值快照以验证未授权或未提交字段保持原值不变
            PartnerSupplierUpdateDTO original = new PartnerSupplierUpdateDTO();
            original.setId(1001L);
            original.setVersion(1);
            original.setExtensionVersion(1);
            original.setName("原供应商名");
            original.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
            original.setTaxRate(new BigDecimal("13.0000"));
            original.setRemark("原备注");
            this.lastOriginalSupplier = original;
            this.lastSubmittedSupplierRemark = fieldAccess.submitted(dto, "remark");
            this.lastSubmittedSupplierTaxRate = fieldAccess.submitted(dto, "taxRate");
            this.lastMergedSupplier = fieldAccess.merge(original, dto);
            return ResponseDTO.ok();
        }

        /**
         * 模拟加工厂分类新增入口。
         *
         * <p>执行流程：步骤一 -> 保存绑定结果并返回成功响应。</p>
         *
         * @param dto 加工厂分类新增请求参数
         * @return 成功响应
         */
        @PostMapping("/contract/partner/factory/category")
        public ResponseDTO<String> addFactoryCategory(@Valid @RequestBody PartnerFactoryCategoryAddDTO dto) {
            this.lastFactoryCategoryAdded = dto;
            return ResponseDTO.ok();
        }

        /**
         * 模拟加工厂分类更新入口并执行真实原值合并。
         *
         * <p>执行流程：步骤一 -> 构造原分类对象 -> 步骤二 -> 调用 fieldAccess.merge 并保存合并副本返回成功。</p>
         *
         * @param dto 加工厂分类更新请求参数
         * @return 成功响应
         */
        @PutMapping("/contract/partner/factory/category")
        public ResponseDTO<String> updateFactoryCategory(@Valid @RequestBody PartnerFactoryCategoryUpdateDTO dto) {
            PartnerFactoryCategoryUpdateDTO original = new PartnerFactoryCategoryUpdateDTO();
            original.setId(100L);
            original.setVersion(1);
            original.setName("原分类名");
            original.setSortOrder(1);
            this.lastMergedFactoryCategory = fieldAccess.merge(original, dto);
            return ResponseDTO.ok();
        }

        /**
         * 模拟供应商分类新增入口。
         *
         * <p>执行流程：步骤一 -> 接收绑定结果并返回成功响应。</p>
         *
         * @param dto 供应商分类新增请求参数
         * @return 成功响应
         */
        @PostMapping("/contract/partner/supplier/category")
        public ResponseDTO<String> addSupplierCategory(@Valid @RequestBody PartnerSupplierCategoryAddDTO dto) {
            return ResponseDTO.ok();
        }
    }

    /**
     * 用于验证超级管理员对只读字段保护边界的轻量请求用户桩对象。
     *
     * @author lzl
     * @since 2026/12/23
     */
    private static final class StubAdminUser implements RequestUser {

        /** 模拟管理员主键 ID。 */
        private final Long userId;

        /** 超级管理员标识。 */
        private final boolean administrator;

        /**
         * 构造测试请求用户桩。
         *
         * <p>执行流程：步骤一 -> 保存用户 ID 与超级管理员标志。</p>
         *
         * @param userId        用户主键 ID
         * @param administrator 是否超级管理员
         */
        private StubAdminUser(Long userId, boolean administrator) {
            this.userId = userId;
            this.administrator = administrator;
        }

        @Override
        public Long getId() {
            return userId;
        }

        @Override
        public String getUserName() {
            return "admin";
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
            return administrator;
        }
    }
}
