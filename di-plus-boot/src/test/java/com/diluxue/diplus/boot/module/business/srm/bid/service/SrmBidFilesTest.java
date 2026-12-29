package com.diluxue.diplus.boot.module.business.srm.bid.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证询价附件的来源、执行人、应用隔离和旧版管理端兼容。
 * @author DiPlus
 * @since 2026/12/30
 */
class SrmBidFilesTest {
    private final FileService files = mock(FileService.class);
    private final IFileStorageService storage = mock(IFileStorageService.class);
    private final SrmBidFiles documents = new SrmBidFiles(files, storage, new SecurityFileService());

    /** 固定应用和代办人，管理员身份也必须受文件归属约束。 */
    @BeforeEach
    void authorize() {
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setOpenAccount(11L);
    }

    /** 结束用例 -> 清理网关模拟身份。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 构造原始文件投影 -> 包含禁止对外返回的元数据。 */
    private FileVO file(String source, String suffix) {
        var row = new FileVO();
        row.setId(31L);
        row.setCreateBy(7L);
        row.setCreatorName("代办人");
        row.setFileType(suffix);
        row.setFileName("附件." + suffix);
        row.setFolderType(FileFolderTypeEnum.SRM_BID.getValue());
        row.setFileKey(FileFolderTypeEnum.SRM_BID.getFolder() + source + "/object_001." + suffix);
        row.setFileUrl("not-for-response");
        when(files.getFileListByIds(List.of(31L))).thenReturn(List.of(row));
        return row;
    }

    /** 图稿只能用于原样单和分类 -> 不得换成凭证或其他来源。 */
    @Test
    void artworkRequiresSamePurposeSampleAndCategory() {
        var row = file("a-11-21-22", "png");
        assertTrue(FileFolderTypeEnum.isProtectedKey("/" + row.getFileKey().replace('/', '\\')));
        SrmBidFiles.validate(row, false, "21-22");
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, false, "21-23"));
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, false, "20-22"));
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "21"));
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(file("a-11-21-22", "pdf"), false, "21-22"));
    }

    /** 临时凭证仅本应用本人可用，已绑定的凭证不允许重绑或回收。 */
    @Test
    void assignmentApplicationAndActorAreIndependent() {
        var row = file("p-11-42", "pdf");
        SrmBidFiles.validate(row, true, "42");
        assertSame(row, documents.temporary(31L));
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "43"));
        RequestUtil.setOpenAccount(12L);
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "42"));
        assertThrows(BusinessException.class, () -> documents.temporary(31L));
        RequestUtil.setOpenAccount(11L);
        row.setCreateBy(9L);
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "42"));
        row.setCreateBy(7L);
        row.setBusinessId(55L);
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "42"));
        assertThrows(BusinessException.class, () -> documents.temporary(31L));
    }

    /** 报价详情仅投影必要元数据 -> 跨单行、跨应用不可见，管理端原单仍可预览。 */
    @Test
    void previewHidesStorageAndRejectsMismatchedRows() {
        var row = file("p-11-42", "jpg");
        row.setBusinessId(55L);
        var result = SrmBidFiles.preview(row, true, "42", 55L);
        assertEquals(31L, result.getId());
        assertEquals("附件.jpg", result.getFileName());
        assertNull(result.getBusinessId());
        assertNull(result.getFileKey());
        assertNull(result.getFileUrl());
        assertNull(result.getCreateBy());
        assertNull(result.getCreatorName());
        assertNull(SrmBidFiles.preview(row, true, "42", 56L));
        assertNull(SrmBidFiles.preview(row, true, "43", 55L));
        RequestUtil.setOpenAccount(13L);
        assertNull(SrmBidFiles.preview(row, true, "42", 55L));
        RequestUtil.setOpenAccount(null);
        assertNotNull(SrmBidFiles.preview(row, true, "42", 55L));
        // 开放入口就算丢失账号上下文也不得作为管理端读取。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertNull(SrmBidFiles.preview(row, true, "42", 55L));
    }

    /** 不给开放平台通用附件直读和重绑权 -> 原有管理端附件沿用原预览地址。 */
    @Test
    void legacyFileIsNeverAvailableToAnApplication() {
        var row = file("p-11-42", "png");
        row.setFolderType(FileFolderTypeEnum.COMMON.getValue());
        row.setFileKey("private/common/object.png");
        assertNull(SrmBidFiles.preview(row, true, "42", 55L));
        assertThrows(BusinessException.class, () -> SrmBidFiles.validate(row, true, "42"));
        assertThrows(BusinessException.class, () -> documents.temporary(31L));
        RequestUtil.setOpenAccount(null);
        assertEquals(row.getFileUrl(), SrmBidFiles.preview(row, true, "42", 55L).getFileUrl());
    }

    /** 伪造图片、错误 MIME 与路径文件名在持久化前拒绝。 */
    @Test
    void invalidPayloadNeverReachesStorage() {
        var invalid = new MockMultipartFile("file", "图稿.png", "image/png", new byte[]{1, 2, 3});
        var wrongMime = new MockMultipartFile("file", "凭证.pdf", "image/png", new byte[]{1});
        var path = new MockMultipartFile("file", "../图稿.png", "image/png", new byte[]{1});
        assertThrows(BusinessException.class, () -> documents.upload(invalid, false, "21-22"));
        assertThrows(BusinessException.class, () -> documents.upload(wrongMime, true, "42"));
        assertThrows(BusinessException.class, () -> documents.upload(path, false, "21-22"));
        verifyNoInteractions(files, storage);
    }

    /** 下载前复核归属 -> 正确响应按 MIME 返回原始内容，不签发链接。 */
    @Test
    void downloadResolvesOnlyTheBoundVersion() throws IOException {
        var row = file("p-11-42", "pdf");
        row.setBusinessId(55L);
        var response = new MockHttpServletResponse();
        assertThrows(BusinessException.class, () -> documents.download(31L, 54L, true, response));
        RequestUtil.setOpenAccount(12L);
        assertThrows(BusinessException.class, () -> documents.download(31L, 55L, true, response));
        verifyNoInteractions(storage);
        RequestUtil.setOpenAccount(11L);
        var content = new byte[]{1, 2, 3};
        when(storage.openStream(row.getFileKey())).thenReturn(new ByteArrayInputStream(content));
        documents.download(31L, 55L, true, response);
        assertEquals("application/pdf", response.getContentType());
        assertEquals("private, no-store", response.getHeader("Cache-Control"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertArrayEquals(content, response.getContentAsByteArray());
    }
}
