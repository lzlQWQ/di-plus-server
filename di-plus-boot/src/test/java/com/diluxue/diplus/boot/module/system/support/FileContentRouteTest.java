package com.diluxue.diplus.boot.module.system.support;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.impl.FileServiceImpl;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.support.file.controller.admin.FileController;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 通过真实 MVC 路由和文件服务核验演示图，文件记录与存储使用模拟对象。 */
class FileContentRouteTest {
    private static final String KEY = "private/common/di-plus-demo/1.png";
    private final FileController controller = new FileController();
    private final FileServiceImpl service = new FileServiceImpl();
    private final FileService.ProductFiles productFiles = mock(FileService.ProductFiles.class);
    private final FileDao dao = mock(FileDao.class);
    private final IFileStorageService storage = mock(IFileStorageService.class);
    private final PartnerArchiveService partners = mock(PartnerArchiveService.class);
    private final CustomerArchiveService customers = mock(CustomerArchiveService.class);
    private final ProductItemService items = mock(ProductItemService.class);

    @BeforeEach void prepare() {
        ReflectionTestUtils.setField(service,"baseMapper",dao);
        ReflectionTestUtils.setField(service,"productFiles",productFiles);
        ReflectionTestUtils.setField(service,"fileStorageService",storage);
        ReflectionTestUtils.setField(service,"systemEnvironment",new SystemEnvironment(false,"test",SystemEnvironmentEnum.DEV));
        ReflectionTestUtils.setField(controller,"fileService",service);
        ReflectionTestUtils.setField(controller,"partnerArchiveService",partners);
        ReflectionTestUtils.setField(controller,"customerArchiveService",customers);
        ReflectionTestUtils.setField(controller,"productItemService",items);
    }

    /** 文件管理不能仅靠文件查询权探查其他阶段的元数据，内部签名和下载也须先核验来源。 */
    @Test
    void hiddenProductKeysAreRejectedBeforeMetadataSigningOrDownload() {
        // 部分普通文件与隐藏款号文件混合时，整批签名必须在访问存储前失败。
        String ordinary = "common/visible.pdf";
        when(productFiles.blockedFileKeys(Set.of(KEY))).thenReturn(Set.of(KEY));
        when(productFiles.blockedFileKeys(Set.of(KEY, ordinary))).thenReturn(Set.of(KEY));
        assertFalse(service.getUrl(ordinary + "," + KEY).getOk());
        assertFalse(service.download(KEY, "").getOk());
        assertTrue(service.getFileList(List.of(KEY)).isEmpty());
        // 通用文件分页在业务 SQL 内完成范围过滤，不能先查原页再剔除。
        var query = new FileQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        query.setFileKey(KEY);
        service.queryPage(query);
        verify(productFiles).queryFilePage(any(), eq(query));
        verifyNoInteractions(dao, storage);
    }

    @Test void multiSegmentDownloadUsesGeneralPermissionsAndExactPng() throws Exception {
        var annotation = FileController.class.getMethod("download",String.class,HttpServletRequest.class,HttpServletResponse.class)
                .getAnnotation(SaCheckPermission.class);
        assertArrayEquals(new String[]{"support:file:query"},annotation.value());
        var file = new FileVO();
        file.setFileName("演示.png");
        file.setFolderType(1);
        file.setFileType("png");
        file.setFileKey(KEY);
        when(dao.getByFileKey(KEY)).thenReturn(file);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var response = mvc.perform(get("/admin/support/file/content/"+KEY)).andReturn().getResponse();
        assertEquals(200,response.getStatus());
        assertArrayEquals(new ClassPathResource("demo-files/"+KEY).getContentAsByteArray(),response.getContentAsByteArray());
        verify(partners).checkFileAccess(KEY);
        verify(customers).checkFileAccess(KEY);
        verify(items).checkImageAccess(KEY);
        verifyNoInteractions(storage);
        file.setFileType("zip");
        assertFalse(service.download(KEY,"").getOk());
        when(dao.getByFileKey(KEY)).thenReturn(null);
        assertFalse(service.download(KEY,"").getOk());
        verifyNoInteractions(storage);
    }

