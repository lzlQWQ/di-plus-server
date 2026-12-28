package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.dao.BasicBankAccountDao;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.impl.BasicBankAccountServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.customer.controller.admin.CustomerArchiveController;
import com.diluxue.diplus.boot.module.business.partner.factory.controller.admin.PartnerFactoryController;
import com.diluxue.diplus.boot.module.business.partner.supplier.controller.admin.PartnerSupplierController;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.SupplyController;
import com.diluxue.diplus.boot.module.business.basic.company.service.impl.BasicCompanyServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.country.service.impl.BasicCountryServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.impl.BasicCurrencyServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyAddDTO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.boot.config.MvcConfig;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 基础档案授权、输入和审计契约。
 * @author Codex
 * @since 2026/12/23
 */
class BasicArchiveTest {
    /** 执行流程：锁定已引用的币种 -> 尝试删除和改码 -> 检查两次拒绝均使用固定提示。 */
    @Test
    void financeCurrencyCannotBeDeletedOrRecoded() {
        // 模拟调用者有改码权限，避免字段裁剪掩盖引用校验。
        var fields = mock(FieldAccess.class);
        // 仅替换底层映射，实际走币种编辑和删除入口。
        var dao = mock(BasicCurrencyDao.class);
        // 命中引用后不应进入默认币种替换或工艺路线查询。
        var service = new BasicCurrencyServiceImpl(fields, null, null);
        // 使用与实际服务相同的父类映射入口。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 同一主键的历史财务单据仍按旧编码归集。
        var old = new BasicCurrencyEntity();
        // 标识待改码的历史期间。
        old.setId(71L);
        old.setCode("CNY");
        // 锁内版本匹配，仅财务引用阻止保存。
        when(dao.lockVersion(71L)).thenReturn(2);
        when(dao.selectById(71L)).thenReturn(old);
        when(dao.referenced(71L)).thenReturn(true);
        // 两种操作共用同一版本。
        var input = new BasicCurrencyUpdateDTO();
        // 以新编码触发编辑入口的引用检查。
        input.setId(71L);
        input.setVersion(2);
        input.setCode("USD");
        // 仅模拟字段合并，其余校验走真实服务。
        when(fields.merge(any(BasicCurrencyUpdateDTO.class), same(input))).thenReturn(input);
        // 删除和改码均拒绝，不回传单号、旧币种或业务金额。
        assertEquals("币种已被引用，不能删除或更换编码", assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        assertEquals("币种已被引用，不能删除或更换编码", assertThrows(BusinessException.class, () -> service.update(input)).getMessage());
        // 两次独立操作各自执行引用检查。
        verify(dao, times(2)).referenced(71L);
    }

    /** 执行流程：锁定收款账户 -> 模拟命中历史单据 -> 仅返回固定提示并终止写入。 */
    @Test
    void financeAccountCannotBeDeleted() {
        // 删除入口仅需要档案行和引用存在性。
        var dao = mock(BasicBankAccountDao.class);
        // 操作不改写业务字段。
        var service = new BasicBankAccountServiceImpl(mock(FieldAccess.class));
        // 复用真实删除流程。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 历史收款关联的独立主键。
        var row = new BasicBankAccountEntity();
        // 在行锁及版本匹配后命中引用。
        row.setId(72L);
        when(dao.lockVersion(72L)).thenReturn(1);
        when(dao.selectById(72L)).thenReturn(row);
        when(dao.usedByOrder(72L)).thenReturn(true);
        // 提交前端读取到的版本。
        var input = new BasicBankAccountUpdateDTO();
        // 匹配同一账户，排除版本冲突等其他失败。
        input.setId(72L);
        input.setVersion(1);
        // 拒绝时不带账户或单号。
        assertEquals("已有单据引用，不能删除", assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
    }

    /** 执行流程：读取往来单位及科目控制器 -> 筛出删除路由 -> 仅允许独立明细的既有删除入口。 */
    @Test
    void partnerAndSubjectMastersHaveNoDeleteRoute() {
        // 财务及库存按主档键保留历史，生产线、付款方式与附件另有独立约束。
        Map.of(CustomerArchiveController.class, List.of(), SupplyController.class, List.of(),
                PartnerSupplierController.class, List.of("/attachments", "/pay-types"),
                PartnerFactoryController.class, List.of("/lines")).forEach((type, allowed) -> {
            // 解析 Spring 组合注解，覆盖 DeleteMapping 和显式 DELETE 方法。
            var paths = Arrays.stream(type.getDeclaredMethods())
                    .map(method -> AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class))
                    .filter(Objects::nonNull)
                    .filter(mapping -> Arrays.asList(mapping.method()).contains(RequestMethod.DELETE))
                    .flatMap(mapping -> mapping.path().length == 0 ? Stream.of("") : Arrays.stream(mapping.path()))
                    .sorted().toList();
            // 若将来增加主档删除，须先实现相应反向引用保护。
            assertEquals(allowed, paths, type.getSimpleName());
        });
    }

    /** 新增、编辑和输出必须在真实授权目录可解析。 */
    @Test
    void everyFieldRegistered() {
        FieldAccess access = MvcConfig.fieldAccess();
        assertTrue(access.isInputType(BasicCurrencyAddDTO.class));
        assertTrue(access.isInputType(BasicCurrencyUpdateDTO.class));
        assertTrue(access.definition("basicCurrency", "code").editable());
        assertTrue(access.definition("basicCurrency", "name").editable());
        assertTrue(access.definition("basicCurrency", "symbol").editable());
        assertTrue(access.definition("basicCurrency", "baseFlag").editable());
        assertTrue(access.definition("basicCurrency", "exchangeRate").editable());
        assertTrue(access.definition("basicCurrency", "exchangeRateType").editable());
        assertTrue(access.definition("basicCurrency", "inExchangeRate").editable());
        assertTrue(access.definition("basicCurrency", "outExchangeRate").editable());
        assertTrue(access.definition("basicCurrency", "beginDate").editable());
        assertTrue(access.definition("basicCurrency", "endDate").editable());
        assertFalse(access.definition("basicCurrency", "createBy").editable());
        assertTrue(access.isInputType(BasicCountryAddDTO.class));
        assertTrue(access.isInputType(BasicCountryUpdateDTO.class));
        assertTrue(access.definition("basicCountry", "name").editable());
        assertTrue(access.definition("basicCountry", "shortCode").editable());
        assertTrue(access.definition("basicCountry", "enName").editable());
        assertTrue(access.definition("basicCountry", "parentId").editable());
        assertTrue(access.definition("basicCountry", "sortOrder").editable());
        assertTrue(access.definition("basicCountry", "gspFormName").editable());
        assertTrue(access.definition("basicCountry", "gspFormNo").editable());
        assertTrue(access.definition("basicCountry", "categoryIdentification").editable());
        assertTrue(access.definition("basicCountry", "tagCategory").editable());
        assertTrue(access.definition("basicCountry", "mainLabel").editable());
        assertTrue(access.definition("basicCountry", "washedLabel").editable());
        assertTrue(access.definition("basicCountry", "sizeLabel").editable());
        assertTrue(access.definition("basicCountry", "listingLabel").editable());
        assertTrue(access.definition("basicCountry", "nameEn").editable());
        assertTrue(access.definition("basicCountry", "nameTw").editable());
        assertTrue(access.definition("basicCountry", "nameJa").editable());
        assertTrue(access.definition("basicCountry", "nameVi").editable());
        assertFalse(access.definition("basicCountry", "createBy").editable());
        assertTrue(access.isInputType(BasicCompanyAddDTO.class));
        assertTrue(access.isInputType(BasicCompanyUpdateDTO.class));
        assertTrue(access.definition("basicCompany", "code").editable());
        assertTrue(access.definition("basicCompany", "name").editable());
        assertTrue(access.definition("basicCompany", "shortName").editable());
        assertTrue(access.definition("basicCompany", "disabledFlag").editable());
        assertTrue(access.definition("basicCompany", "linkName").editable());
        assertTrue(access.definition("basicCompany", "linkTel").editable());
        assertTrue(access.definition("basicCompany", "companyAddress").editable());
        assertTrue(access.definition("basicCompany", "currencyId").editable());
        assertTrue(access.definition("basicCompany", "settleCurrencyId").editable());
        assertTrue(access.definition("basicCompany", "multipleVouchers").editable());
        assertTrue(access.definition("basicCompany", "taxNo").editable());
        assertTrue(access.definition("basicCompany", "bankName").editable());
        assertTrue(access.definition("basicCompany", "bankAccount").editable());
        assertTrue(access.definition("basicCompany", "bankAddress").editable());
        assertTrue(access.definition("basicCompany", "sealFileId").editable());
        assertTrue(access.definition("basicCompany", "nameEn").editable());
        assertTrue(access.definition("basicCompany", "nameTw").editable());
        assertTrue(access.definition("basicCompany", "nameJa").editable());
        assertTrue(access.definition("basicCompany", "nameVi").editable());
        assertFalse(access.definition("basicCompany", "createBy").editable());

    }

    /** 最小非零汇率必须无损，零和超精度不得通过。 */
    @Test
    void precisePositiveRates() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var dto = new BasicCurrencyAddDTO();
            dto.setCode("OLD/01");
            dto.setName("示例");
            dto.setExchangeRate(new BigDecimal("0.0000000001"));
            assertTrue(validator.validate(dto).isEmpty());
            dto.setExchangeRate(BigDecimal.ZERO);
            assertFalse(validator.validate(dto).isEmpty());
            dto.setExchangeRate(new BigDecimal("0.00000000001"));
            assertFalse(validator.validate(dto).isEmpty());
        }
    }

    /** 无编码可建公司；币种必须明确提交编码。 */
    @Test
    void codeRequirements() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var company = new BasicCompanyAddDTO();
            company.setName("公司");
            assertTrue(validator.validate(company).isEmpty());
            var money = new BasicCurrencyAddDTO();
            money.setName("币种");
            money.setExchangeRate(BigDecimal.ONE);
            assertFalse(validator.validate(money).isEmpty());
        }
    }

    /** 对操作入口逐个验证变更日志归属。 */
    @Test
    void writeActionsAreAudited() {
        for (var type : java.util.List.of(BasicCurrencyServiceImpl.class, BasicCountryServiceImpl.class, BasicCompanyServiceImpl.class)) {
            for (var method : type.getDeclaredMethods()) {
                if (method.getName().matches("create|update|delete|updatePosition|updateStatus")) {
                    assertNotNull(method.getAnnotation(DataChangeAudit.class), method::toString);
                }
            }
        }
    }

    @Test
    void registersPartnerReferencesAndCurrencyPermissions() {
        var access = MvcConfig.fieldAccess();
        for (String owner : java.util.List.of("partnerFactory", "partnerSupplier")) {
            for (String key : java.util.List.of("exchangeRate", "currencyId", "orderCompanyIds")) {
                assertTrue(access.definition(owner, key).editable());
            }
        }
        assertTrue(access.definition("partnerFactory", "countryRegion").editable());
        assertTrue(access.definition("partnerFactory", "payCompanyId").editable());
        assertTrue(access.definition("partnerSupplier", "countryId").editable());
        assertTrue(access.definition("basicCurrency", "standardId").editable());
        assertTrue(access.definition("basicCurrency", "defaultFlag").editable());
        assertFalse(access.catalog().stream().anyMatch(d -> "partnerSupplier".equals(d.resourceCode())
                && "payCompanyId".equals(d.fieldCode())));
    }
}
