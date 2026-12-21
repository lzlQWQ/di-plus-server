package com.diluxue.diplus.boot.module.system.support;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.file.service.impl.FileServiceImpl;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件上传与上传人归属回归测试。
 *
 * @author lzl
 */
class FileUploadAssociationTest {

    @Test
    void uploadSavesTrustedUploaderMetadata() {
        MockMultipartFile file = new MockMultipartFile("file", "demo.png", "image/png", new byte[]{1, 2, 3});
        RequestUser user = mock(RequestUser.class);
        when(user.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);
        when(user.getUserId()).thenReturn(42L);
        when(user.getUserName()).thenReturn("系统管理员");

        IFileStorageService storage = mock(IFileStorageService.class);
        SecurityFileService security = mock(SecurityFileService.class);
        FileDao dao = mock(FileDao.class);

        FileUploadVO stored = new FileUploadVO();
        stored.setFileKey("public/common/demo.png");
        stored.setFileUrl("https://cdn.example.com/public/common/demo.png");
        stored.setFileType("png");
        stored.setFileSize(3L);
        when(security.checkFile(file)).thenReturn(ResponseDTO.ok());
        when(storage.upload(file, FileFolderTypeEnum.COMMON.getFolder())).thenReturn(ResponseDTO.ok(stored));

        FileServiceImpl service = new FileServiceImpl();
        ReflectionTestUtils.setField(service, "fileStorageService", storage);
        ReflectionTestUtils.setField(service, "securityFileService", security);
        ReflectionTestUtils.setField(service, "baseMapper", dao);

        FileUploadDTO uploadDTO = new FileUploadDTO();
        uploadDTO.setFile(file);
        uploadDTO.setFolder(FileFolderTypeEnum.COMMON.getValue());
        ResponseDTO<FileUploadVO> response = service.upload(uploadDTO, user);

        assertTrue(response.getOk());
        ArgumentCaptor<FileEntity> captor = ArgumentCaptor.forClass(FileEntity.class);
        verify(dao).insert(captor.capture());
        assertEquals(FileFolderTypeEnum.COMMON.getValue(), captor.getValue().getFolderType());
        assertEquals("系统管理员", captor.getValue().getCreatorName());
    }

    @Test
    void uploadRejectsUnknownFolder() {
        MockMultipartFile file = new MockMultipartFile("file", "demo.png", "image/png", new byte[]{1});
        RequestUser user = mock(RequestUser.class);
        FileServiceImpl service = new FileServiceImpl();
        FileUploadDTO uploadDTO = new FileUploadDTO();
        uploadDTO.setFile(file);
        uploadDTO.setFolder(999);
        assertFalse(service.upload(uploadDTO, user).getOk());
    }
}
