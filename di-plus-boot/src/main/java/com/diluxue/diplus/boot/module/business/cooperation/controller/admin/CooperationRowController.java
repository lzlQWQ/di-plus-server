package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAdjustmentService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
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
 * 外协单据明细动态列维护。按路径枚举在业务服务内校验对应单据的权限，预览不改变原单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/cooperation/{kind}/{id}/row-fields")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "外协管理")
@OperateLog(recordResponseData = false)
public class CooperationRowController {
    private final CooperationService service;
    private final PageWorkbook workbook;
    private final CooperationAdjustmentService adjustments;

    /**
     * 执行流程：核对单据和明细可见范围 -> 校验导出权限和可见动态列 -> 写入固定行键、版本和授权单元格。
     * @param kind 单据类型
     * @param id 已保存单据主键
     * @param section 已登记的明细组
     * @param response 接收工作簿的下载响应
     * @throws IOException 写入下载流失败
     */
    @GetMapping("/export")
    @Operation(summary = "导出外协单据明细动态列")
    public void exportRowFields(@PathVariable CooperationKind kind, @PathVariable Long id,
                                @RequestParam String section, HttpServletResponse response) throws IOException {
        // 原始实体只在服务端提供已验证的行身份与版本，不直接序列化。
        var document = "lines".equals(section) ? service.workbook(kind, id, false)
                : adjustments.workbook(kind, id, section, false);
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
    @Operation(summary = "预览外协单据明细动态列，随原单保存生效")
    @RepeatSubmit
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(
            @PathVariable CooperationKind kind, @PathVariable Long id, @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        // 不允许用本人关联带来的只读范围导入明细。
        var document = "lines".equals(section) ? service.workbook(kind, id, true)
                : adjustments.workbook(kind, id, section, true);
        // 导入仅回传按原行主键定位的动态列修改内容。
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), file));
    }
}
