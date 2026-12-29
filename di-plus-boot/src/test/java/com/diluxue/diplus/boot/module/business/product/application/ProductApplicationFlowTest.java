package com.diluxue.diplus.boot.module.business.product.application;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import org.mockito.Mockito;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationAddDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO;
import com.diluxue.diplus.boot.module.business.product.application.service.impl.ProductApplicationServiceImpl;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 款号申请字段、必填及转款事务契约。
 * @author Codex
 * @since 2026/12/29
 */
class ProductApplicationFlowTest {
    /** 执行流程：装载真实字段模型 -> 复核申请独立新增目录及目标原有授权。 */
    @Test
    void authorizesSourceAndTargetFieldsSeparately() {
        // 申请和款号的字段目录不应依赖目标新增资源的假设。
        var fields=new FieldAccess(ProductApplicationVO.class, ProductApplicationVO.Create.class,
                ProductApplicationAddDTO.class,ProductApplicationUpdateDTO.class,
                ProductItemVO.class,ProductItemAddDTO.class,ProductItemUpdateDTO.class);
        for (String key: List.of("name","unitId","designDescription","estimateQty")) {
            // 申请的新增和修改必须独立控制。
            assertTrue(fields.definition("productApplication",key).editable());
            assertTrue(fields.definition("productApplicationCreate",key).editable());
        }
        for (String key: List.of("name","unitId","designDescription","categoryId")) {
            // 目标沿用原有字段资源。
            assertTrue(fields.definition("productItem",key).editable());
        }
        for (String key: List.of("number","generatedFlag","withdrawnFlag","itemId","quoteNumber")) {
            // 受控动作与系统结果不能由表单赋值。
            assertFalse(fields.definition("productApplication",key).editable());
            assertNull(fields.definition("productApplicationCreate",key));
        }
        for (String key: List.of("approvedFlag","designFlag","quoteSubmittedFlag")) {
            assertFalse(fields.definition("productItem",key).editable());
        }
    }

    /** 执行流程：检查申请必填 -> 验证正整数数量及合法输入。 */
    @Test
    void validatesEstimateAndUnit() {
        try (var factory=Validation.buildDefaultValidatorFactory()) {
            // 旧申请的四项必填不得由硬编码默认值代填。
            var validator=factory.getValidator();
            var input=new ProductApplicationAddDTO();
            assertEquals(4,validator.validate(input).size());
            input.setName("样品");
            input.setDesignDescription("直筒");
            input.setUnitId(11L);
            input.setEstimateQty(0);
            assertEquals(1,validator.validate(input).size());
            input.setEstimateQty(10);
            assertTrue(validator.validate(input).isEmpty());
        }
    }

    /** 执行流程：检查整批回滚和每条申请审计的代理入口。 */
    @Test
    void batchIsAtomicAndAudited() throws ReflectiveOperationException {
        // 批量入口统一开启事务，每个申请经代理记录独立变更。
        var batch=ProductApplicationServiceImpl.class.getMethod("generate", ProductBatchDTO.class);
        assertArrayEquals(new Class<?>[]{Exception.class},batch.getAnnotation(Transactional.class).rollbackFor());
        var single=ProductApplicationServiceImpl.class.getMethod("generateOne", ProductBatchDTO.Row.class,Long.class);
        assertEquals(1079,single.getAnnotation(DataChangeAudit.class).businessType());
        // 申请关联只能在款号送审事务内变更，禁止独立提交。
        var quote=ProductApplicationServiceImpl.class.getMethod("linkQuotation", Long.class,Long.class,Long.class,boolean.class);
        assertEquals(1079,quote.getAnnotation(DataChangeAudit.class).businessType());
        assertEquals(Propagation.MANDATORY,
                quote.getAnnotation(Transactional.class).propagation());
    }

