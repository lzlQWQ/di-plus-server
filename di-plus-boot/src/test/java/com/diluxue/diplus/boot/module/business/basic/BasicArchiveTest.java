package com.diluxue.diplus.boot.module.business.basic;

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

import static org.junit.jupiter.api.Assertions.*;

/**
 * 基础档案授权、输入和审计契约。
 * @author Codex
 * @since 2026/12/23
 */
class BasicArchiveTest {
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
