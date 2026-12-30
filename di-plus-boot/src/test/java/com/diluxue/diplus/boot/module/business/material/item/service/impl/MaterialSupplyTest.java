package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.mockito.ArgumentMatchers;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemLinks;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialSupplierHistoryDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialSupplierHistoryEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 面辅料选商入口隔离、反查授权与转供事实回归。
 * @author Codex
 * @since 2026/12/29
 */
class MaterialSupplyTest {
    /** 模拟两个档案入口分别授权的字段。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 仅装配被测的物料服务，不使用外部数据库。 */
    private final MaterialItemServiceImpl service = new MaterialItemServiceImpl(fields, null, null, null,
            null, null, null, null, null, null);

    /** 实际导入预检 -> 首存未选 -> 选商服务拒绝时向事务调用方抛错。 */
    @Test
    void importPrecheckDoesNotRecordFactsAndSavingUsesAssignedId() {
        // 模拟真实辅料部门和物料写入后由 MP 赋予的来源标识。
        var actor = mock(RequestUser.class);
        when(actor.getDepartmentId()).thenReturn(42L);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(MaterialArchive.ACCESSORY.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 5L, List.of()));
        var mapper = mock(MaterialItemDao.class);
        when(mapper.categoryAccessory(3L)).thenReturn(true);
        when(mapper.insert(any(MaterialItemEntity.class))).thenAnswer(call -> {
            // 模拟插入成功后的主键和自动填充，供断言实际记录时点。
            var saved = call.getArgument(0, MaterialItemEntity.class);
            saved.setId(501L);
            saved.setCreateBy(5L);
            return 1;
        });
        // 使用真实验证、建档与预检方法，隔离转换、设计、文件和外部领域。
        var selection = mock(SrmSelectionService.class);
        var target = new MaterialItemServiceImpl(fields, mock(MaterialItemDetails.class), null,
                mock(MaterialCategoryService.class), null, mock(MaterialConversionService.class), null, null, resolver, null);
        ReflectionTestUtils.setField(target, "baseMapper", mapper);
        ReflectionTestUtils.setField(target, "selection", selection);
        ReflectionTestUtils.setField(target, "pageDesign", mock(PageDesignService.class));
        ReflectionTestUtils.setField(target, "links", mock(MaterialItemLinks.class));
        var input = new MaterialItemAddDTO();
        input.setCode("YL-001");
        input.setName("纽扣");
        input.setCategoryId(3L);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getRequestUser).thenReturn(actor);
            MaterialArchive.ACCESSORY.withImportTarget(() -> {
                // 预检可以核对资格，但没有物料主键，不得提前产生选商记录。
                target.validateImport(input);
                verify(selection).validateMaterial(argThat(row -> row.getAccessoryFlag() && row.getId() == null),
                        isNull(), isNull(), isNull());
                verifyNoMoreInteractions(selection);
                // 导入首存未选，供方为空也有唯一真实物料主键、来源类别、部门和版本。
                assertEquals("501", target.createImported(input));
                verify(selection).material(argThat(row -> row.getId() == 501L && row.getAccessoryFlag()
                        && row.getSupplierId() == null && row.getVersion() == 0 && row.getDepartmentId() == 42L
                        && row.getCreateBy() == 5L), eq(true), isNull(), isNull(), isNull());
                // 普通新增与导入复用同一个持久化入口，选商异常须原样传播供事务回滚。
                doThrow(new BusinessException("选商记录失败")).when(selection).material(any(), eq(true), isNull(), isNull(), isNull());
                assertThrows(BusinessException.class, () -> target.create(input));
                return null;
            });
        }
    }

    /** 验证他人上传的通用附件需要原记录授权 -> 同一物料图片和附件不能跨组复用。 */
    @Test
    void filesRequireAnAccessibleSourceBeforeSigning() {
        // 初始化离线查询所需的文件表元数据。
        if (TableInfoHelper.getTableInfo(FileEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), FileEntity.class);
        }
        // 已上传但没有物料引用的文件不允许随意绑定。
        var file = new FileEntity();
        file.setId(9L);
        file.setFileType("jpg");
        var files = mock(FileService.class);
        when(files.list(ArgumentMatchers.<Wrapper<FileEntity>>any())).thenReturn(List.of(file));
        var mapper = mock(MaterialItemDao.class);
        var resolver = mock(DataScopeResolver.class);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of());
        when(resolver.resolve(MaterialArchive.FABRIC.scope)).thenReturn(scope);
        // 只给面料图片的查看权，复用时还要原记录命中。
        var target = new MaterialItemServiceImpl(fields, null, null, null, null, null, files, null, resolver, null);
        ReflectionTestUtils.setField(target, "baseMapper", mapper);
        when(fields.canView("materialItem", "imageIds")).thenReturn(true);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            grants.when(() -> StpAdminUtil.hasPermission("material:item:query")).thenReturn(true);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(target, "verifyFiles", List.of("9"), true));
            when(mapper.visibleFileCount(List.of(9L), true, false, scope)).thenReturn(1);
            ReflectionTestUtils.invokeMethod(target, "verifyFiles", List.of("9"), true);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(target, "verifyFiles", List.of("9"), false));
            verify(files, never()).getFileListByIds(any());
        }
        // 正面和背面按关联顺序显示，列表不查询第三张或无权附件。
        var row = new MaterialItemVO();
        row.setImageIds(List.of("9", "4", "3"));
        row.setAttachmentIds(List.of("7"));
        var front = new FileVO();
        front.setId(9L);
        front.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        front.setFileKey("private/common/di-plus-demo/4.png");
        var back = new FileVO();
        back.setId(4L);
        back.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        when(files.getFileListByIds(any())).thenReturn(List.of(back, front));
        ReflectionTestUtils.invokeMethod(target, "attach", List.of(row), false, MaterialArchive.FABRIC);
        assertEquals(List.of(9L, 4L), row.getImageFiles().stream().map(FileVO::getId).toList());
        assertEquals(front.getFileKey(), row.getImageFiles().getFirst().getFileKey());
        assertEquals(List.of("9", "4"), row.getImageIds());
        assertNull(row.getAttachmentIds());
    }

    /** 仅授辅料查看权限，核对图片鉴权键、附件隔离、错绑目录及面料拒绝访问。 */
    @Test
    void thumbnailKeysRespectArchiveAndFileGroup() {
        var files = mock(FileService.class);
        var target = new MaterialItemServiceImpl(fields, null, null, null, null, null, files, null, null, null);
        when(fields.canView("materialAccessory", "imageIds")).thenReturn(true);
        when(fields.canView("materialAccessory", "attachmentIds")).thenReturn(true);
        var image = new FileVO();
        image.setId(1L);
        image.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        image.setFileKey("private/common/di-plus-demo/6.png");
        var attachment = new FileVO();
        attachment.setId(2L);
        attachment.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        attachment.setFileKey("private/common/di-plus-demo/care.txt");
        var protectedFile = new FileVO();
        protectedFile.setId(3L);
        protectedFile.setFolderType(FileFolderTypeEnum.PARTNER_ARCHIVE.getValue());
        protectedFile.setFileKey("private/partner/archive/sample.png");
        when(files.getFileListByIds(any())).thenReturn(List.of(attachment, image, protectedFile));
        var row = new MaterialItemVO();
        row.setImageIds(List.of("1", "3"));
        row.setAttachmentIds(List.of("2"));
        ReflectionTestUtils.invokeMethod(target, "attach", List.of(row), true, MaterialArchive.ACCESSORY);
        assertEquals(1, row.getImageFiles().size());
        assertEquals(image.getFileKey(), row.getImageFiles().getFirst().getFileKey());
        assertNull(row.getAttachmentFiles().getFirst().getFileKey());
        // 无面料权限时直接截断，不再调用文件服务。
        var hidden = new MaterialItemVO();
        hidden.setImageIds(List.of("1"));
        ReflectionTestUtils.invokeMethod(target, "attach", List.of(hidden), false, MaterialArchive.FABRIC);
        assertNull(hidden.getImageIds());
        assertNull(hidden.getImageFiles());
        verify(files, times(1)).getFileListByIds(any());
    }

    /** 旧名原样保留 -> 启用后新增名称须有真实主键 -> 核对转供权限及可信名称。 */
    @Test
    void supplierNameCannotReplaceIdOrBypassTransfer() {
        // 启用选商后保留已有手填值，不允许新增手填供方。
        var selection = mock(SrmSelectionService.class);
        when(selection.enabled("MATERIAL")).thenReturn(true);
        ReflectionTestUtils.setField(service, "selection", selection);
        // 模拟供应商主档被授权，名称必须从服务端取。
        var partners = mock(PartnerArchiveService.class);
        when(partners.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(partners.referenceMaterialSupplier(92L)).thenReturn("真实供方");
        ReflectionTestUtils.setField(service, "partnerArchives", partners);
        // 无关联的旧文本允许保留，复制成新档必须重新确认。
        var old = new MaterialItemEntity();
        old.setSupplierName("旧供应商");
        var row = new MaterialItemEntity();
        row.setSupplierName(old.getSupplierName());
        ReflectionTestUtils.invokeMethod(service, "resolveSupplier", row, old);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "resolveSupplier", row, null));
        // 模拟真实切换，普通编辑权限不能代替转供权限。
        old.setSupplierId(91L);
        row.setSupplierId(92L);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "resolveSupplier", row, old));
            grants.when(() -> StpAdminUtil.hasPermission("material:item:transfer")).thenReturn(true);
            ReflectionTestUtils.invokeMethod(service, "resolveSupplier", row, old);
            assertEquals("真实供方", row.getSupplierName());
            // 解除关联不保留旧主供方当前名称。
            row.setSupplierId(null);
            row.setSupplierName(old.getSupplierName());
            ReflectionTestUtils.invokeMethod(service, "resolveSupplier", row, old);
            assertNull(row.getSupplierName());
        }
    }

    /** 解析实际物料 XML -> 验证规范库与待整理互补，供方档案和曾供方查询只使用各自的键。 */
    @Test
    void directoryAndSupplierFiltersAreAppliedBeforePaging() throws IOException {
        // 仅绑定参数，独立验证 Mapper 的条件表达式，不连接业务库。
        var configuration = new Configuration();
        // 人员筛选与通用档案工作台共用同格权限片段。
        var rules = "mapper/system/design/PageRecordDao.xml";
        try (var xml = Resources.getResourceAsStream(rules)) {
            new XMLMapperBuilder(xml, configuration, rules, configuration.getSqlFragments()).parse();
        }
        // 定位生产 XML；未使用的跨域单据反查不在本断言范围内。
        var resource = "mapper/business/material/MaterialItemDao.xml";
        try (var xml = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(xml, configuration, resource, configuration.getSqlFragments()).parse();
        }
        // 取实际分页映射，避免触发其他单据引用校验语句的解析。
        var statement = configuration.getMappedStatement(MaterialItemDao.class.getName() + ".selectExtended", false);
        // 一次组合查询验证分组、供方档案编码和原供应商历史。
        var query = new MaterialItemQueryDTO();
        query.setNormalized(true);
        query.setFirstName("网纱");
        query.setFormerSupplierId(501L);
        query.setSupplierArchiveCode("PS01");
        // 物料类别由入口参数绑定，使用编译后的固定范围，不能从用户字段拼入 SQL。
        var args = Map.of("query", query, "resource", "materialAccessory", "filters", List.of(),
                "ew", Map.of("sqlSegment", "accessory_flag = 1"));
        // 按全部规范路径过滤时不使用 NOT EXISTS，供应商料号也不得参与。
        var valid = statement.getBoundSql(args);
        assertTrue(valid.getSql().contains("sc.first_name = ?"));
        assertFalse(valid.getSql().contains("NOT EXISTS"));
        assertTrue(valid.getSql().contains("h.previous_supplier_id = ?"));
        assertTrue(valid.getSql().contains("a.id = material_item.supplier_id"));
        assertFalse(valid.getSql().contains("material_item.supplier_code"));
        assertEquals(Boolean.TRUE, valid.getAdditionalParameter("accessory"));
        // 携带全量员工范围的多人筛选条件，验证共用人员片段挂接到物料主条件 EXISTS 中
        var people = new PageDesignService.Filter("ext_123",List.of("17"),false,List.of(),null,
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL,17L,List.of()));
        // 在原测试参数副本上替换 filters，避免修改不可变 Map 或影响后续待整理断言的 filters 空列表口径
        var scoped = new HashMap<String,Object>(args);
        scoped.put("filters",List.of(people));
        // 渲染含多人筛选的物料扩展查询 SQL，此时人员范围仍为原参数对象 people 的独立参数
        var sql = statement.getBoundSql(scoped).getSql();
        assertTrue(sql.contains("peer.row_id=ev.row_id") && sql.contains("staff.disabled_flag=0")
                && sql.contains("staff.id IS NULL") && !sql.contains("staff.department_id IN"),sql);
        // 待整理使用相同规范判断的补集，丢失原分类也应进入待整理。
        query.setFirstName(null);
        query.setNormalized(false);
        assertTrue(statement.getBoundSql(args).getSql().replaceAll("\\s+", " ").contains("NOT EXISTS"));
    }

    /** 首次补选 -> 仅改分类 -> 真实转供；前两次均不得造出历史。 */
    @Test
    void onlyRealTransfersCreateHistory() {
        // 插入失败必须回滚，成功须有原供方和更新后的主档版本。
        var history = mock(MaterialSupplierHistoryDao.class);
        ReflectionTestUtils.setField(service, "supplierHistory", history);
        var old = new MaterialItemEntity();
        old.setId(8L);
        var row = new MaterialItemEntity();
        row.setSupplierId(5L);
        row.setVersion(4);
        ReflectionTestUtils.invokeMethod(service, "recordTransfer", old, row);
        old.setSupplierId(5L);
        ReflectionTestUtils.invokeMethod(service, "recordTransfer", old, row);
        verifyNoInteractions(history);
        // 一次真实转供，失败不可被吞掉。
        old.setSupplierId(3L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "recordTransfer", old, row));
        verify(history).insert(argThat((MaterialSupplierHistoryEntity event) -> event.getMaterialId() == 8L
                && event.getMaterialVersion() == 4 && event.getPreviousSupplierId() == 3L && event.getNextSupplierId() == 5L));
    }

    /** 供货物料只按原档案字段权查询，曾供另核操作，禁止借主供方字段查看受限编码。 */
    @Test
    void supplierHistoryHasSeparatePermission() {
        // 模拟正常具备供应商查询和名称权。
        var partners = mock(PartnerArchiveService.class);
        when(partners.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        ReflectionTestUtils.setField(service, "partnerArchives", partners);
        when(fields.canView("materialAccessory", "supplierName")).thenReturn(true);
        // 只有辅料权限，面料入口和未授权曾供均应拒绝。
        var query = new MaterialItemQueryDTO();
        query.setFormerSupplierId(3L);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.ACCESSORY));
            grants.when(() -> StpAdminUtil.hasPermission("material:accessory:supplierHistory")).thenReturn(true);
            ReflectionTestUtils.invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.ACCESSORY);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.FABRIC));
            // 主档编码另需独立字段查看权限。
            query.setSupplierArchiveCode("P");
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.ACCESSORY));
        }
    }

    /** 目录字段不足 -> 映射已变 -> 有效映射通过并验证待整理查询的额外授权。 */
    @Test
    void directoryRequiresCurrentMappingAndOriginalFields() {
        // 先创建当前映射及旧物料节点。
        var mapper = mock(MaterialItemDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        var row = new MaterialItemEntity();
        row.setCategoryId(110L);
        var path = new MaterialItemVO();
        path.setSrmCategoryId(37L);
        when(mapper.directoryRows(List.of(110L), false, true)).thenReturn(List.of(path));
        try (var grants = mockStatic(StpAdminUtil.class)) {
            grants.when(() -> StpAdminUtil.hasPermission("material:category:query")).thenReturn(true);
            grants.when(() -> StpAdminUtil.hasPermission("srm:directory:query")).thenReturn(true);
            when(fields.canView("materialItem", "categoryId")).thenReturn(true);
            when(fields.canView("materialCategory", "code")).thenReturn(true);
            when(fields.canView("srmDirectory", "name")).thenReturn(true);
            when(fields.canView("srmDirectory", "enabled")).thenReturn(true);
            when(fields.canView("srmDirectory", "materialCategoryIds")).thenReturn(true);
            when(fields.canView("srmDirectory", "firstName")).thenReturn(true);
            // 缺主分类查看权限时禁止提交目录路径。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyDirectory", row, 37L));
            when(fields.canView("srmDirectory", "mainName")).thenReturn(true);
            // 切换后旧页面仍传原规范分类，必须冲突。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyDirectory", row, 36L));
            ReflectionTestUtils.invokeMethod(service, "verifyDirectory", row, 37L);
            // 待整理清单不能在无原因权限时暴露计数。
            var query = new MaterialItemQueryDTO();
            query.setNormalized(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.FABRIC));
            when(fields.canView("materialItem", "normalizeIssue")).thenReturn(true);
            assertEquals(Boolean.TRUE, ReflectionTestUtils.<Boolean>invokeMethod(service, "verifySupplyFilters", query, MaterialArchive.FABRIC));
        }
    }
}