    /** 执行流程：原价、单耗与损耗无损复制 -> 变更来源类型、单位或单价应分别阻断错误报价。 */
    @Test
    void quotationDoesNotGuessPriceUnitsOrBorrowFabricPermissions() {
        // 只开放面料字段，辅料使用另一资源。
        var fields=Mockito.mock(FieldAccess.class);
        Mockito.when(fields.canView(Mockito.eq("materialItem"),Mockito.anyString())).thenReturn(true);
        var materials=Mockito.mock(ProductMaterialService.class,Mockito.CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(materials,"fields",fields);
        // 来源含高精度数值，目标不允许把预计件数当作单耗。
        var snapshot=new ProductMaterialVO.Snapshot();
        snapshot.setAccessory(false);
        snapshot.setPurchaseUnit("米");
        snapshot.setProcessUnit("米");
        snapshot.setPurchasePrice("10.0031");
        var row=new ProductItemMaterialEntity();
        row.setMaterialId(9007199254740995L);
        row.setSnapshot(snapshot);
        row.setQuantity(new BigDecimal("1.00000001"));
        row.setSpecName("宽幅");
        row.setLossRate(new BigDecimal("1.06"));
        // 草稿不携带来源行主键，价格和数量由统一报价计价逻辑处理。
        SampleUpdateDTO.Item line=ReflectionTestUtils.invokeMethod(materials,"quoteLine",row);
        assertNotNull(line);
        assertNull(line.getId());
        assertEquals("9007199254740995",line.getValues().get("materialId"));
        assertEquals("10.0031",line.getValues().get("price"));
        assertEquals("1.00000001",line.getValues().get("quantity"));
        assertEquals("1.06",line.getValues().get("lossRate"));
        assertEquals("宽幅",line.getValues().get("spec"));
        // 撤去一项前置条件都不能只跳过该行或默认零价。
        snapshot.setAccessory(true);
        assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(materials,"quoteLine",row));
        snapshot.setAccessory(false);
        snapshot.setProcessUnit("码");
        assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(materials,"quoteLine",row));
        snapshot.setProcessUnit("米");
        snapshot.setPurchasePrice(null);
        assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(materials,"quoteLine",row));
    }

    /** 执行流程：以相同申请构造两次转款 -> 断言未发号即被业务校验拒绝。 */
    @Test
    void refusesDuplicateApplicationBeforeCreatingItems() {
        // 真实执行批次校验，无需连接数据库或分配单号。
        var service=Mockito.mock(ProductApplicationServiceImpl.class,Mockito.CALLS_REAL_METHODS);
        var row=new ProductBatchDTO.Row();
        row.setId(17L);
        row.setVersion(0);
        var batch=new ProductBatchDTO();
        batch.setRows(List.of(row,row));
        assertThrows(BusinessException.class,() -> service.generate(batch));
        Mockito.verify(service,Mockito.never()).generateOne(Mockito.any(),Mockito.any());
    }

    /** 执行流程：源款在目标内、重复色及重复目标分别验证 -> 三类错误均阻止写入。 */
    @Test
    void rejectsAmbiguousSourcesAndDuplicates() {
        // 调用真实服务分支而不执行下游持久化。
        var service=Mockito.mock(ProductItemServiceImpl.class,Mockito.CALLS_REAL_METHODS);
        var row=new ProductBatchDTO.Row();
        row.setId(19L);
        row.setVersion(0);
        var batch=new ProductBatchDTO();
        batch.setRows(List.of(row));
        batch.setSource(row);
        assertThrows(BusinessException.class,() -> service.applyFlow(batch,ProductItemFlowEnum.SYNC));
        batch.setColorIds(List.of(1L,1L));
        assertThrows(BusinessException.class,() -> service.applyFlow(batch,ProductItemFlowEnum.COLORS));
        batch.setRows(List.of(row,row));
        assertThrows(BusinessException.class,() -> service.applyFlow(batch,ProductItemFlowEnum.APPROVE));
        Mockito.verify(service,Mockito.never()).applyFlowRow(Mockito.any(),Mockito.any(),Mockito.any());
    }
}
