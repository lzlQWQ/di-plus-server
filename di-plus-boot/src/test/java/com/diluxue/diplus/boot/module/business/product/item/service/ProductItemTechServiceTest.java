package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.product.item.audit.ProductItemSnapshotProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import org.springframework.test.util.ReflectionTestUtils;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 款号技术资料的授权裁剪、并发、旧快照与整组替换边界。 */
class ProductItemTechServiceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductItemDao items = mock(ProductItemDao.class);
    private final ProductItemTechLineDao lines = mock(ProductItemTechLineDao.class);
    private final ProductItemTechVersionDao versions = mock(ProductItemTechVersionDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final ProductItemTechService service = new ProductItemTechService(items, lines, versions, null, null,
            mock(DataScopeResolver.class), scopes, fields, null, mock(PageDesignService.class));

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    private void allowTech() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "product:item:update", "product:item:techSave"));
        RequestUtil.setOpenAccount(8L);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("productItemTechFee", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(true);
        when(items.canCopyMaterial(eq(15L), any())).thenReturn(true);
        var style = new ProductItemEntity();
        style.setDesignFlag(true);
        when(items.lockItems(eq(List.of(15L)), any())).thenReturn(List.of(style));
    }

    /** 仅有技术资料和修改权限也不能修改已锁定的正式款。 */
    @Test
    void formalStyleRequiresSeparateEditBeforeTechnicalVersionAdvances() {
        allowTech();
        var style = new ProductItemEntity();
        style.setDesignFlag(false);
        when(items.lockItems(eq(List.of(15L)), any())).thenReturn(List.of(style));
        var denied = assertThrows(BusinessException.class,
                () -> service.update(15L, "fee", new ProductItemTechUpdateDTO()));
        assertEquals("没有该款号的资料修改权限", denied.getMessage());
        verifyNoInteractions(versions, lines);
    }

    /** 衣智费用行不能越权新增；补齐授权后按实际行编号登记，原值不符时不覆盖。 */
    @Test
    void archiveFeeUsesOriginalPermissionsAndBindsOnlyPersistedRows() throws Exception {
        allowTech();
        var links = mock(ArchiveSyncDao.class);
        var ids = mock(SnowflakeIdGenerator.class);
        when(ids.nextLongId()).thenReturn(101L);
        ReflectionTestUtils.setField(service, "archiveLinks", links);
        ReflectionTestUtils.setField(service, "archiveIds", ids);
        ReflectionTestUtils.setField(service, "archiveValidator", mock(jakarta.validation.Validator.class));
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        var change = new ObjectMapper().readValue("""
                {"kind":"ba_item_other_cost","operation":"INSERT","sourceKey":"28",
                 "before":{},"after":{"item_id":"25","item":"加急费","price":"11.2500"}}
                """, Change.class);
        assertThrows(BusinessException.class, () -> service.syncArchiveRows(15L, List.of(change), false));
        verifyNoInteractions(ids);
        when(fields.canEdit(eq("productItemTechFeeCreate"), anyString())).thenReturn(true);
        when(fields.canView(eq("productItemTechFee"), anyString())).thenReturn(true);
        when(lines.insert(any(ProductItemTechLineEntity.class))).thenAnswer(call -> {
            var data = call.getArgument(0, ProductItemTechLineEntity.class);
            assertEquals("fee", data.getGroupCode());
            assertEquals("加急费", data.getName());
            assertEquals(0, data.getPrice().compareTo(new BigDecimal("11.2500")));
            data.setId(52L);
            return 1;
        });
        service.syncArchiveRows(15L, List.of(change), false);
        verify(links).insertLink(101L, "ba_item_other_cost", "28", "52");
        var conflict = new ProductItemTechLineEntity();
        conflict.setId(52L);
        conflict.setName("加急费");
        conflict.setPrice(new BigDecimal("11.25"));
        when(lines.rows(15L, "fee")).thenReturn(List.of(conflict));
        when(links.findLocalKey("ba_item_other_cost","28")).thenReturn("52");
        service.syncArchiveRows(15L, List.of(change), true);
        verify(links, times(1)).insertLink(101L, "ba_item_other_cost", "28", "52");
        conflict.setPrice(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> service.syncArchiveRows(15L, List.of(change), true));
        change.setOperation("DELETE");
        change.setBefore(change.getAfter());
        change.setAfter(java.util.Map.of());
        assertThrows(BusinessException.class, () -> service.syncArchiveRows(15L, List.of(change), false));
        verify(lines, never()).delete(any());
    }

    /** 换单位前必须逐行核对原单位，不能用款号的新单位覆盖另一端的独立调整。 */
    @Test
    void archiveUnitChangeRejectsConflictingMeasurements() throws Exception {
        allowTech();
        ReflectionTestUtils.setField(service, "archiveLinks", mock(ArchiveSyncDao.class));
        var local = new ProductItemTechLineEntity();
        local.setId(23L);
        local.setMeasureUnit("in");
        when(lines.rows(15L, "grade")).thenReturn(List.of(local));
        var change = new ObjectMapper().readValue("""
                {"kind":"ba_item_size_unit","operation":"UPDATE","sourceKey":"25",
                 "before":{"item_id":"25","size_unit":"cm"},"after":{"item_id":"25","size_unit":"in"}}
                """, Change.class);
        assertThrows(BusinessException.class, () -> service.syncArchiveRows(15L, List.of(change), false));
        verify(lines, never()).delete(any());
    }

    @Test
    void explicitUnitsAndPerColumnPermissionsProtectMeasurementHistory() {
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("后中长");
        input.setMeasureValue(new BigDecimal("39.3701"));
        input.setStyleSize("M");
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, input, null, key -> true));
        input.setMeasureUnit("in");
        input.setStepBefore(new BigDecimal("-1"));
        input.setPositiveError(BigDecimal.ONE);
        var old = merge(Group.GRADE, input, null, key -> true);
        old.setId(11L);
        var patch = new ProductItemTechUpdateDTO.Row();
        patch.setId(11L);
        patch.setMeasureUnit("cm");
        patch.setMeasureValue(new BigDecimal("100"));
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, patch, old, key -> !key.equals("positiveError")));
        assertThrows(BusinessException.class, () -> merge(Group.GRADE, patch, old, key -> true));
        patch.setStepBefore(new BigDecimal("-2.54"));
        patch.setPositiveError(new BigDecimal("2.54"));
        assertEquals("cm", merge(Group.GRADE, patch, old, key -> true).getMeasureUnit());
        patch.setStepBefore(null);
        patch.setPositiveError(null);
        patch.setMeasureUnit(null);
        patch.setMeasureValue(null);
        patch.setRemark("客户原样");
        var saved = merge(Group.GRADE, patch, old, key -> key.equals("remark"));
        assertEquals("in", saved.getMeasureUnit());
        assertEquals(new BigDecimal("39.3701"), saved.getMeasureValue());
        assertEquals(new BigDecimal("-1"), saved.getStepBefore());
    }

    /** 录入客户原文 -> 复核按人及部位的唯一性 -> 核对字段越权和反向引用。 */
    @Test
    void customerTextRequiresIdentityAndSavedPosition() {
        // 同一内部裁剪号可有多个部位，不能对应两名客户。
        var row = new ProductItemTechUpdateDTO.Row();
        row.setPersonName("测试");
        row.setName("胸围");
        row.setSizeText(" 36 1/2 英寸 ");
        assertThrows(BusinessException.class, () -> merge(Group.CUSTOMER, row, null, key -> true));
        row.setInternalCutNo("001");
        assertThrows(BusinessException.class, () -> merge(Group.CUSTOMER, row, null, key -> !key.equals("sizeText")));
        var first = merge(Group.CUSTOMER, row, null, key -> true);
        assertEquals("36 1/2 英寸", first.getSizeText());
        var positions = Set.of("胸围", "袖长");
        assertThrows(BusinessException.class, () -> checkCustomerRows(List.of(first, first), positions));
        assertThrows(BusinessException.class, () -> checkCustomerRows(List.of(first), Set.of("袖长")));
        row.setName("袖长");
        var second = merge(Group.CUSTOMER, row, null, key -> true);
        checkCustomerRows(List.of(first, second), positions);
        second.setPersonName("另一人");
        assertThrows(BusinessException.class, () -> checkCustomerRows(List.of(first, second), positions));
        row.setMeasureValue(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> merge(Group.CUSTOMER, row, null, key -> true));
        // 按主档反向引用核对，跨款码同名部位保留一个即可。
        if (TableInfoHelper.getTableInfo(ProductItemTechLineEntity.class) == null) {
            // 单元测试不连接数据库，仅初始化 Lambda 列裁剪所需的映射元数据。
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "customer-size"), ProductItemTechLineEntity.class);
        }
        when(lines.selectList(any())).thenReturn(List.of(first));
        assertThrows(BusinessException.class, () -> service.checkCustomerPositions(15L, List.of()));
        var kept = new ProductTechDTO.Measurement();
        kept.setPosition(" 胸围 ");
        service.checkCustomerPositions(15L, List.of(kept));
    }

    /** 主档授权 -> 新增列授权及来源校验 -> 单组保存 -> 拒绝使用旧版本重放。 */
    @Test
    void customerSaveChecksCreationRightsBeforeInsertingAndRefusesStaleReplay() {
        // 有权查看客户和来源，暂缺新增填写权。
        allowTech();
        when(fields.canView("productItem", "measurements")).thenReturn(true);
        when(fields.canView(eq("productItemTechCustomer"), anyString())).thenReturn(true);
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(0);
        var row = new ProductItemTechUpdateDTO.Row();
        row.setPersonName("示例");
        row.setInternalCutNo("008");
        row.setName("领围");
        row.setSizeText("37 ± 1 cm");
        input.setRows(List.of(row));
        assertThrows(BusinessException.class, () -> service.update(15L, "customer", input));
        // 授予新增，先模拟主档尺寸表已不存在，再提供真实可选项。
        when(fields.canEdit(eq("productItemTechCustomerCreate"), anyString())).thenReturn(true);
        var source = mock(ProductItemTechDao.class);
        ReflectionTestUtils.setField(service, "measurements", source);
        if (TableInfoHelper.getTableInfo(ProductItemTechEntity.class) == null) {
            // 仅为 Wrapper 初始化数据库列映射。
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "customer-create"), ProductItemTechEntity.class);
        }
        assertThrows(BusinessException.class, () -> service.update(15L, "customer", input));
        verify(lines, never()).insert(any(ProductItemTechLineEntity.class));
        var saved = new ProductItemTechEntity();
        var position = new ProductTechDTO.Measurement();
        position.setPosition("领围");
        saved.setMeasurements(List.of(position));
        when(source.selectOne(any())).thenReturn(saved);
        when(lines.insert(any(ProductItemTechLineEntity.class))).thenAnswer(call -> {
            // 模拟 MP 回写行主键，断言分组归属及顺序。
            var inserted = call.getArgument(0, ProductItemTechLineEntity.class);
            assertEquals("customer", inserted.getGroupCode());
            assertEquals(15L, inserted.getItemId());
            assertEquals(0, inserted.getSortOrder());
            inserted.setId(33L);
            return 1;
        });
        var result = service.update(15L, "customer", input);
        assertEquals(1, result.getVersion());
        assertEquals(33L, result.getRows().getFirst().getId());
        assertEquals("37 ± 1 cm", result.getRows().getFirst().getSizeText());
        // 上次创建成功后，同一版本不得再次新增。
        var existing = new ProductItemTechVersionEntity();
        existing.setVersion(result.getVersion());
        when(versions.selectOne(any())).thenReturn(existing);
        assertThrows(BusinessException.class, () -> service.update(15L, "customer", input));
        verify(lines, times(1)).insert(any(ProductItemTechLineEntity.class));
    }

    /** 尺寸表来源与明细独立授权 -> 只审核已保存版本 -> 拒绝跨组撤审、重复审核及直接清空。 */
    @Test
    void customerApprovalRechecksSourceScopeVersionAndDirectionalPermission() {
        // 先授推码审核权并验证无法代替客户尺寸。
        allowTech();
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(actor);
        var grants = new UserPermission();
        var permissions = new java.util.ArrayList<>(List.of("product:item:query", "product:item:techQuery",
                "product:item:update", "product:item:techSave", "product:item:gradeApprove", "product:item:gradeRevoke"));
        grants.setPermissionList(permissions);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(eq("productItemTechCustomer"), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.queryDetail(15L, "customer"));
        when(fields.canView("productItem", "measurements")).thenReturn(true);
        // 模拟乐观锁及本款保存的尺寸部位。
        var current = new ProductItemTechVersionEntity();
        current.setId(5L);
        current.setItemId(15L);
        current.setGroupCode("customer");
        current.setVersion(1);
        current.setApprovedFlag(false);
        when(versions.selectOne(any())).thenReturn(current);
        when(versions.update(any(ProductItemTechVersionEntity.class), any())).thenAnswer(call -> {
            current.setVersion(current.getVersion() + 1);
            return 1;
        });
        var source = mock(ProductItemTechDao.class);
        ReflectionTestUtils.setField(service, "measurements", source);
        if (TableInfoHelper.getTableInfo(ProductItemTechEntity.class) == null) {
            // 仅初始化来源字段列映射，不连接业务库。
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "customer-source"), ProductItemTechEntity.class);
        }
        var line = new ProductItemTechLineEntity();
        line.setId(25L);
        line.setInternalCutNo("001");
        line.setPersonName("测试");
        line.setSizeText("L");
        line.setName("领围");
        when(lines.rows(15L, "customer")).thenReturn(List.of(line));
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 1, true));
        permissions.add("product:item:customerApprove");
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 1, true));
        var saved = new ProductItemTechEntity();
        var position = new ProductTechDTO.Measurement();
        position.setPosition("领围");
        saved.setMeasurements(List.of(position));
        when(source.selectOne(any())).thenReturn(saved);
        when(fields.canView("productItemTechCustomer", "sizeText")).thenReturn(false);
        assertNull(service.queryDetail(15L, "customer").getRows().getFirst().getSizeText());
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 1, true));
        when(fields.canView("productItemTechCustomer", "sizeText")).thenReturn(true);
        when(items.lockItems(eq(List.of(15L)), any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 1, true));
        var style = new ProductItemEntity();
        style.setDesignFlag(true);
        when(items.lockItems(eq(List.of(15L)), any())).thenReturn(List.of(style));
        assertTrue(service.review(15L, "customer", 1, true).getApprovedFlag());
        assertEquals(8L, current.getApproverId());
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 2, true));
        var change = new ProductItemTechUpdateDTO();
        change.setRows(List.of());
        change.setVersion(2);
        assertThrows(BusinessException.class, () -> service.update(15L, "customer", change));
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 2, false));
        permissions.add("product:item:customerRevoke");
        assertThrows(BusinessException.class, () -> service.review(15L, "customer", 1, false));
        assertFalse(service.review(15L, "customer", 2, false).getApprovedFlag());
        assertNull(current.getApproverId());
        assertNull(current.getApproveTime());
        assertEquals(3, current.getVersion());
    }

    @Test
    void fittingRequiresNameAndDisallowsGradeOrFillFields() {
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("袖长");
        input.setMeasureValue(BigDecimal.TEN);
        input.setMeasureUnit("cm");
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        input.setPersonName("示例");
        assertEquals("示例", merge(Group.FITTING, input, null, key -> true).getPersonName());
        input.setStyleSize("M");
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        input.setStyleSize(null);
        input.setFillRate(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> merge(Group.FITTING, input, null, key -> true));
        assertFalse(ProductItemTechService.reviewable("fitting"));
        for (var key : List.of("grade", "fill", "box")) assertTrue(ProductItemTechService.reviewable(key));
    }

    @Test
    void fillWeightRequiresResultAndBothInputsInDetailAndWebhook() {
        allowTech();
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("后片");
        input.setStyleSize("M");
        input.setFillArea(new BigDecimal("0.0001"));
        assertThrows(BusinessException.class, () -> merge(Group.FILL, input, null, key -> true));
        input.setFillRate(new BigDecimal("0.0001"));
        var row = merge(Group.FILL, input, null, key -> true);
        row.setId(11L);
        when(lines.rows(15L, "fill")).thenReturn(List.of(row));
        var key = "productItemTechFill";
        when(fields.canView(key, "fillArea")).thenReturn(true);
        when(fields.canView(key, "fillWeight")).thenReturn(true);
        assertNull(service.queryDetail(15L, "fill").getRows().getFirst().getFillWeight());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fill", Set.of("fillWeight")));
        when(fields.canView(key, "fillRate")).thenReturn(true);
        var visible = service.queryWebhook(15L, "fill", Set.of("fillWeight"));
        assertEquals(new BigDecimal("0.00000001"), visible.getRows().getFirst().getFillWeight());
        when(fields.canView(key, "fillWeight")).thenReturn(false);
        assertNull(service.queryDetail(15L, "fill").getRows().getFirst().getFillWeight());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fill", Set.of("fillWeight")));
    }

    @Test
    void decimalTextPreservesSmallAndLargeValues() throws Exception {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setQuantity(new BigDecimal("0.00000011"));
        row.setPrice(new BigDecimal("99999999999999.9999"));
        row.setLossRate(new BigDecimal("3.00000000"));
        var json = new ObjectMapper().valueToTree(row);
        assertEquals("0.00000011", json.get("quantity").textValue());
        assertEquals("99999999999999.9999", json.get("price").textValue());
        assertEquals("3", json.get("lossRate").textValue());
    }

    @Test
    void newPicturesRequireCommonFolderUploadRightAndOwnershipOrFileQuery() {
        var uploader = mock(RequestUser.class);
        when(uploader.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(uploader);
        RequestUtil.setOpenAccount(8L);
        var grants = new UserPermission();
        grants.setPermissionList(List.of());
        RequestUtil.setPermissionSource(() -> grants);
        var file = new FileVO();
        file.setFolderType(1);
        file.setFileType("JPEG");
        file.setCreateBy(8L);
        assertTrue(ProductItemTechService.usableImage(file, false));
        assertFalse(ProductItemTechService.usableImage(file, true));
        grants.setPermissionList(List.of("support:file:upload"));
        assertTrue(ProductItemTechService.usableImage(file, true));
        file.setCreateBy(9L);
        assertFalse(ProductItemTechService.usableImage(file, true));
        grants.setPermissionList(List.of("support:file:upload", "support:file:query"));
        assertTrue(ProductItemTechService.usableImage(file, true));
        file.setFolderType(14);
        assertFalse(ProductItemTechService.usableImage(file, true));
        assertFalse(ProductItemTechService.usableImage(file, false));
        file.setFolderType(1);
        file.setFileType("svg");
        assertFalse(ProductItemTechService.usableImage(file, true));
    }

    /** 验证包装的整件限制和组合键，报关税号保留前导零，洗唛新增列不能越组提交。 */
    @Test
    void standardCustomsAndWashRequireTheirOwnFields() {
        // 建立标准包并核对配发数量。
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("基本包");
        input.setStyleColor("03");
        input.setSchemeName("春季");
        input.setQuantity(new BigDecimal("1.1"));
        assertThrows(BusinessException.class, () -> merge(Group.STANDARD, input, null, key -> true));
        input.setQuantity(null);
        assertNull(merge(Group.STANDARD, input, null, key -> true).getIssueQty());
        input.setIssueQty(BigDecimal.ZERO);
        var pack = merge(Group.STANDARD, input, null, key -> true);
        assertEquals(BigDecimal.ZERO, pack.getIssueQty());
        assertThrows(BusinessException.class, () -> checkTechnicalKeys(Group.STANDARD, List.of(pack, pack)));
        // 报关单位必填，原授权只可提交本组列。
        var customs = new ProductItemTechUpdateDTO.Row();
        customs.setCountry("地区甲");
        customs.setCode("00123");
        customs.setName("样衣");
        assertThrows(BusinessException.class, () -> merge(Group.CUSTOMS, customs, null, key -> true));
        customs.setCustomsUnit("件");
        assertEquals("00123", merge(Group.CUSTOMS, customs, null, key -> true).getCode());
        customs.setWashSymbol("阴干");
        assertThrows(BusinessException.class, () -> merge(Group.CUSTOMS, customs, null, key -> true));
        customs.setCustomsUnit(null);
        customs.setComposition("全棉");
        assertThrows(BusinessException.class, () -> merge(Group.WASH, customs, null, key -> !"composition".equals(key)));
        assertEquals("阴干", merge(Group.WASH, customs, null, key -> true).getWashSymbol());
    }

    /** 建立主包装及子包装 -> 检查同款色唯一性、孤行及跨组成重挂。 */
    @Test
    void standardPackPartsRequireMatchingParentAndStableIdentity() {
        // 同分类、同款色下主行和各个子行各自占据一个位置。
        var input = new ProductItemTechUpdateDTO.Row();
        input.setName("套装");
        input.setSchemeName("春季");
        input.setStyleColor("01");
        var parent = merge(Group.STANDARD, input, null, key -> true);
        // 新增子行须有独立写权，且不能以单独的子行代替整个主包装。
        input.setPackPartId(101L);
        assertThrows(BusinessException.class, () -> merge(Group.STANDARD, input, null, key -> !"packPartId".equals(key)));
        var child = merge(Group.STANDARD, input, null, key -> true);
        assertThrows(BusinessException.class, () -> checkTechnicalKeys(Group.STANDARD, List.of(child)));
        assertThrows(BusinessException.class, () -> checkTechnicalKeys(Group.STANDARD, List.of(parent, child, child)));
        // 同一主行允许多个子款且不受排列顺序影响。
        input.setPackPartId(102L);
        var another = merge(Group.STANDARD, input, null, key -> true);
        assertDoesNotThrow(() -> checkTechnicalKeys(Group.STANDARD, List.of(child, parent, another)));
        // 既有行必须移除后重建，不能直接更换组成或转换为主行。
        input.setId(20L);
        child.setId(20L);
        assertThrows(BusinessException.class, () -> merge(Group.STANDARD, input, child, key -> true));
        input.setPackPartId(null);
        input.setClearFields(List.of("packPartId"));
        assertThrows(BusinessException.class, () -> merge(Group.STANDARD, input, child, key -> true));
    }

    /** 子款查看须同时满足来源字段、当前套装所属和子款记录范围，已用组成不得移除。 */
    @Test
    void splitPackChecksPartAndChildScopeBeforeProjection() {
        // 单独运行时初始化子款查询的 Lambda 列映射。
        if (TableInfoHelper.getTableInfo(ProductItemEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pack-child"), ProductItemEntity.class);
        }
        // 先模拟仅有包装权限的人员，不能泄露关联行的价格与配发数。
        allowTech();
        when(fields.canView(eq("productItemTechStandard"), anyString())).thenReturn(true);
        var row = new ProductItemTechLineEntity();
        row.setPackPartId(101L);
        when(lines.rows(15L, "standard")).thenReturn(List.of(row));
        assertThrows(BusinessException.class, () -> service.queryDetail(15L, "standard"));
        // 已授权套装组成和编码，但主档尚无该组成。
        when(fields.canView("productItem", "parts")).thenReturn(true);
        when(fields.canView("productItem", "code")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.queryDetail(15L, "standard"));
        // 有效组成仍须验证子款本身可见。
        var part = new ProductSetPartEntity();
        part.setId(101L);
        part.setChildItemId(16L);
        when(items.readParts(eq(15L), eq(false), any())).thenReturn(List.of(part));
        assertThrows(BusinessException.class, () -> service.queryDetail(15L, "standard"));
        // 历史子款停用后可查原关联，存在引用时禁止删除组成。
        var child = new ProductItemEntity();
        child.setId(16L);
        child.setDisabledFlag(true);
        when(items.selectList(any())).thenReturn(List.of(child));
        assertEquals(101L, service.queryDetail(15L, "standard").getRows().getFirst().getPackPartId());
        when(lines.exists(any())).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.verifyPackParts(15L, Set.of(101L)));
        assertDoesNotThrow(() -> service.verifyPackParts(15L, Set.of(101L)));
    }

    /** 文件分页、内部签名及单件预览共用款号与纸样来源，内建款还须核验所属套装的独立阶段。 */
    @Test
    void filePageAndBatchKeysUseTheSameScopedBusinessRelations() throws Exception {
        // 解析正式映射，不连接数据库。
        var config = new MybatisConfiguration();
        com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(config);
        for (String path : List.of("mapper/support/FileDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductItemTechLineDao.xml")) {
            try (var stream = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
        // 同一组内可以复用文件，两个资料类别必须分别判断，不把只有历史绑定的文件当作普通文件。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        for (String name : List.of("queryFilePage", "blockedFileKeys")) {
            var params = new java.util.HashMap<String, Object>();
            params.put("scope", scope);
            params.put("groups", Set.of("images", "attachments"));
            params.put("allowed", Set.of("paper.picture"));
            if ("queryFilePage".equals(name)) params.put("queryDTO", new FileQueryDTO());
            else params.put("sourceKeys", Set.of("a.png", "b.png"));
            var bound = config.getMappedStatement(ProductItemTechLineDao.class.getName() + "." + name, false).getBoundSql(params);
            String sql = bound.getSql().replaceAll("\\s+", " ");
            assertTrue(sql.contains("owner.design_flag = 1") && sql.contains("p.design_flag = 1"), sql);
            assertTrue(sql.contains("product_item_attachment") && sql.contains("product_item_tech_file"), sql);
            assertTrue(sql.contains("p.create_by = ?") && sql.contains("GROUP BY r.file_id"), sql);
            assertTrue(sql.contains("image_source.access_level") && sql.contains("tech_source.access_level"), sql);
            assertEquals(true, bound.getAdditionalParameter("images"));
            assertEquals(false, bound.getAdditionalParameter("parts"));
            if ("queryFilePage".equals(name)) {
                assertTrue(sql.contains("file.folder_type NOT IN (13, 14)") && sql.contains("file.folder_type NOT IN (16, 17)"), sql);
                assertTrue(sql.contains("AND NOT (COALESCE(image_source"), sql);
            } else assertTrue(sql.contains("WHERE file.file_key IN"), sql);
        }
        // 保留单件来源的参数和投影，避免批量查询使原有下载 SQL 失效。
        String single = config.getMappedStatement(ProductItemTechLineDao.class.getName() + ".fileAccess", false)
                .getBoundSql(Map.of("fileKey", "a.png", "scope", scope, "allowed", Set.of("paper.picture"))).getSql();
        assertTrue(single.contains("f.file_key=?") && single.contains("p.design_flag = 1"), single);
        assertFalse(single.contains("GROUP BY r.file_id"));
    }

    /** 技术原件、款图和套装组成分别授权，查询权撤回后列表与签名都按空来源权限处理。 */
    @Test
    void filePageAndSigningRecheckCurrentGrants() {
        allowTech();
        // 仅能读款图和纸样图片，不能代取纸样原件。
        var resolver = mock(DataScopeResolver.class);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(fields.canView("productItem", "images")).thenReturn(true);
        when(fields.canView("productItemTechPaper", "picture")).thenReturn(true);
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 20);
        var query = new FileQueryDTO();
        var keys = Set.of("a.png", "b.png");
        service.queryFilePage(page, query);
        service.blockedFileKeys(keys);
        verify(lines).queryFilePage(page, query, scope, Set.of("images"), Set.of("paper.picture"));
        verify(lines).blockedFileKeys(keys, scope, Set.of("images"), Set.of("paper.picture"));
        RequestUtil.getUserPermission().setPermissionList(List.of("product:item:techQuery"));
        service.queryFilePage(page, query);
        service.blockedFileKeys(keys);
        verify(lines).queryFilePage(page, query, null, Set.of(), Set.of());
        verify(lines).blockedFileKeys(keys, null, Set.of(), Set.of());
    }

    /** 技术原件独立授权。只授权图片 -> 原件下载拒绝 -> 撤回字段后无当前授权来源仍拒绝。 */
    @Test
    void paperFileDownloadChecksColumnAndHistoricalOwnership() {
        allowTech();
        // 仅图片可见时，原件不能通过通用下载入口读取。
        when(fields.canView("productItemTechPaper", "picture")).thenReturn(true);
        when(lines.fileAccess(eq("paper"), any(), eq(Set.of("paper.picture")))).thenReturn(1);
        assertThrows(BusinessException.class, () -> service.checkFileAccess("paper"));
        // 同一组独立授予原件，当前来源在授权范围内才可读取。
        when(fields.canView("productItemTechPaper", "paperFile")).thenReturn(true);
        when(lines.fileAccess(eq("paper"), any(), eq(Set.of("paper.picture", "paper.paperFile")))).thenReturn(2, 1);
        assertDoesNotThrow(() -> service.checkFileAccess("paper"));
        assertThrows(BusinessException.class, () -> service.checkFileAccess("paper"));
        // 没有历史技术归属时不替代普通文件访问控制。
        assertDoesNotThrow(() -> service.checkFileAccess("unbound"));
    }

    /** 验证组保存入口也执行多行附件授权。先给单行写权 -> 绑定两行 -> 拒绝并确认未写技术行。 */
    @Test
    void multiPaperBindingRequiresIndependentPermissionBeforeFileLookup() {
        allowTech();
        // 授予新增资料和文件上传权限，不授予批量上传。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "product:item:update",
                "product:item:techSave", "support:file:upload"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(eq("productItemTechPaper"), anyString())).thenReturn(true);
        when(fields.canEdit(eq("productItemTechPaperCreate"), anyString())).thenReturn(true);
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        // 原件和图片分别写入两条纸样，需批量操作权。
        var first = new ProductItemTechUpdateDTO.Row();
        first.setSchemeName("分类甲");
        first.setCode("ZY01");
        first.setName("前片");
        first.setPaperFile("101");
        var next = new ProductItemTechUpdateDTO.Row();
        next.setSchemeName("分类甲");
        next.setCode("ZY02");
        next.setName("后片");
        next.setPicture("102");
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(0);
        input.setRows(List.of(first, next));
        assertThrows(BusinessException.class, () -> service.update(15L, "paper", input));
        verify(lines, never()).insert(any(ProductItemTechLineEntity.class));
    }

    /** 图样来源校验。已审纸样和当前款号的行键须同时满足 -> 异款或未审核均拒绝。 */
    @Test
    void rejectPatternWithForeignOrUnapprovedPaper() {
        allowTech();
        when(fields.canView(eq("productItemTechPaper"), anyString())).thenReturn(true);
        when(fields.canView(eq("productItemTechPattern"), anyString())).thenReturn(true);
        when(fields.canEdit(eq("productItemTechPatternCreate"), anyString())).thenReturn(true);
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        // 同一事务内先读图样组旧版本，再检查纸样组审核状态。
        var paper = new ProductItemTechVersionEntity();
        paper.setApprovedFlag(false);
        when(versions.selectOne(any())).thenReturn(null, paper, null, paper);
        var row = new ProductItemTechUpdateDTO.Row();
        row.setCode("TY01");
        row.setName("口袋");
        row.setPaperId(999L);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(0);
        input.setRows(List.of(row));
        assertThrows(BusinessException.class, () -> service.update(15L, "pattern", input));
        paper.setApprovedFlag(true);
        when(lines.rows(15L, "paper")).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.update(15L, "pattern", input));
        verify(lines, never()).insert(any(ProductItemTechLineEntity.class));
    }

    /** 纸样审核与图样关联。先核对权限 -> 审核 -> 验证被引用时拒绝撤审 -> 解除引用后撤审。 */
    @Test
    void approvedPaperCannotBeRevokedWhilePatternReferencesIt() {
        allowTech();
        // 纸样和图样分别拥有源字段权限，撤回编号后关联键也应消失。
        when(fields.canView(eq("productItemTechPaper"), anyString())).thenReturn(true);
        when(fields.canView(eq("productItemTechPattern"), anyString())).thenReturn(true);
        var paper = new ProductItemTechLineEntity();
        paper.setId(25L);
        paper.setCode("ZY01");
        paper.setName("前片");
        var pattern = new ProductItemTechLineEntity();
        pattern.setId(27L);
        pattern.setPaperId(25L);
        when(lines.rows(15L, "paper")).thenReturn(List.of(paper));
        when(lines.rows(15L, "pattern")).thenReturn(List.of(pattern));
        when(fields.canView("productItemTechPaper", "code")).thenReturn(false);
        assertNull(service.queryDetail(15L, "pattern").getRows().getFirst().getPaperId());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "pattern", Set.of("paperId")));
        when(fields.canView("productItemTechPaper", "code")).thenReturn(true);
        assertEquals(25L, service.queryDetail(15L, "pattern").getRows().getFirst().getPaperId());
        // 模拟分组版本及乐观锁，先验证无操作权拒绝。
        var version = new ProductItemTechVersionEntity();
        version.setGroupCode("paper");
        version.setItemId(15L);
        version.setId(10L);
        version.setVersion(1);
        version.setApprovedFlag(false);
        when(versions.selectOne(any())).thenReturn(version);
        when(versions.update(any(ProductItemTechVersionEntity.class), any())).thenAnswer(call -> {
            version.setVersion(version.getVersion() + 1);
            return 1;
        });
        assertThrows(BusinessException.class, () -> service.review(15L, "paper", 1, true));
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(actor);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "product:item:paperApprove", "product:item:paperRevoke"));
        RequestUtil.setPermissionSource(() -> grants);
        assertTrue(service.review(15L, "paper", 1, true).getApprovedFlag());
        assertThrows(BusinessException.class, () -> service.review(15L, "paper", 2, false));
        assertEquals(2, version.getVersion());
        pattern.setPaperId(null);
        assertFalse(service.review(15L, "paper", 2, false).getApprovedFlag());
        assertEquals(3, version.getVersion());
    }

    @Test
    void eachGroupAndCreateResourceExactlyMatchPermittedKeys() {
        for (Group group : Group.values()) {
            for (String suffix : List.of("", "Create")) {
                var model = java.util.Arrays.stream(ProductItemTechFields.class.getDeclaredClasses())
                        .filter(c -> group.resource.concat(suffix).equals("productItemTech" + c.getSimpleName())).findFirst().orElseThrow();
                var expected = new java.util.HashSet<>(group.keys);
                if (suffix.isEmpty() && group.reviewable()) expected.add("approvedFlag");
                if (suffix.isEmpty() && group == Group.FILL) expected.add("fillWeight");
                if (suffix.isEmpty() && group == Group.BOX) expected.add("volume");
                assertEquals(expected, java.util.Arrays.stream(model.getDeclaredFields())
                        .map(java.lang.reflect.Field::getName).collect(java.util.stream.Collectors.toSet()));
            }
        }
        assertThrows(BusinessException.class, () -> Group.of("other"));
    }

    @Test
    void conditionallyClearOnlyEditableValuesAndPreserveOtherFields() {
        var old = new ProductItemTechLineEntity();
        old.setId(10L);
        old.setName("附加费用");
        old.setPrice(BigDecimal.TEN);
        old.setRemark("说明");
        var patch = new ProductItemTechUpdateDTO.Row();
        patch.setId(10L);
        patch.setClearFields(List.of("price"));
        assertThrows(BusinessException.class, () -> merge(Group.FEE, patch, old, "remark"::equals));
        patch.setClearFields(List.of("remark"));
        var merged = merge(Group.FEE, patch, old, "remark"::equals);
        assertNull(merged.getRemark());
        assertEquals(BigDecimal.TEN, merged.getPrice());
        patch.setRemark("冲突");
        assertThrows(BusinessException.class, () -> merge(Group.FEE, patch, old, k -> true));
    }

    @Test
    void foreignIdsCrossGroupKeysAndMissingRequiredFieldsAreRejected() {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setName("测试");
        row.setId(3L);
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
        row.setId(null);
        row.setCountry("中国");
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
        assertEquals("中国", merge(Group.WASH, row, null, k -> true).getCountry());
        row.setCountry(null);
        assertThrows(BusinessException.class, () -> merge(Group.FEE, row, null, k -> true));
        row.setName(" ");
        assertThrows(BusinessException.class, () -> merge(Group.PACK, row, null, k -> true));
    }

    @Test
    void validateMaterialAndStyleReferencesAgainstSavedSnapshot() {
        var row = new ProductItemTechUpdateDTO.Row();
        row.setMaterialLineId(3L);
        assertThrows(BusinessException.class, () -> merge(Group.CONSUMPTION, row, null, k -> true));
        row.setStyleColor("A");
        row.setStyleSize("L");
        row.setColorNumber("藏青 (01)");
        var merged = merge(Group.CONSUMPTION, row, null, k -> true);
        var snapshot = new ProductMaterialVO.Snapshot();
        assertThrows(BusinessException.class, () -> checkSnapshot(merged, snapshot));
        snapshot.setColors(List.of("藏青 (01)"));
        checkSnapshot(merged, snapshot);
        checkVariant(merged, List.of("A"), List.of("L"));
        assertThrows(BusinessException.class, () -> checkVariant(merged, List.of("B"), List.of("L")));
        assertThrows(BusinessException.class, () -> checkVariant(merged, List.of("A"), List.of("M")));
        merged.setSpecName("160cm");
        assertThrows(BusinessException.class, () -> checkSnapshot(merged, snapshot));
    }

    @Test
    void sourcePermissionMustAlsoBeVisible() {
        when(fields.canView("productItemTechConsumption", "styleSize")).thenReturn(true);
        assertFalse(ProductItemTechService.canViewGroup(fields, "consumption"));
        when(fields.canView("productItem", "materials")).thenReturn(true);
        assertFalse(ProductItemTechService.canViewGroup(fields, "consumption"));
        when(fields.canView("productItem", "sizes")).thenReturn(true);
        assertTrue(ProductItemTechService.canViewGroup(fields, "consumption"));
    }

    @Test
    void hidePriceOnReadAndRefuseWholeWebhookWhenItIsMapped() {
        allowTech();
        var row = new ProductItemTechLineEntity();
        row.setId(1L);
        row.setName("检测");
        row.setPrice(BigDecimal.TEN);
        when(lines.rows(15L, "fee")).thenReturn(List.of(row));
        var visible = service.queryDetail(15L, "fee").getRows().getFirst();
        assertEquals("检测", visible.getName());
        assertNull(visible.getPrice());
        assertThrows(BusinessException.class, () -> service.queryWebhook(15L, "fee", Set.of("name", "price")));
        assertThrows(BusinessException.class, () -> service.queryDetail(16L, "fee"));
    }

    @Test
    void approvalsUseSeparatePermissionsAndBlockEditsUntilReversed() {
        allowTech();
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(actor);
        var grants = new UserPermission();
        var codes = new java.util.ArrayList<>(List.of("product:item:query", "product:item:techQuery",
                "product:item:update", "product:item:techSave", "product:item:packApprove"));
        grants.setPermissionList(codes);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(eq("productItemTechFee"), anyString())).thenReturn(true);
        var version = new ProductItemTechVersionEntity();
        version.setId(5L);
        version.setItemId(15L);
        version.setGroupCode("fee");
        version.setVersion(1);
        version.setApprovedFlag(false);
        when(versions.selectOne(any())).thenReturn(version);
        when(versions.update(any(ProductItemTechVersionEntity.class), any())).thenAnswer(call -> {
            var current = call.getArgument(0, ProductItemTechVersionEntity.class);
            current.setVersion(current.getVersion() + 1);
            return 1;
        });
        var current = new ProductItemTechLineEntity();
        current.setId(11L);
        current.setName("运费");
        current.setPrice(BigDecimal.TEN);
        when(lines.rows(15L, "fee")).thenReturn(List.of(current));
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 1, true));
        codes.add("product:item:feeApprove");
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, true));
        assertTrue(service.review(15L, "fee", 1, true).getApprovedFlag());
        assertEquals(8L, version.getApproverId());
        assertNotNull(version.getApproveTime());
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, true));
        var change = new ProductItemTechUpdateDTO();
        change.setRows(List.of());
        change.setVersion(2);
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", change));
        assertThrows(BusinessException.class, () -> service.review(15L, "fee", 2, false));
        codes.add("product:item:feeRevoke");
        assertFalse(service.review(15L, "fee", 2, false).getApprovedFlag());
        assertNull(version.getApproverId());
        assertNull(version.getApproveTime());
        assertEquals(3, version.getVersion());
    }

    @Test
    void stateIsIndependentlyProtectedAndCannotBeInferredFromEdits() {
        allowTech();
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(false);
        assertNull(service.queryDetail(15L, "fee").getApprovedFlag());
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", new ProductItemTechUpdateDTO()));
        verify(items, never()).lockItems(any(), any());
    }

    @Test
    void auditHidesRawSnapshotsAndStripsGroupVersionAfterPermissionCheck() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:item:techQuery", "support:dataChangeLog:detail"));
        RequestUtil.setOpenAccount(8L);
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("productItemTechPack", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "name")).thenReturn(true);
        when(fields.canView("productItemTechFee", "approvedFlag")).thenReturn(true);
        var provider = new ProductItemSnapshotProvider(items, null, null, fields, new ObjectMapper());
        var row = new DataChangeLogVO();
        row.setBeforeData("原始快照");
        row.setAfterData("原始快照");
        var change = DataChangeLogFieldChange.builder().field("techFee").before("未审核#1").after("已审核#2").build();
        var denied = DataChangeLogFieldChange.builder().field("techPack").before("原始值").after("原始值").build();
        row.setChangeDetail(DataChangeLogDetail.builder().fields(List.of(change, denied)).build());
        provider.filter(row);
        assertNull(row.getAfterData());
        assertNull(row.getBeforeData());
        assertEquals(List.of(change), row.getChangeDetail().getFields());
        assertEquals("其他费用", change.getLabel());
        assertEquals("未审核", change.getBefore());
        assertEquals("已审核（已更新）", change.getAfter());
        grants.setPermissionList(List.of("product:item:query", "support:dataChangeLog:detail"));
        provider.filter(row);
        assertTrue(row.getChangeDetail().getFields().isEmpty());
    }

    @Test
    void unchangedValuesAndDecimalPaddingAreNotChanges() {
        var previous = new ProductItemTechLineEntity();
        previous.setId(11L);
        previous.setName("检测");
        previous.setPrice(BigDecimal.TEN);
        var input = new ProductItemTechUpdateDTO.Row();
        input.setId(11L);
        input.setPrice(new BigDecimal("10.0000"));
        var same = merge(Group.FEE, input, previous, k -> true);
        assertFalse(changed(Group.FEE, previous, same));
        same.setPrice(new BigDecimal("10.0001"));
        assertTrue(changed(Group.FEE, previous, same));
    }

    @Test
    void staleGroupDoesNotReachDataWrites() {
        allowTech();
        var previous = new ProductItemTechVersionEntity();
        previous.setVersion(2);
        when(versions.selectOne(any())).thenReturn(previous);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(1);
        input.setRows(List.of());
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", input));
        verifyNoInteractions(lines);
    }

    @Test
    void createNeedsSeparateWriteGrantAndNotOnlyEdit() {
        allowTech();
        when(versions.insert(any(ProductItemTechVersionEntity.class))).thenReturn(1);
        when(fields.canView("productItemTechFee", "price")).thenReturn(true);
        when(fields.canEdit(eq("productItemTechFee"), anyString())).thenReturn(true);
        var row = new ProductItemTechUpdateDTO.Row();
        row.setName("测试");
        row.setPrice(BigDecimal.TEN);
        var input = new ProductItemTechUpdateDTO();
        input.setVersion(0);
        input.setRows(List.of(row));
        assertThrows(BusinessException.class, () -> service.update(15L, "fee", input));
        verify(lines, never()).insert(any(ProductItemTechLineEntity.class));
        when(fields.canEdit(eq("productItemTechFeeCreate"), anyString())).thenReturn(true);
        when(lines.insert(any(ProductItemTechLineEntity.class))).thenAnswer(call -> {
            call.getArgument(0, ProductItemTechLineEntity.class).setId(22L);
            return 1;
        });
        var result = service.update(15L, "fee", input);
        assertEquals(1, result.getVersion());
        assertEquals(22L, result.getRows().getFirst().getId());
    }
}
