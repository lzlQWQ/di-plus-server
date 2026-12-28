package com.diluxue.diplus.boot.module.business.mps.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 生产制单工作簿下载，查询和来源校验统一由制单服务执行。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/mps/order")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "生产制单")
@OperateLog(recordResponseData = false)
public class MpsExcelController {
    private final MpsService service;
    private final ResponseUtil responses;
    private final PageWorkbook workbook;

    /**
     * 按完整筛选条件取授权列和行，空集返回业务提示，开流前由公共组件复核会话。
     *
     * @param query 与列表一致的筛选条件，导出不按当前页截断
     * @param response 下载流或业务提示
     * @throws IOException 下载响应写入失败
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = "mps:order:export", type = "admin")
    @Operation(summary = "导出生产制单、配码和工序")
    public void exportExcel(@ModelAttribute @Valid MpsQueryDTO query, HttpServletResponse response) throws IOException {
        // 制单服务在查询时复核关联范围，在构建工作表时再次筛选字段。
        var sheet = service.workbook(query);
        // 空集保留结构化响应，前端可以展示原因。
        if (sheet.rows().isEmpty()) {
            // 不将空工作簿作为成功响应。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的生产制单"));
            return;
        }
        // 单头、配码与工序字段均来自按权限裁剪的动态列，无未过滤的固定模型。
        ExcelUtil.exportExcelWithDynamicColumns(response, "生产制单.xlsx", null, sheet.rows(), sheet.columns());
    }

    /**
     * 按当前用户的制单及来源权限读取配码或工序行，输出稳定行键、版本和授权动态列。
     *
     * @param id 已保存制单主键
     * @param section 配码 lines 或制单工序 steps
     * @param response 明细工作簿下载响应
     * @throws IOException 写入工作簿失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = "mps:order:export", type = "admin")
    @Operation(summary = "导出生产制单配码或工序动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 业务服务复核制单、生产单、款号和所选分组权限，不使用前端提交的行号。
        var document = service.rowWorkbook(id, section, false);
        // 动态字段类型、可见性及版本按公司已发布布局生成。
        workbook.exportRows(PageModule.mpsOrder, section, document, document.getVersion(), response);
    }

    /**
     * 仅为有修改权的草稿预览明细补丁，保存时由原制单流程再次核验版本、字段权限与行归属。
     *
     * @param id 对应工作簿的制单主键
     * @param section 配码 lines 或制单工序 steps
     * @param file 原单导出的 xlsx 文件
     * @return 以稳定明细主键定位的可编辑列补丁，任一异常整批拒绝，不提交制单
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = "mps:order:import", type = "admin")
    @Operation(summary = "预览生产制单配码或工序动态列，随原单保存生效")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 不允许以只读关联范围或已审核状态接收文件补丁。
        var document = service.rowWorkbook(id, section, true);
        // 原行、布局和记录版本、工作表列以及人员字典选项均由通用工作簿校验。
        return ResponseDTO.ok(workbook.previewRows(PageModule.mpsOrder, section, document, document.getVersion(), file));
    }
}
