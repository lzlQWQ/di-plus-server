package com.diluxue.diplus.boot.module.system.support;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.file.service.impl.FileServiceImpl;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.support.file.controller.admin.FileController;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 通过真实 MVC 路由和文件服务核验演示图，文件记录与存储使用模拟对象。 */
class FileContentRouteTest {
    private static final String KEY = "private/common/di-plus-demo/1.png";
    private final FileController controller = new FileController();
    private final FileServiceImpl service = new FileServiceImpl();
    private final FileDao dao = mock(FileDao.class);
    private final IFileStorageService storage = mock(IFileStorageService.class);
    private final PartnerArchiveService partners = mock(PartnerArchiveService.class);
    private final CustomerArchiveService customers = mock(CustomerArchiveService.class);
    private final ProductItemService items = mock(ProductItemService.class);

    @BeforeEach void prepare() {
        ReflectionTestUtils.setField(service,"baseMapper",dao);
        ReflectionTestUtils.setField(service,"fileStorageService",storage);
        ReflectionTestUtils.setField(service,"systemEnvironment",new SystemEnvironment(false,"test",SystemEnvironmentEnum.DEV));
        ReflectionTestUtils.setField(controller,"fileService",service);
        ReflectionTestUtils.setField(controller,"partnerArchiveService",partners);
        ReflectionTestUtils.setField(controller,"customerArchiveService",customers);
        ReflectionTestUtils.setField(controller,"productItemService",items);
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
        try (var admin = mockStatic(StpAdminUtil.class)) {
            when(itemDao.imageAccess(KEY,self,false,false,false)).thenReturn(1);
            assertThrows(BusinessException.class,()->product.checkImageAccess(KEY));
            assertDoesNotThrow(()->product.checkImageAccess("private/common/unbound.png"));
            admin.when(()->StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            when(itemDao.imageAccess(KEY,self,false,true,false)).thenReturn(1,2);
            assertThrows(BusinessException.class,()->product.checkImageAccess(KEY));
            assertDoesNotThrow(()->product.checkImageAccess(KEY));
            verify(itemDao,times(2)).imageAccess(KEY,self,false,true,false);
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
