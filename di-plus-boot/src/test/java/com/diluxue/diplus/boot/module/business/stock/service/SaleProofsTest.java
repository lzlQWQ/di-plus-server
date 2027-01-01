package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 原单凭图的旧客户端、多图、审核和低敏投影。所有存储、会话及文件服务均在本地替换。 */
class SaleProofsTest {
    private final FileService files = mock(FileService.class);
    private final SecurityFileService security = mock(SecurityFileService.class);
    private final SaleProofs service = new SaleProofs(files, security);

    private static StockDocument document(Long first, String extras) {
        var row = new StockDocument();
        row.id = 90L;
        row.kind = "sale";
        row.status = "DRAFT";
        row.version = 4;
        row.receiptImage = first;
        row.receiptImageExtras = extras;
        return row;
    }

    /** 使用不可实际访问的预览占位和模拟字节。校验是否走过同一文件及图片核对接口。 */
    private FileVO image(long id, long owner) {
        var row = new FileVO();
        row.setId(id);
        row.setCreateBy(owner);
        row.setFolderType(1);
        row.setFileType("png");
        row.setFileSize(3);
        row.setFileKey("private/common/sample-" + id + ".png");
        row.setFileUrl("/demo-inert/proof-" + id + ".png");
        var file = new FileDownloadVO();
        file.setData(new byte[]{1, 2, 3});
        when(files.download(row.getFileKey(), null)).thenReturn(ResponseDTO.ok(file));
        when(security.checkImage(any(MultipartFile.class), eq("出库凭图"))).thenReturn(ResponseDTO.ok());
        return row;
    }

    @Test
    void orderedKeysAreStrictAndLossless() {
        var max = LongStream.range(1, 11).mapToObj(String::valueOf).toList();
        assertEquals(10, SaleProofs.parse(max).size());
        assertEquals(List.of(9007199254740999L, 7L), SaleProofs.parse(List.of("9007199254740999", "7")));
        assertEquals(List.of(12L), SaleProofs.original(document(12L, null)));
        assertEquals(List.of(), SaleProofs.original(document(null, null)));
        assertThrows(BusinessException.class, () -> SaleProofs.original(document(null, "12")));
        assertThrows(BusinessException.class, () -> SaleProofs.original(document(12L, "12,13")));
        assertThrows(BusinessException.class, () -> SaleProofs.original(document(12L, "13,")));
        assertThrows(BusinessException.class, () -> SaleProofs.parse(LongStream.range(1, 12).mapToObj(String::valueOf).toList()));
        for (var invalid : List.of("", "0", "01", "-2", "3 ", "1.5", "键", "9223372036854775808")) {
            assertThrows(BusinessException.class, () -> SaleProofs.parse(List.of(invalid)));
        }
    }

    @Test
    void fullArrayDiffersFromLegacyAndMissing() throws Exception {
        var mapper = new ObjectMapper();
        var type = StockUpdateDTO.class;
        assertNull(mapper.readValue("{}", type).getReceiptImages());
        assertEquals(List.of(), mapper.readValue("{\"receiptImages\":[]}", type).getReceiptImages());
        var request = mapper.readValue("{\"receiptImages\":[\"12\",\"13\"]}", type);
        assertEquals(List.of("12", "13"), request.getReceiptImages());
        assertFalse(request.getValues().containsKey("receiptImages"));
        assertThrows(JsonProcessingException.class, () -> mapper.readValue("{\"receiptImages\":null}", type));
        assertThrows(JsonProcessingException.class, () -> mapper.readValue("{\"receiptImages\":[null]}", type));
    }

    @Test
    void legacyEchoPreservesExtrasAndExplicitRemovalDoesNotDeleteStoredObjects() {
        var before = document(12L, "13,14");
        var draft = document(12L, "13,14");
        service.replace(before, draft, null);
        assertEquals(List.of(12L, 13L, 14L), SaleProofs.original(draft));
        assertThrows(BusinessException.class, () -> service.replace(before, document(null, "13,14"), null));
        assertThrows(BusinessException.class, () -> service.replace(before, document(19L, "13,14"), null));
        draft.receiptOriginId = 700L;
        assertThrows(BusinessException.class, () -> service.replace(before, draft, List.of()));
        draft.receiptOriginId = null;
        service.replace(before, draft, List.of());
        assertNull(draft.receiptImage);
        assertNull(draft.receiptImageExtras);
        verifyNoInteractions(files, security);
    }

