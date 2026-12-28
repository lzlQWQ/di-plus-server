package com.diluxue.diplus.boot.module.business.notice.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 领料通知单明细动态列维护。按路径枚举在业务服务内校验对应单据的权限，预览不改变原单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/notice/{kind}/{id}/row-fields")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "领料通知")
@OperateLog(recordResponseData = false)
public class NoticeRowController {
    private final NoticeService service;
    private final PageWorkbook workbook;

    /**
     * 执行流程：核对单据和明细可见范围 -> 校验导出权限和可见动态列 -> 写入固定行键、版本和授权单元格。
     * @param kind 单据类型
     * @param id 已保存单据主键
     * @param section 已登记的明细组
     * @param response 接收工作簿的下载响应
     * @throws IOException 写入下载流失败
     */
    @GetMapping("/export")
    @SaCheckPermission(value = {"notice:fabric:export", "notice:accessory:export"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "导出领料通知单明细动态列")
    public void exportRowFields(@PathVariable NoticeKind kind, @PathVariable Long id,
                                @RequestParam String section, HttpServletResponse response) throws IOException {
        // 原始实体只在服务端提供已验证的行身份与版本，不直接序列化。
        var document = service.workbook(kind, id, false);
        // 由通用工作簿筛选授权动态列，禁止输出原始业务字段。
        workbook.exportRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), response);
    }

    /**
     * 执行流程：核对修改范围和状态 -> 复核页面版本、单据版本和稳定行键 -> 返回可编辑列的草稿补丁。
     * @param kind 单据类型
     * @param id 已保存单据主键
     * @param section 已登记的明细组
     * @param file 该单导出的工作簿
     * @return 明细主键、动态字段键和值的映射，任一越权或版本不符拒绝整批
     */
    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @Operation(summary = "预览领料通知单明细动态列，随原单保存生效")
    @SaCheckPermission(value = {"notice:fabric:import", "notice:accessory:import"}, mode = SaMode.OR, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable NoticeKind kind, @PathVariable Long id, @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        // 不允许用本人关联带来的只读范围导入明细。
        var document = service.workbook(kind, id, true);
        // 导入仅回传按原行主键定位的动态列修改内容。
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), file));
    }
}
