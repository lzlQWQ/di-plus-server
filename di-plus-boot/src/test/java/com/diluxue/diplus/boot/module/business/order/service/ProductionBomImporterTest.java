package com.diluxue.diplus.boot.module.business.order.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionBomVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionMaterialImport;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产草稿用料整份导入必须复用原单保存，不影响既有行与未授权列。 */
class ProductionBomImporterTest {
    private final TradeOrderService service = mock(TradeOrderService.class);
    private final TradeOrderDao dao = mock(TradeOrderDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductionBomImporter importer = new ProductionBomImporter(
            Validation.buildDefaultValidatorFactory().getValidator(), service, dao, scopes, refs, fields);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void prepare() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "bom-import"), TradeOrderEntity.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(scopes.query(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(call -> call.getArgument(0));
        var order = new TradeOrderEntity();
        order.setId(8L);
        order.setOrderNo("P01");
        order.setVersion(3);
        when(dao.selectList(any())).thenReturn(List.of(order));
        var detail = new TradeOrderVO();
        var line = new OrderLineVO();
        line.setItemId(17L);
        detail.setLines(List.of(line));
        var old = new ProductionBomVO();
        old.setId(61L);
        old.setItemId(17L);
        old.setMaterialId(32L);
        old.setUsageName("衣领");
        detail.setProductionBom(List.of(old));
        when(service.queryDetail(8L)).thenReturn(detail);
        when(refs.importItems(Set.of("S1"))).thenReturn(Map.of("S1", 17L));
        when(refs.importItems(Set.of("M1"))).thenReturn(Map.of("M1", 32L));
    }

    @AfterEach
    void resetContext() {
        RequestUtil.remove();
    }

    private ExcelImportRowDTO<ProductionBomImportDTO> row(int n, String usage) {
        var row = new ExcelImportRowDTO<ProductionBomImportDTO>();
        row.setRowNumber(n);
        var value = new ProductionBomImportDTO();
        value.setOrderNo("P01");
        value.setVersion("3");
        value.setItemCode("S1");
        value.setKind("面料");
        value.setMaterialCode("M1");
        value.setQuantity("0.12345678");
        value.setUsageName(usage);
        row.setData(value);
        return row;
    }

    private int submit(List<ExcelImportRowDTO<ProductionBomImportDTO>> rows) {
        var input = new ExcelImportRequestDTO<ProductionBomImportDTO>();
        input.setRows(rows);
        return OrderKind.PRODUCTION_ORDER.withTarget(() -> importer.importRows(input)).getSavedCount();
    }

    @Test
    void appendsOnceKeepingHistoricalIds() {
        var last = row(4, "袖身");
        last.getData().setMateSource("库存");
        last.getData().setSpareFlag("否");
        assertEquals(2, submit(List.of(row(3, "袖口"), last)));
        var captor = ArgumentCaptor.forClass(TradeOrderUpdateDTO.class);
        verify(service).update(captor.capture());
        var input = captor.getValue();
        assertEquals(8L, input.getId());
        assertEquals(3, input.getVersion());
        assertEquals(Set.of("id", "version", "productionBom"), RequestUtil.getSubmittedProperties(input));
        assertEquals(3, input.getProductionBom().size());
        assertEquals(61L, input.getProductionBom().getFirst().getId());
        assertNull(input.getProductionBom().getFirst().getQuantity());
        assertEquals("0.12345678", input.getProductionBom().getLast().getQuantity().toPlainString());
        assertEquals("库存", input.getProductionBom().getLast().getMateSource());
        assertEquals(Boolean.FALSE, input.getProductionBom().getLast().getSpareFlag());
    }

    @Test
    void rejectsExistingAndRepeatedUsage() {
        assertEquals(0, submit(List.of(row(3, "袖口"), row(4, " 衣领 "))));
        assertEquals(0, submit(List.of(row(3, "袖口"), row(4, "袖口"))));
        verify(service, never()).update(any());
    }

    @Test
    void rejectsStaleMixedAndFractionalOverflow() {
        var last = row(4, "袖身");
        last.getData().setVersion("2");
        assertEquals(0, submit(List.of(row(3, "袖口"), last)));
        last.getData().setVersion("3");
        last.getData().setOrderNo("P02");
        assertEquals(0, submit(List.of(row(3, "袖口"), last)));
        last.getData().setOrderNo("P01");
        last.getData().setQuantity("0.000000001");
        assertEquals(0, submit(List.of(row(3, "袖口"), last)));
        verify(service, never()).update(any());
    }

    @Test
    void rejectsUnauthorizedColumnOnJsonRetry() {
        when(fields.canEdit("productionOrderBomCreate", "price")).thenReturn(false);
        var row = row(3, "袖口");
        row.getData().setPrice("1");
        assertThrows(BusinessException.class, () -> submit(List.of(row)));
        verify(service, never()).update(any());
    }

    @Test
    void sameNewMaterialReusesOneDefinitionAndNeverWritesBeforeValidation() {
        var creation = mock(ProductionMaterialImport.class);
        when(creation.canCreate(false)).thenReturn(true);
        org.springframework.test.util.ReflectionTestUtils.setField(importer, "newMaterials", creation);
        var rows = List.of(row(3, "袖口"), row(4, "下摆"));
        for (var source : rows) {
            var value = source.getData();
            value.setMaterialCode("NEW");
            value.setNewMaterialName("新面料");
            value.setNewCategoryCode("F");
            value.setNewPurchaseUnit("米");
            value.setNewProcessUnit("米");
        }
        rows.getLast().getData().setNewMaterialName("冲突");
        assertEquals(0, submit(rows));
        verify(creation, never()).commit(any());
        rows.getLast().getData().setNewMaterialName("新面料");
        assertEquals(2, submit(rows));
        var captured = ArgumentCaptor.forClass(ProductionMaterialImport.Batch.class);
        verify(creation).commit(captured.capture());
        assertEquals(1, captured.getValue().missing().size());
        assertEquals(2, captured.getValue().links().size());
        verify(service, never()).update(any());
    }

    @Test
    void explicitAutoNumberRespectsCategoryAndRejectsConflictingUnits() {
        var creation = mock(ProductionMaterialImport.class);
        when(creation.canCreate(false)).thenReturn(true);
        org.springframework.test.util.ReflectionTestUtils.setField(importer, "newMaterials", creation);
        var rows = List.of(row(3, "袖口"), row(4, "下摆"), row(5, "衣领"));
        for (var source : rows) {
            var value = source.getData();
            value.setMaterialCode("[自动编码]");
            value.setNewMaterialName("自动号面料");
            value.setNewCategoryCode("F");
            value.setNewPurchaseUnit("米");
            value.setNewProcessUnit("米");
        }
        rows.getLast().getData().setNewPurchaseUnit("码");
        assertEquals(0, submit(rows));
        verify(creation, never()).commit(any());
        rows.getLast().getData().setNewCategoryCode("B");
        assertEquals(3, submit(rows));
        var captured = ArgumentCaptor.forClass(ProductionMaterialImport.Batch.class);
        verify(creation).commit(captured.capture());
        assertEquals(2, captured.getValue().missing().size());
        assertEquals(3, captured.getValue().links().size());
        for (var missing : captured.getValue().missing().values()) assertNull(missing.data().getCode());
    }

    @Test
    void materialContextRestoredAfterFailure() {
        assertThrows(IllegalStateException.class, () -> MaterialArchive.ACCESSORY.withImportTarget(() -> {
            assertEquals(MaterialArchive.ACCESSORY, MaterialArchive.current());
            throw new IllegalStateException();
        }));
        assertEquals(MaterialArchive.FABRIC, MaterialArchive.current());
    }
}
