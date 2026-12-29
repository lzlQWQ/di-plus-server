package com.diluxue.diplus.boot.module.business.product.imagesearch.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.product.imagesearch.domain.dto.ImageSearchQueryDTO;
import com.diluxue.diplus.boot.module.business.product.imagesearch.domain.vo.ImageSearchVO;
import com.diluxue.diplus.boot.module.business.product.imagesearch.service.ImageSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 按源档案受控提供本地以图检索所需资料。
 *
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "以图检索")
@RequestMapping("/admin/product/image-search")
public class ImageSearchController {
    private final ImageSearchService service;

    /** 读取当前人在指定图库的下一批有效档案关联。 */
    @GetMapping("/candidates")
    @SaCheckPermission(value = {"product:imageSearch:query", "support:file:query"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @Operation(summary = "读取以图检索候选", description = "source 为 style、color、paper、pattern、fabric 或 accessory。首批不传 afterId，按 nextId 续查直至为空。")
    public ResponseDTO<ImageSearchVO> queryCandidates(@Valid @ModelAttribute ImageSearchQueryDTO query) {
        return ResponseDTO.ok(service.queryCandidates(query));
    }

    /** 复核图库、原单、当前绑定和文件归属后才输出字节，不生成签名地址。 */
    @GetMapping("/{source}/{id}/{fileId}/content")
    @SaCheckPermission(value = {"product:imageSearch:query", "support:file:query"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @Operation(summary = "读取检索候选图片", description = "按候选图库、原档案和图片主键复核授权，返回图片二进制。")
    public void queryContent(@PathVariable @Pattern(regexp = ImageSearchQueryDTO.SOURCES) String source,
                             @PathVariable @Positive Long id, @PathVariable @Positive Long fileId,
                             HttpServletResponse response) throws IOException {
        byte[] content = service.queryContent(source, id, fileId);
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentType("application/octet-stream");
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }
}
