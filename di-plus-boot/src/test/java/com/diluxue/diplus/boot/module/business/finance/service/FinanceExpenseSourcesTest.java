package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 异常费用原始单据与图片边界。不连接真实数据库及文件系统。
 * @author DiPlus
 * @since 2026/12/28
 */
class FinanceExpenseSourcesTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final CooperationDocumentDao cooperation = mock(CooperationDocumentDao.class);
    private final CooperationReferences references = mock(CooperationReferences.class);
    private final FileService files = mock(FileService.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FinanceExpenseSources service = new FinanceExpenseSources(fields, orders, cooperation,
            references, new DataScopeOperations(resolver), files);
    private final FinanceDocument doc = new FinanceDocument();
    private final Map<String,Object> output = new HashMap<>();

    /** 普通用户仅获面料采购和两种外协单授权。 */
    @BeforeEach
    void setup() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "expense");
        TableInfoHelper.initTableInfo(metadata, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(metadata, CooperationDocument.class);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:fabricpurchase:query", "cooperation:process:query", "cooperation:processin:query",
                "basic:warehouse:query", "support:file:upload"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 2L, List.of()));
        doc.id = 51L;
        doc.kind = "payableexpense";
        doc.partnerType = "SUPPLIER";
        doc.partnerId = 91L;
        output.put("partnerId", "91");
    }

    /** 测试退出后清除模拟身份。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 异常费用引用四种来源，图片复用到有权限的单据，均允许为空。 */
    @Test
    void optionalAndExclusive() {
        for (var k : FinanceKind.values()) {
            int expected = switch (k) {
                case payableexpense -> 6;
                case payablestatement, prepayment, receivableexpense, receipt -> 2;
                default -> 0;
            };
            assertEquals(expected, k.headers.stream().filter(FinanceExpenseSources::extra).count());
            assertFalse(k.required.stream().anyMatch(FinanceExpenseSources::extra));
        }
        service.verify(doc, true, null);
        doc.accessoryPurchaseId = 101L;
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
        doc.fabricPurchaseId = 101L;
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
        doc.accessoryPurchaseId = null;
        doc.partnerType = "FACTORY";
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
        verifyNoInteractions(orders, cooperation);
    }

    /** 跨供应商不能通过输出单号和主键，字段被撤销时同样隐藏。 */
    @Test
    void supplierAndPartyRightMustMatch() {
        doc.fabricPurchaseId = 31L;
        var purchase = new TradeOrderEntity();
        purchase.setId(31L);
        purchase.setOrderNo("PO-1");
        purchase.setPartyId(92L);
        when(orders.selectList(any())).thenReturn(List.of(purchase));
        service.project(List.of(doc), Map.of(doc.id, output), false, true);
        assertFalse(output.containsKey("fabricPurchaseId"));
        assertThrows(BusinessException.class, () -> service.project(List.of(doc), Map.of(doc.id, output), true, true));
        purchase.setPartyId(91L);
        service.project(List.of(doc), Map.of(doc.id, output), false, true);
        assertEquals("PO-1", output.get("fabricPurchaseName"));
        when(fields.canView("fabricPurchase", "partyId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
    }

    /** 入库必须来自同厂且可见的加工单及有权仓库。 */
    @Test
    void receiptRequiresBothSourcesAndWarehouse() {
        doc.partnerType = "FACTORY";
        doc.processInId = 9L;
        var parent = new CooperationDocument();
        parent.id = 17L;
        parent.factoryId = 91L;
        parent.number = "OUT-1";
        var receipt = new CooperationDocument();
        receipt.id = 9L;
        receipt.number = "IN-1";
        receipt.sourceId = 17L;
        receipt.warehouseId = 2L;
        when(cooperation.selectList(any())).thenReturn(List.of(receipt)).thenReturn(List.of(parent))
                .thenReturn(List.of(receipt)).thenReturn(List.of(parent));
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
        when(references.canSeeWarehouse(2L)).thenReturn(true);
        service.verify(doc, true, null);
        when(fields.canView("cooperationProcess", "factoryId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.verify(doc, true, null));
    }

    /** 私有凭据不进入静态目录，通用文件签名与下载接口不可生成访问地址。 */
    @Test
    void isolatedStorageAndAuthorizedStream(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp) throws java.io.IOException {
        var root = temp.resolve("upload");
        var props = new org.springframework.boot.autoconfigure.web.ServerProperties();
        props.setPort(18080);
        var disk = new com.diluxue.diplus.base.module.support.file.service.FileStorageLocalServiceImpl(
                root.toString(), "http://localhost:18080/upload/", props);
        disk.initUrlPrefix();
        var bytes = new byte[]{1, 2, 3};
        var file = new org.springframework.mock.web.MockMultipartFile("file", "receipt.png", "image/png", bytes);
        var uploaded = disk.upload(file, "private/finance/expense/imageFileId1-new/").getData();
        assertNull(uploaded.getFileUrl());
        assertFalse(java.nio.file.Files.exists(root.resolve(uploaded.getFileKey())));
        assertFalse(disk.getFileUrl(uploaded.getFileKey()).getOk());
        assertFalse(disk.download(uploaded.getFileKey()).getOk());
        try (var stream = disk.openStream(uploaded.getFileKey())) {
            assertArrayEquals(bytes, stream.readAllBytes());
        }
    }

    /** 未绑定必须是本人且具备该图片位写权；已绑定则按原单范围与当前图片位授权。 */
    @Test
    void boundImagesRequireCurrentSlotAndDocument() {
        var finance = mock(FinanceService.class);
        var protectedFiles = new FinanceExpenseFiles(finance, fields, files, null, null);
        var file = new FileVO();
        file.setId(31L);
        file.setFolderType(16);
        file.setFileName("凭证.jpg");
        file.setFileType("jpg");
        file.setFileSize(100);
        file.setFileKey("private/finance/expense/imageFileId1-new/file.jpg");
        file.setCreateBy(RequestUtil.getRequestUserId());
        when(files.getFileListByIds(List.of(31L))).thenReturn(List.of(file));
        when(finance.authorized(eq(FinanceKind.payableexpense), anyString())).thenReturn(true);
        when(fields.canEdit("financePayableexpenseCreate", "imageFileId1")).thenReturn(true);
        assertSame(file, protectedFiles.authorize("imageFileId1", null, 31L));
        file.setCreateBy(999L);
        assertThrows(BusinessException.class, () -> protectedFiles.authorize("imageFileId1", null, 31L));
        file.setBusinessId(doc.id);
        doc.imageFileId1 = 31L;
        when(finance.read(FinanceKind.payableexpense, doc.id, false, true)).thenReturn(doc);
        assertSame(file, protectedFiles.authorize("imageFileId1", doc.id, 31L));
        assertThrows(BusinessException.class, () -> protectedFiles.authorize("imageFileId1", null, 31L));
        assertThrows(BusinessException.class, () -> protectedFiles.authorize("imageFileId2", doc.id, 31L));
        doc.imageFileId1 = null;
        assertThrows(BusinessException.class, () -> protectedFiles.authorize("imageFileId1", doc.id, 31L));
        doc.imageFileId1 = 31L;
        when(finance.authorized(FinanceKind.payableexpense, "imageFileId1")).thenReturn(false);
        assertThrows(BusinessException.class, () -> protectedFiles.authorize("imageFileId1", doc.id, 31L));
    }

    /** 新引用要求本人文件或独立查询权，已有记录预览不能输出上传人和其他业务身份。 */
    @Test
    void imagesRespectOwnershipFolderAndProjection() {
        var file = new FileVO();
        file.setId(70L);
        file.setFileName("凭证.jpg");
        file.setFolderType(16);
        file.setFileType("jpg");
        file.setFileSize(500);
        file.setFileKey("private/finance/expense/imageFileId1-new/test.jpg");
        file.setCreateBy(71L);
        file.setCreatorName("不应返回");
        file.setBusinessId(null);
        doc.imageFileId1 = 70L;
        when(files.getFileListByIds(List.of(70L))).thenReturn(List.of(file));
        assertThrows(BusinessException.class, () -> service.verifyUploads(doc, null));
        file.setCreateBy(RequestUtil.getRequestUserId());
        service.verifyUploads(doc, null);
        file.setBusinessId(doc.id);
        assertThrows(BusinessException.class, () -> service.verifyUploads(doc, null));
        service.project(List.of(doc), Map.of(doc.id, output), false, true);
        var shown = (FileVO)output.get("imageFile1");
        assertNotNull(shown);
        assertNull(shown.getCreateBy());
        assertNull(shown.getCreatorName());
        assertNull(shown.getBusinessId());
        assertNull(shown.getFileKey());
        assertNull(shown.getFileUrl());
        assertEquals("凭证.jpg", output.get("imageFileName1"));
        file.setFolderType(13);
        assertThrows(BusinessException.class, () -> service.verifyUploads(doc, null));
        file.setFolderType(16);
        file.setFileType("xlsx");
        assertFalse(FinanceExpenseSources.image(file, "imageFileId1", doc.id));
        file.setFileType("png");
        file.setFileSize(10 * 1024 * 1024);
        assertFalse(FinanceExpenseSources.image(file, "imageFileId1", doc.id));
        file.setFileSize(1024);
        assertFalse(FinanceExpenseSources.image(file, "imageFileId2", doc.id));
    }
}
