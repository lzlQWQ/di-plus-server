package com.diluxue.diplus.base.module.support.file.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.impl.FileServiceImpl;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证产品技术档案受保护私有文件的隔离目录存储、流式读取、回滚删除与通用入口多键拦截契约。
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProtectedFileStorageTest {

    /** 临时测试根目录，用于隔离验证普通上传目录与同级受保护目录。 */
    @TempDir
    Path tempDir;

    /** 本地上传映射根目录（模拟 /upload/** 暴露路径）。 */
    private Path uploadRoot;

    /** 被测本地存储服务实例。 */
    private FileStorageLocalServiceImpl localStorage;

    /**
     * 初始化隔离的本地存储目录与本地存储服务。
     *
     * <p>执行流程：步骤一 -> 在临时目录下准备 upload 根目录 ->
     * 步骤二 -> 构造 FileStorageLocalServiceImpl 并初始化访问前缀。</p>
     *
     * @throws IOException 创建临时上传目录失败时抛出
     */
    @BeforeEach
    void setUp() throws IOException {
        // 创建模拟对外静态映射的 upload 根目录
        uploadRoot = tempDir.resolve("upload");
        Files.createDirectories(uploadRoot);
        // 使用固定测试前缀初始化本地存储服务
        ServerProperties serverProperties = new ServerProperties();
        serverProperties.setPort(18080);
        localStorage = new FileStorageLocalServiceImpl(uploadRoot.toString(), "http://localhost:18080/upload/", serverProperties);
        localStorage.initUrlPrefix();
    }

    /** 上传询价凭证 -> 静态根目录和通用入口均不可读 -> 业务授权后可流式返回。 */
    @Test
    void bidAttachmentsAreOutsideThePublicResourceRoot() throws IOException {
        var content = new byte[]{3, 4, 5};
        var file = new MockMultipartFile("file", "proof.pdf", "application/pdf", content);
        var uploaded = localStorage.upload(file, FileFolderTypeEnum.SRM_BID.getFolder() + "p-41-42/").getData();
        assertNull(uploaded.getFileUrl());
        assertFalse(Files.exists(uploadRoot.resolve(uploaded.getFileKey())));
        assertFalse(localStorage.getFileUrl(uploaded.getFileKey()).getOk());
        assertFalse(localStorage.download(uploaded.getFileKey()).getOk());
        try (var stream = localStorage.openStream(uploaded.getFileKey())) {
            assertArrayEquals(content, stream.readAllBytes());
        }
    }

    /** 上传独立图册测试对象 -> 静态根目录和通用入口均不可读 -> 业务授权后可流式返回。 */
    @Test
    void galleryPicturesAreOutsideThePublicResourceRoot() throws IOException {
        var content = new byte[]{3, 4, 5};
        var file = new MockMultipartFile("file", "swatch.png", "image/png", content);
        var uploaded = localStorage.upload(file, FileFolderTypeEnum.MATERIAL_GALLERY.getFolder() + "g-0-0/").getData();
        assertNull(uploaded.getFileUrl());
        assertFalse(Files.exists(uploadRoot.resolve(uploaded.getFileKey())));
        assertFalse(localStorage.getFileUrl(uploaded.getFileKey()).getOk());
        assertFalse(localStorage.download(uploaded.getFileKey()).getOk());
        try (var stream = localStorage.openStream(uploaded.getFileKey())) {
            assertArrayEquals(content, stream.readAllBytes());
        }
    }

    /** 执行流程：在空临时目录下载不存在的历史对象 -> 核验仅返回缺失提示。 */
    @Test
    void missingLocalObjectIsRejectedWithoutSubstituteContent() {
        // 已选本地存储时，普通目录缺件与云端同样拒绝。
        var response = localStorage.download("private/common/sample_legacy.png");
        assertFalse(response.getOk());
        assertEquals(UserErrorCode.DATA_NOT_EXIST.getCode(), response.getCode());
        assertNull(response.getData());
    }

    /** 执行流程：模拟授权后的隔离附件缺失 -> 确认拒绝且不输出存储路径。 */
    @Test
    void missingLocalStreamReturnsBusinessError() {
        // 受保护目录只允许已授权的内容流入口。
        var missing = assertThrows(BusinessException.class, () -> localStorage.openStream("private/product/tech-archive/sample.jpg"));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, missing.getErrorCode());
        assertEquals("文件不存在", missing.getMessage());
    }

    /** 执行流程：无末尾斜杠的上传根目录和相邻目录各存一件 -> 只允许准确命中根目录内文件。 */
    @Test
    void localDownloadUsesSameRootAsUpload() throws IOException {
        // 相邻目录有同名文件时也不得拼接成错误路径读取它。
        String key = "private/common/sample_legacy.jpg";
        // 在测试临时目录内创建独立样本。
        Path actual = uploadRoot.resolve(key);
        Path other = tempDir.resolve("uploadprivate/common/sample_legacy.jpg");
        Files.createDirectories(actual.getParent());
        Files.createDirectories(other.getParent());
        Files.write(other, new byte[]{0});
        // 正确位置尚无文件时应拒绝读取。
        assertFalse(localStorage.download(key).getOk());
        assertFalse(localStorage.download("../uploadprivate/common/sample_legacy.jpg").getOk());
        // 正确位置有文件时只返回该文件的字节和元信息。
        byte[] payload = {1, 2};
        Files.write(actual, payload);
        var response = localStorage.download(key);
        assertTrue(response.getOk());
        assertArrayEquals(payload, response.getData().getData());
        assertEquals("jpg", response.getData().getMetadata().getFileFormat());
    }

    /**
     * 验证受保护目录枚举与各业务子目录前缀判定准确识别合法键并抵抗斜杠变形。
     *
     * <p>执行流程：步骤一 -> 校验 craft、size-part、item-route 三个子目录前缀与受保护总判定 ->
     * 步骤二 -> 校验普通私有目录与跨子目录键不被误判。</p>
     */
    @Test
    void identifiesProtectedProductTechArchiveKeysAndSubfolders() {
        String craftKey = "private/product/tech-archive/craft/a.png";
        String sizePartKey = "/private/product/tech-archive/size-part/b.png";
        String routeKey = "private\\product\\tech-archive\\item-route\\c.pdf";
        String commonKey = "private/common/normal.png";

        // 三个受保护子目录均命中 isProtectedKey 与各自子目录判定
        assertTrue(FileFolderTypeEnum.isProtectedKey(craftKey));
        assertTrue(FileFolderTypeEnum.isProductTechArchiveKey(craftKey));
        assertTrue(FileFolderTypeEnum.isProductCraftKey(craftKey));
        assertFalse(FileFolderTypeEnum.isProductSizePartKey(craftKey));

        assertTrue(FileFolderTypeEnum.isProtectedKey(sizePartKey));
        assertTrue(FileFolderTypeEnum.isProductSizePartKey(sizePartKey));
        assertFalse(FileFolderTypeEnum.isProductItemRouteKey(sizePartKey));

        assertTrue(FileFolderTypeEnum.isProtectedKey(routeKey));
        assertTrue(FileFolderTypeEnum.isProductItemRouteKey(routeKey));
        assertFalse(FileFolderTypeEnum.isProductCraftKey(routeKey));

        // 普通目录不命中受保护判定
        assertFalse(FileFolderTypeEnum.isProtectedKey(commonKey));
        assertFalse(FileFolderTypeEnum.isProductTechArchiveKey(commonKey));
    }

    /**
     * 验证本地存储将产品技术档案写入静态映射外的同级隔离目录，不返回直链且支持 openStream 与 delete。
     *
     * <p>执行流程：步骤一 -> 上传产品技术档案文件 ->
     * 步骤二 -> 验证响应 fileUrl 为 null、物理文件位于 -product-tech-private 同级目录而非 upload 目录 ->
     * 步骤三 -> 验证 getFileUrl 与 download 均拒绝，openStream 可完整读出字节，delete 可删除隔离文件。</p>
     *
     * @throws IOException 流读取失败时抛出
     */
    @Test
    void storesProtectedFileOutsideUploadRootStreamsContentAndDeletesSafely() throws IOException {
        byte[] content = "工艺说明受控图片字节内容".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile multipartFile = new MockMultipartFile("file", "craft.png", "image/png", content);
        String craftDir = FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.getFolder()
                + FileFolderTypeEnum.PRODUCT_TECH_SUBFOLDER_CRAFT + "/";

        // 1. 上传至产品技术档案目录，响应不签发任何静态直读 URL
        ResponseDTO<FileUploadVO> uploadResult = localStorage.upload(multipartFile, craftDir);
        assertTrue(uploadResult.getOk());
        FileUploadVO uploaded = uploadResult.getData();
        assertNotNull(uploaded);
        assertNull(uploaded.getFileUrl());
        assertTrue(FileFolderTypeEnum.isProductCraftKey(uploaded.getFileKey()));

        // 2. 物理文件必须落入静态映射 /upload/** 之外的同级隔离目录
        Path isolatedRoot = uploadRoot.resolveSibling(uploadRoot.getFileName() + "-product-tech-private");
        Path isolatedFile = isolatedRoot.resolve(uploaded.getFileKey()).normalize();
        Path exposedFile = uploadRoot.resolve(uploaded.getFileKey()).normalize();
        assertTrue(Files.exists(isolatedFile));
        assertFalse(Files.exists(exposedFile));

        // 3. 通用 getFileUrl 与 download 均拒绝受保护键
        assertFalse(localStorage.getFileUrl(uploaded.getFileKey()).getOk());
        assertFalse(localStorage.download(uploaded.getFileKey()).getOk());

        // 4. 业务鉴权后通过 openStream 可读取隔离目录中的真实字节
        try (InputStream stream = localStorage.openStream(uploaded.getFileKey())) {
            assertArrayEquals(content, stream.readAllBytes());
        }
        // 路径穿越尝试必须被 openStream 拒绝
        assertThrows(IOException.class, () -> localStorage.openStream("private/product/tech-archive/../../../etc/passwd"));

        // 5. delete 正确解析隔离目录并清理物理文件（供上传入库失败回滚使用）
        ResponseDTO<String> deleteResult = localStorage.delete(uploaded.getFileKey());
        assertTrue(deleteResult.getOk());
        assertFalse(Files.exists(isolatedFile));
    }

    /**
     * 验证 FileServiceImpl 拦截逗号拼接多键受保护访问，且上传与批量元数据查询绝不泄漏直链 URL。
     *
     * <p>执行流程：步骤一 -> 组装带真实本地存储与模拟 DAO 的 FileServiceImpl ->
     * 步骤二 -> 验证 upload 受保护文件返回 fileUrl=null ->
     * 步骤三 -> 验证 getUrl 遇到普通键与受保护键逗号拼接时整批拒绝且不触发普通键签名 ->
     * 步骤四 -> 验证 getFileList 与 getFileListByIds 对受保护文件不签发 fileUrl，普通文件仍正常返回。</p>
     */
    @Test
    void blocksCommaConcatenatedProtectedKeysAndSuppressesDirectUrlsInFileService() {
        FileDao fileDao = mock(FileDao.class);
        SecurityFileService securityFileService = mock(SecurityFileService.class);
        IFileStorageService storageSpy = mock(IFileStorageService.class);
        when(securityFileService.checkFile(any())).thenReturn(ResponseDTO.ok());

        // 初始化 FileEntity 的 MyBatis-Plus Lambda 元数据缓存，确保脱库单测可正常执行 lambdaQuery
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), FileEntity.class);
        FileServiceImpl fileService = new FileServiceImpl();
        // 与生产入口相同，在签名和返回任何元数据前查询当前不可见的款号来源。
        var productFiles = mock(FileService.ProductFiles.class);
        ReflectionTestUtils.setField(fileService, "productFiles", productFiles);
        ReflectionTestUtils.setField(fileService, "baseMapper", fileDao);
        ReflectionTestUtils.setField(fileService, "entityClass", FileEntity.class);
        ReflectionTestUtils.setField(fileService, "mapperClass", FileDao.class);
        ReflectionTestUtils.setField(fileService, "fileStorageService", storageSpy);
        ReflectionTestUtils.setField(fileService, "securityFileService", securityFileService);

        String commonKey = "private/common/normal.png";
        String protectedKey = "private/product/tech-archive/item-route/route1.png";

        // 1. 即使底层存储错误返回了 URL，FileServiceImpl.upload 仍对受保护键强制清空 fileUrl
        FileUploadVO rawUpload = new FileUploadVO();
        rawUpload.setFileKey(protectedKey);
        rawUpload.setFileUrl("http://should-not-leak.example.com/route1.png");
        rawUpload.setFileName("route1.png");
        rawUpload.setFileType("png");
        rawUpload.setFileSize(12L);
        when(storageSpy.upload(any(), any())).thenReturn(ResponseDTO.ok(rawUpload));

        FileUploadDTO uploadDTO = new FileUploadDTO();
        uploadDTO.setFolder(FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.getValue());
        uploadDTO.setSubFolder(FileFolderTypeEnum.PRODUCT_TECH_SUBFOLDER_ITEM_ROUTE);
        uploadDTO.setFile(new MockMultipartFile("file", "route1.png", "image/png", "img".getBytes(StandardCharsets.UTF_8)));
        // 构造模拟管理端登录用户作为受保护文件上传人
        RequestUser requestUser = mock(RequestUser.class);
        when(requestUser.getUserId()).thenReturn(1001L);
        when(requestUser.getUserName()).thenReturn("测试员");
        when(requestUser.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);

        ResponseDTO<FileUploadVO> uploadResp = fileService.upload(uploadDTO, requestUser);
        assertTrue(uploadResp.getOk());
        assertNull(uploadResp.getData().getFileUrl());

        // 2. getUrl 遇到逗号拼接普通键 + 受保护键时必须前置拦截，且不触发普通键签名调用
        ResponseDTO<String> concatResp = fileService.getUrl(commonKey + ", " + protectedKey);
        assertFalse(concatResp.getOk());
        verify(storageSpy, never()).getFileUrl(commonKey);
        verify(storageSpy, never()).getFileUrl(protectedKey);

        // 3. download 直接拒绝受保护键
        assertFalse(fileService.download(protectedKey, "JUnit").getOk());
        verify(storageSpy, never()).download(protectedKey);

        // 4. getFileList 对普通文件签发 URL、对受保护文件置空 fileUrl 且不调 storage.getFileUrl
        FileVO commonVo = new FileVO();
        commonVo.setId(1L);
        commonVo.setFileKey(commonKey);
        FileVO protectedVo = new FileVO();
        protectedVo.setId(2L);
        protectedVo.setFileKey(protectedKey);
        when(fileDao.selectByFileKeyList(Set.of(commonKey, protectedKey))).thenReturn(List.of(commonVo, protectedVo));
        when(storageSpy.getFileUrl(commonKey)).thenReturn(ResponseDTO.ok("http://localhost/upload/" + commonKey));

        List<FileVO> keyListResult = fileService.getFileList(List.of(commonKey, protectedKey));
        assertEquals(2, keyListResult.size());
        assertEquals("http://localhost/upload/" + commonKey, keyListResult.get(0).getFileUrl());
        assertNull(keyListResult.get(1).getFileUrl());
        verify(storageSpy, never()).getFileUrl(protectedKey);

        // 5. getFileListByIds 对受保护文件同样绝不签发 fileUrl
        FileEntity commonEntity = new FileEntity();
        commonEntity.setId(1L);
        commonEntity.setFileKey(commonKey);
        commonEntity.setFileSize(10L);
        FileEntity protectedEntity = new FileEntity();
        protectedEntity.setId(2L);
        protectedEntity.setFileKey(protectedKey);
        protectedEntity.setFileSize(20L);
        when(fileDao.selectList(any())).thenReturn(List.of(commonEntity, protectedEntity));

        List<FileVO> idListResult = fileService.getFileListByIds(List.of(1L, 2L));
        assertEquals(2, idListResult.size());
        assertEquals("http://localhost/upload/" + commonKey, idListResult.get(0).getFileUrl());
        assertNull(idListResult.get(1).getFileUrl());
        verify(storageSpy, never()).getFileUrl(protectedKey);

        // 6. 原普通文件挂在不可见款号后，按文件主键猜测也不能继续读取其名称与访问地址。
        when(productFiles.blockedFileKeys(Set.of(commonKey, protectedKey))).thenReturn(Set.of(commonKey));
        var filtered = fileService.getFileListByIds(List.of(1L, 2L, 1L));
        assertEquals(List.of(2L), filtered.stream().map(FileVO::getId).toList());
        assertNull(filtered.getFirst().getFileUrl());
    }
}
