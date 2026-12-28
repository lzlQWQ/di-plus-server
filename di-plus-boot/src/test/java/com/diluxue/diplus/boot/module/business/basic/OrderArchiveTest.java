package com.diluxue.diplus.boot.module.business.basic;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.product.standard.domain.entity.ProductStandardEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountImportDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountImporter;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantImportDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantImporter;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardImportDTO;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardImporter;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardService;
import com.diluxue.diplus.boot.module.business.product.standard.service.impl.ProductStandardServiceImpl;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 单据前置档案的权限、导入纠错和历史数据边界。 */
class OrderArchiveTest {
    @BeforeAll
    static void initializeImportProjections() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "order-archives");
        TableInfoHelper.initTableInfo(assistant, BasicBankAccountEntity.class);
        TableInfoHelper.initTableInfo(assistant, BasicCovenantEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductStandardEntity.class);
    }

    @Test
    void newArchiveGrantsStayIndependentAndComplete() {
        var access = MvcConfig.fieldAccess();
        Map.of(
                "basicCovenant", List.of("name", "covenantType", "defaultFlag", "payType", "covenant", "covenantEn", "covenantTw"),
                "basicBankAccount", List.of("name", "bankName", "bankAccount", "accountOwner", "voucherSubjectName", "creditLimit", "remark"),
                "productStandard", List.of("name", "standard", "safe")
        ).forEach((resource, keys) -> {
            keys.forEach(key -> {
                assertTrue(access.definition(resource, key).editable());
                assertTrue(access.definition(resource + "Create", key).editable());
            });
            assertFalse(access.definition(resource, "createTime").editable());
            assertFalse(access.definition(resource, "updateBy").editable());
            assertNull(access.definition(resource + "Create", "disabledFlag"));
            assertNull(access.definition(resource, "id"));
        });
    }

    @Test
    void covenantSeparatesTypesAndProtectsDefaultsPerPaymentMethod() {
        var service = mock(BasicCovenantService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var importer = new BasicCovenantImporter(factory.getValidator(), service, allFields());
            var first = covenant("1", "月结");
            var other = covenant("2", "月结");
            var conflict = covenant("面料采购单", "月结");
            var req = request(first, other, conflict);
            var failed = importer.importRows(req);
            assertEquals(0, failed.getSavedCount());
            assertEquals(List.of("name", "defaultFlag"), failed.getRows().get(2).getInvalidFields());
            verify(service, never()).saveImported(anyList());
            conflict.setName("现结条款");
            conflict.setPayType("现结");
            assertEquals(3, importer.importRows(req).getSavedCount());
            verify(service).saveImported(argThat(rows -> "面料采购单".equals(rows.get(0).getCovenantType())
                    && "辅料采购单".equals(rows.get(1).getCovenantType())));
            other.setCovenantType("unknown");
            assertTrue(importer.importRows(req).getRows().get(1).getInvalidFields().contains("covenantType"));
        }
    }

    /** 执行流程：混合新旧类型导入 -> 核对同名同付款方式按类型分离 -> 拒绝猜测编号与非根单。 */
    @Test
    void allowsCooperationRootsWithoutRenumberingLegacyTypes() {
        // 验证公共导入实际传入持久层的类型名称。
        var service = mock(BasicCovenantService.class);
        // 复用真实校验器及导入器，避免跳过框架业务检查。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 三类根单允许使用同名条款。
            var importer = new BasicCovenantImporter(factory.getValidator(), service, allFields());
            // 原版编号 4 必须继续对应外协加工单。
            var request = request(covenant("4", "月结"), covenant("成品外购单", "月结"), covenant("物料加工单", "月结"));
            // 同批次可独立设置默认付款条款。
            assertEquals(3, importer.importRows(request).getSavedCount());
            // 名称顺序必须与原始数据行一一对应。
            verify(service).saveImported(argThat(rows -> rows.stream().map(row -> row.getCovenantType()).toList()
                    .equals(List.of("外协加工单", "成品外购单", "物料加工单"))));
            // 未确认的历史编号不能创建错误关联。
            assertNull(BasicCovenantService.importType("5"));
            // 外协子单沿用来源，不允许直接配置合同。
            assertNull(BasicCovenantService.importType("外协入库单"));
        }
    }

    @Test
    void bankAccountRejectsDuplicatesAndRetainsLeadingZerosAndPrecision() {
        var service = mock(BasicBankAccountService.class);
        var fields = allFields();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var importer = new BasicBankAccountImporter(factory.getValidator(), service, fields);
            var first = account("公司一", "000012", "0");
            var second = account("公司二", "000012", "-1");
            var req = request(first, second);
            var failed = importer.importRows(req);
            assertEquals(0, failed.getSavedCount());
            assertEquals(List.of("bankAccount", "creditLimit"), failed.getRows().get(1).getInvalidFields());
            second.setBankAccount("12");
            second.setCreditLimit("0.0000000001");
            assertEquals(2, importer.importRows(req).getSavedCount());
            verify(service).saveImported(argThat(rows -> "000012".equals(rows.getFirst().getBankAccount())
                    && "0.0000000001".equals(rows.getLast().getCreditLimit().toPlainString())));
            when(fields.canView("basicBankAccount", "creditLimit")).thenReturn(false);
            assertThrows(BusinessException.class, () -> importer.importRows(req));
        }
    }

    @Test
    void standardRequiresSafetyAndBothSidesOfSnapshotAccess() {
        var service = mock(ProductStandardService.class);
        var fields = allFields();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var importer = new ProductStandardImporter(factory.getValidator(), service, fields);
            var row = new ProductStandardImportDTO();
            row.setName("测试");
            row.setStandard("TEST-001");
            var req = request(row);
            assertEquals(List.of("safe"), importer.importRows(req).getRows().getFirst().getInvalidFields());
            row.setSafe("B 类");
            assertEquals(1, importer.importRows(req).getSavedCount());
            var implementation = new ProductStandardServiceImpl(fields);
            when(fields.canView("productItem", "executionStandard")).thenReturn(false);
            assertThrows(BusinessException.class, () -> implementation.queryReference(1L));
            when(fields.canView("productItem", "executionStandard")).thenReturn(true);
            when(fields.canView("productStandard", "standard")).thenReturn(false);
            assertThrows(BusinessException.class, () -> implementation.queryReference(1L));
        }
    }

    private static FieldAccess allFields() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        return fields;
    }

    private static BasicCovenantImportDTO covenant(String type, String payType) {
        var row = new BasicCovenantImportDTO();
        row.setName("采购条款");
        row.setCovenantType(type);
        row.setCovenant("仅供测试");
        row.setPayType(payType);
        row.setDefaultFlag("是");
        return row;
    }

    private static BasicBankAccountImportDTO account(String name, String number, String limit) {
        var row = new BasicBankAccountImportDTO();
        row.setName(name);
        row.setBankName("测试银行");
        row.setBankAccount(number);
        row.setCreditLimit(limit);
        return row;
    }

    @SafeVarargs
    private static <T> ExcelImportRequestDTO<T> request(T... values) {
        var req = new ExcelImportRequestDTO<T>();
        var rows = new ArrayList<ExcelImportRowDTO<T>>();
        for (T value : values) {
            var source = new ExcelImportRowDTO<T>();
            source.setData(value);
            source.setRowNumber(rows.size() + 2);
            rows.add(source);
        }
        req.setRows(rows);
        return req;
    }
}
