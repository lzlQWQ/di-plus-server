package com.diluxue.diplus.boot.module.business.srm.selection.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionEditionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmCandidateQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmSelectionQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionExcelVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 日常选商及三张报表，事实只能由原业务事务追加。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "选商监控与等级分布")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/selection")
public class SrmSelectionController {
    private final SrmSelectionService service;

    /** 登录后探测当前场景 -> 仅返回开关，不附带候选或其他配置。 */
    @Operation(summary = "查询选商场景开关")
    @GetMapping("/status")
    public ResponseDTO<Boolean> queryStatus(@RequestParam String scene) {
        // 禁止经此入口枚举其他公司配置。
        return ResponseDTO.ok(service.enabled(scene));
    }

    /** 核对入口 -> 求全行交集。 */
    @Operation(summary = "查询合格选商候选")
    @SaCheckPermission(value = "srm:selection:select", type = "admin")
    @GetMapping("/candidates")
    public ResponseDTO<SrmCandidateVO> queryCandidates(@Valid @ModelAttribute SrmCandidateQueryDTO query) {
        // 与批量试算共用一次真实数据校验。
        return ResponseDTO.ok(service.candidates(query));
    }

    /** 接收长明细 -> 只读试算，避免整单物料编号超过请求行上限。 */
    @Operation(summary = "试算多行采购选商交集")
    @SaCheckPermission(value = "srm:selection:select", type = "admin")
    @PostMapping("/previews")
    public ResponseDTO<SrmCandidateVO> preview(@Valid @RequestBody SrmCandidateQueryDTO query) {
        // 此操作不创建单据，不改变业务状态。
        return ResponseDTO.ok(service.candidates(query));
    }

    /** 初筛查询动作 -> 服务分别核准每张报表与源单范围。 */
    @Operation(summary = "查询选商监控与等级分布")
    @SaCheckPermission(value = {"srm:selection:query", "srm:selection:ratio", "srm:selection:distribution"},
            mode = SaMode.OR, type = "admin")
    @GetMapping("/page")
    public ResponseDTO<PageResult<SrmSelectionVO>> queryPage(@Valid @ModelAttribute SrmSelectionQueryDTO query) {
        // 分页与统计均以实际可读行作为输入。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 核对封存和回看操作 -> 复用实时筛选生成只读版本，失败不产生版本。 */
    @Operation(summary = "封存选商报表")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:selection:editions", "srm:selection:seal"}, type = "admin")
    @PostMapping("/editions")
    public ResponseDTO<String> createEdition(@Validated(PageParam.Filter.class) @RequestBody SrmSelectionQueryDTO query) {
        // 不接收客户端传入的明细或汇总。版本键统一按十进制文本返回。
        return ResponseDTO.ok(service.seal(query).toString());
    }

    /** 验证查看操作 -> 只列本人的版本，数据通过原分页接口读取。 */
    @Operation(summary = "查询本人选商报表封存版本")
    @SaCheckPermission(value = "srm:selection:editions", type = "admin")
    @GetMapping("/editions")
    public ResponseDTO<List<SrmSelectionEditionVO>> queryEditions(
            @Validated(PageParam.Filter.class) @ModelAttribute SrmSelectionQueryDTO query) {
        // 元数据不输出其他经办人的信息。
        return ResponseDTO.ok(service.queryEditions(query));
    }

    /** 核对导出及报表操作 -> 写入字段裁剪后的完整筛选结果。 */
    @Operation(summary = "导出选商监控与等级分布")
    @SaCheckPermission(value = "srm:selection:export", type = "admin")
    @GetMapping("/exports")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute SrmSelectionQueryDTO query,
                       HttpServletResponse response) throws IOException {
        // 无数据在服务内拒绝，生成前校验每个表头。
        ExcelUtil.exportExcel(response, "选商监控.xlsx", SrmSelectionExcelVO.class,
                service.exportRows(query), service.exportColumns(query));
    }
}