    @Test
    void newBindingsNeedUploadAndOwnershipButRetainedImagesMayMove() {
        try (var session = mockStatic(RequestUtil.class);
             var rights = mockStatic(StockService.class, CALLS_REAL_METHODS)) {
            session.when(RequestUtil::getRequestUserId).thenReturn(66L);
            var before = document(12L, null);
            var draft = document(12L, null);
            var input = List.of("13", "12");
            assertThrows(BusinessException.class, () -> service.replace(before, draft, input));
            rights.when(() -> StockService.granted("support:file:upload")).thenReturn(true);
            var first = image(12, 17);
            var second = image(13, 77);
            when(files.getFileListByIds(List.of(13L, 12L))).thenReturn(List.of(first, second));
            assertThrows(BusinessException.class, () -> service.replace(before, draft, input));
            assertNull(draft.receiptImageExtras);
            second.setCreateBy(66L);
            service.replace(before, draft, input);
            assertEquals(13L, draft.receiptImage);
            assertEquals("12", draft.receiptImageExtras);
            // 保留原图即使上传者不同，也不要求重新上传。
            rights.when(() -> StockService.granted("support:file:upload")).thenReturn(false);
            when(files.getFileListByIds(List.of(12L))).thenReturn(List.of(first));
            var edited = document(13L, "12");
            service.replace(draft, edited, List.of("12"));
            assertEquals(12L, edited.receiptImage);
            assertNull(edited.receiptImageExtras);
        }
    }

    @Test
    void openUserCannotBorrowFileAdministratorBindingRights() {
        try (var session = mockStatic(RequestUtil.class);
             var rights = mockStatic(StockService.class, CALLS_REAL_METHODS)) {
            session.when(RequestUtil::getRequestUserId).thenReturn(66L);
            session.when(RequestUtil::getOpenAccount).thenReturn(40L);
            rights.when(() -> StockService.granted("support:file:upload")).thenReturn(true);
            rights.when(() -> StockService.granted("support:file:query")).thenReturn(true);
            var other = image(17, 14);
            when(files.getFileListByIds(List.of(17L))).thenReturn(List.of(other));
            var draft = document(null, null);
            assertThrows(BusinessException.class, () -> service.replace(null, draft, List.of("17")));
            other.setCreateBy(66L);
            other.setBusinessId(91L);
            assertThrows(BusinessException.class, () -> service.replace(null, draft, List.of("17")));
            other.setBusinessId(90L);
            service.replace(null, draft, List.of("17"));
            assertEquals(17L, draft.receiptImage);
        }
    }

    @Test
    void approvalRejectsHiddenFilesMissingObjectsAndInvalidBytes() {
        var doc = document(12L, "13");
        try (var session = mockStatic(RequestUtil.class);
             var rights = mockStatic(StockService.class, CALLS_REAL_METHODS)) {
            session.when(RequestUtil::getRequestUserId).thenReturn(66L);
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
            rights.when(() -> StockService.granted("stock:sale:proofApprove")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.approve(doc, false));
            verifyNoInteractions(files);
            var first = image(12, 17);
            var extra = image(13, 25);
            var ids = List.of(12L, 13L);
            when(files.getFileListByIds(ids)).thenReturn(List.of(first));
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
            when(files.getFileListByIds(ids)).thenReturn(List.of(extra, first));
            extra.setFolderType(14);
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
            extra.setFolderType(1);
            extra.setFileType("pdf");
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
            extra.setFileType("png");
            service.approve(doc, true);
            verify(security, times(2)).checkImage(any(MultipartFile.class), eq("出库凭图"));
            when(files.download(extra.getFileKey(), null)).thenReturn(ResponseDTO.userErrorParam("对象不可用"));
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
            when(security.checkImage(any(MultipartFile.class), eq("出库凭图"))).thenReturn(ResponseDTO.userErrorParam("无法解析"));
            assertThrows(BusinessException.class, () -> service.approve(doc, true));
        }
    }

    @Test
    void onlyAuthorizedDetailsCarryOrderedIdsAndInternalPreviews() {
        var doc = document(13L, "12");
        var result = new LinkedHashMap<String, Object>();
        service.detail(doc, result, true);
        assertTrue(result.isEmpty());
        verifyNoInteractions(files);
        var first = image(13, 77);
        var second = image(12, 88);
        when(files.getFileListByIds(List.of(13L, 12L))).thenReturn(List.of(second, first));
        when(files.getFileListByIds(List.of(13L))).thenReturn(List.of(first));
        result.put("receiptImage", "13");
        service.detail(doc, result, true);
        assertEquals(List.of("13", "12"), result.get("receiptImages"));
        assertEquals(first.getFileUrl(), result.get("receiptPreview"));
        assertEquals(Map.of("13", first.getFileUrl(), "12", second.getFileUrl()), result.get("receiptPreviews"));
        var open = new LinkedHashMap<String, Object>();
        open.put("receiptImage", "13");
        service.detail(doc, open, false);
        assertFalse(open.containsKey("receiptPreviews"));
        assertFalse(open.toString().contains(second.getFileUrl()));
        assertFalse(result.toString().contains("private/common"));
        second.setCreateBy(null);
        result.clear();
        result.put("receiptImage", "13");
        service.detail(doc, result, true);
        assertEquals(Map.of("13", first.getFileUrl()), result.get("receiptPreviews"));
    }
}
