package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleVO;
import com.diluxue.diplus.boot.module.business.sample.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 请求路径只接受样衣业务枚举，各方法在服务层校验独立操作和范围。 */
@RestController
@RequestMapping("/admin/sample/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样衣管理")
@OperateLog(recordResponseData=false)
public class SampleController {
    private final SampleService service;
    /** 明细工作簿与其他业务入口复用统一的版本核验、字段裁剪和文件限制。 */
    private final PageWorkbook workbook;

    /** 按当前入口授权和动态筛选分页。 */
    @GetMapping("/page")
    @Operation(summary="查询样衣业务单据列表")
    public ResponseDTO<PageResult<SampleVO>> queryPage(@PathVariable SampleKind kind, @Valid SampleQueryDTO query) {
        return ResponseDTO.ok(service.page(kind,query));
    }

    /** 头、行和关联标签分别校验。 */
    @GetMapping("/{id}")
    @Operation(summary="查询样衣业务单据详情")
    public ResponseDTO<SampleVO> queryDetail(@PathVariable SampleKind kind, @PathVariable Long id,
            @RequestParam(defaultValue="false") boolean forTransfer,
            @RequestParam(defaultValue="false") boolean forPriceTransfer) {
        if (forPriceTransfer) return ResponseDTO.ok(new SampleVO(service.pricingPreview(kind,id,forTransfer)));
        return ResponseDTO.ok(new SampleVO(forTransfer ? service.transferSource(kind,id) : service.detail(kind,id)));
    }

    /** 按字段、来源范围和可用状态查询候选项。 */
    @GetMapping("/options/{field}")
    @Operation(summary="查询样衣单据的关联选项")
    public ResponseDTO<List<SampleService.Option>> queryOptions(@PathVariable SampleKind kind, @PathVariable String field,
            @RequestParam(required=false) String keyword, @RequestParam(required=false) Long parent) {
        return ResponseDTO.ok(service.options(kind,field,keyword,parent));
    }

    /** 新建业务单并返回字符串主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新建样衣业务单据")
    public ResponseDTO<String> createRecord(@PathVariable SampleKind kind, @Valid @RequestBody SampleUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,true));
    }

    /** 在同一事务内锁定草稿并保存头、行和动态字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改样衣业务单据")
    public ResponseDTO<String> updateRecord(@PathVariable SampleKind kind, @Valid @RequestBody SampleUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,false));
    }

    /** 仅返回当前有权查看的单据近期动作。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询样衣业务单据变更记录")
    public ResponseDTO<List<SampleVO.History>> queryHistory(@PathVariable SampleKind kind,@PathVariable Long id) {
        return ResponseDTO.ok(service.history(kind,id));
    }

    /** 默认按当前评审下载，汇总时由服务端按同一样单取数，权限与图片全部核验后才开始响应。 */
    @GetMapping("/{id}/evidence-export")
    @SaCheckPermission(value={"sample:review:query","sample:review:exportEvidence","sample:order:query","product:item:query"},type="admin")
    @Operation(summary="导出带图样衣评审")
    public void exportEvidence(@PathVariable SampleKind kind, @PathVariable Long id,
                               @RequestParam Integer version, @RequestParam(defaultValue="false") boolean allReviews,
                               HttpServletResponse response) throws IOException {
        // 以当前版本为锚点，来源、字段与文件均从同一读快照核实。
        var bytes=service.exportEvidence(kind,id,version,allReviews);
        // 区分单次与汇总文件，避免二者以同名保存。
        var prefix=allReviews?"sample-reviews-":"sample-review-";
        // 文件包含授权图片及意见，禁止缓存。
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition","attachment; filename=\""+prefix+id+".xlsx\"");
        response.setHeader("Cache-Control","no-store");
        response.getOutputStream().write(bytes);
    }

    /** 审核、撤审、作废和归还按独立操作授权。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary="流转样衣业务单据")
    public ResponseDTO<String> executeTransition(@PathVariable SampleKind kind, @PathVariable String transition,
            @Valid @RequestBody SampleUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(kind,transition,input));
    }

    /**
     * 校验导出与记录范围 -> 获取单据原行 -> 按页面版本写出授权动态列。
     * @param kind 样衣入口
     * @param id 已保存单据
     * @param section 单据明细组
     * @param response 工作簿下载流
     * @throws IOException 输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary="导出样衣明细动态列")
    public void exportRowFields(@PathVariable SampleKind kind, @PathVariable Long id,
                                @RequestParam String section, HttpServletResponse response) throws IOException {
        // 只将服务端已核对的行键和授权扩展值送入导出器。
        var document=service.workbook(kind,id,section,false);
        workbook.exportRows(PageModule.valueOf(kind.resource),section,document,document.version,response);
    }

    /**
     * 校验导入与草稿权限 -> 核对工作簿身份与每列修改权限 -> 返回补丁供原单确认保存。
     * @param kind 样衣入口
     * @param id 已保存单据
     * @param section 单据明细组
     * @param file 当前单据导出的工作簿
     * @return 以真实明细主键定位的动态值补丁
     */
    @PostMapping(value="/{id}/row-fields/import",consumes="multipart/form-data")
    @Operation(summary="预览样衣明细动态列导入")
    @RepeatSubmit
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(@PathVariable SampleKind kind,
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 不在预览阶段写入，最终提交仍由样衣单据服务复核并保存。
        var document=service.workbook(kind,id,section,true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(kind.resource),section,document,document.version,file));
    }
}