    /** 执行流程：已有文件记录但存储缺键 -> 按原权限顺序读取 -> 检查失败审计且响应不带下载头。 */
    @Test void authorizedMissingObjectReturnsSafeAuditedRejection() throws Exception {
        // 合成已登记的历史图片，不使用演示图白名单。
        String key = "private/common/sample_legacy.png";
        when(dao.getByFileKey(key)).thenReturn(new FileVO());
        when(storage.download(key)).thenReturn(ResponseDTO.error(UserErrorCode.DATA_NOT_EXIST, "文件不存在"));
        // 使用真实 JSON 写出器和请求审计状态。
        var mapper = new ObjectMapper();
        ReflectionTestUtils.setField(controller,"responseUtil",new ResponseUtil(mapper));
        // 真实下载端点在填充文件头前写出拒绝。
        var state = new AuditRequestState("check","127.0.0.1","",false,"test",null,null,"isolated");
        var response = MockMvcBuilders.standaloneSetup(controller).build()
                .perform(get("/admin/support/file/content/"+key).requestAttr(AuditRequestState.ATTRIBUTE,state))
                .andReturn().getResponse();
        // 失败也必须先执行所有来源权限验证。
        var order = inOrder(partners,customers,items,dao,storage);
        order.verify(partners).checkFileAccess(key);
        order.verify(customers).checkFileAccess(key);
        order.verify(items).checkImageAccess(key);
        order.verify(dao).getByFileKey(key);
        order.verify(storage).download(key);
        // 返回既有 JSON 协议且审计只保留业务码和摘要。
        assertNull(response.getHeader("Content-Disposition"));
        assertTrue(response.getContentType().startsWith("application/json"));
        assertFalse(response.getContentAsString().contains(key));
        assertEquals(30002, mapper.readTree(response.getContentAsByteArray()).get("code").asInt());
        assertEquals(AuditErrorMarker.BUSINESS_REJECTION,state.getErrorType());
        assertFalse(state.getResponseSummary().ok());
        assertEquals(30002,state.getResponseSummary().code());
        assertNull(state.getResponseSummary().dataSummary());
    }

    @Test void productionAndUnlistedFilesStayOnOriginalStorage() {
        when(dao.getByFileKey(anyString())).thenReturn(new FileVO());
        when(storage.download(anyString())).thenReturn(ResponseDTO.userErrorParam("未找到"));
        String other = "private/common/di-plus-demo/7.png";
        assertFalse(service.download(other,"").getOk());
        verify(storage).download(other);
        ReflectionTestUtils.setField(service,"systemEnvironment",new SystemEnvironment(true,"test",SystemEnvironmentEnum.PROD));
        assertFalse(service.download(KEY,"").getOk());
        verify(storage).download(KEY);
    }

    @Test void revokedProductImageAccessBlocksDownloadAndAddressRenewal() {
        doThrow(new BusinessException("无权读取款号图片")).when(items).checkImageAccess(KEY);
        assertThrows(BusinessException.class,()->controller.queryUrl("/"+KEY));
        assertThrows(BusinessException.class,()->controller.download("/"+KEY,new MockHttpServletRequest(),new MockHttpServletResponse()));
        verify(items,times(2)).checkImageAccess(KEY);
        verifyNoInteractions(dao,storage);
    }

    @Test void boundFilesRequireQueryAndAnAuthorizedSourceButUnboundFilesKeepOriginalAccess() {
        var product = mock(ProductItemServiceImpl.class,CALLS_REAL_METHODS);
        var resolver = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        var itemDao = mock(ProductItemDao.class);
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,8L,List.of());
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(self);
        when(fields.canView("productItem","colors")).thenReturn(true);
        ReflectionTestUtils.setField(product,"resolver",resolver);
        ReflectionTestUtils.setField(product,"fields",fields);
        ReflectionTestUtils.setField(product,"baseMapper",itemDao);
        // 通用下载仍要检查按技术组管理的文件来源。
        var technical = mock(ProductItemTechService.class);
        ReflectionTestUtils.setField(product,"itemTech",technical);
        try (var admin = mockStatic(StpAdminUtil.class)) {
            // 主档无原始图片关联时，撤回纸样字段也应拦截文件。
            doThrow(new BusinessException("纸样不可见")).when(technical).checkFileAccess("private/common/paper.pdf");
            assertThrows(BusinessException.class,()->product.checkImageAccess("private/common/paper.pdf"));
            when(itemDao.imageAccess(KEY,self,false,false,false,false)).thenReturn(1);
            assertThrows(BusinessException.class,()->product.checkImageAccess(KEY));
            assertDoesNotThrow(()->product.checkImageAccess("private/common/unbound.png"));
            admin.when(()->StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            when(itemDao.imageAccess(KEY,self,false,true,false,false)).thenReturn(1,2);
            assertThrows(BusinessException.class,()->product.checkImageAccess(KEY));
            assertDoesNotThrow(()->product.checkImageAccess(KEY));
            verify(itemDao,times(2)).imageAccess(KEY,self,false,true,false,false);
            when(fields.canView("productItem","attachments")).thenReturn(true);
            when(itemDao.imageAccess(KEY,self,false,true,false,true)).thenReturn(1);
            assertThrows(BusinessException.class,()->product.checkImageAccess(KEY));
            when(fields.canView("productItem","parts")).thenReturn(true);
            when(itemDao.imageAccess(KEY,self,false,true,true,true)).thenReturn(2);
            assertDoesNotThrow(()->product.checkImageAccess(KEY));
        }
    }

    @Test void rejectsProtectedPathsAndNonCanonicalKeysBeforeStorage() {
        for (String key : List.of("/private/product/tech-archive/1.png","/private/finance/expense/1.png",
                "/private/../1.png","/private/./1.png","/private//1.png","/private\\x.png","/private/a,b","/%2e%2e/file")) {
            assertThrows(BusinessException.class,
                    () -> controller.download(key,new MockHttpServletRequest(),new MockHttpServletResponse()));
        }
        verifyNoInteractions(dao,storage);
    }
}
