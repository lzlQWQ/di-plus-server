package com.diluxue.diplus.boot.module.business.aps.workflow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowActionDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/aps/workflow}，统一承接主档增改删查、节点与子流程行维护、
 * 相邻调序、推算设置、生成默认推算、节点列表导出及四组明细动态列工作簿导出与草稿导入预览。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "排产档案·生产流程")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/aps/workflow")
public class ApsWorkflowController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "生产流程节点_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "流程节点";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ApsWorkflowService apsWorkflowService;
    private final PageWorkbook rowWorkbook;

    /**
     * 分页查询生产流程主档列表。
     *
     * @param query 分页与筛选参数
     * @return 生产流程分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "分页查询生产流程")
    public ResponseDTO<PageResult<ApsWorkflowVO>> queryPage(@Valid @ModelAttribute ApsWorkflowQueryDTO query) {
        return ResponseDTO.ok(apsWorkflowService.queryPage(query));
    }

    /**
     * 查询单条生产流程主档详情。
     *
     * @param id 生产流程主键 ID
     * @return 生产流程详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产流程详情")
    public ResponseDTO<ApsWorkflowVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(apsWorkflowService.queryDetail(id));
    }

    /**
     * 查询生产流程下拉候选选项。
     *
     * @param query 候选查询参数（支持按订单类型与是否含主排产节点过滤）
     * @return 下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产流程下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Validated(PageParam.Filter.class) @ModelAttribute ApsWorkflowQueryDTO query) {
        return ResponseDTO.ok(apsWorkflowService.queryOptions(query));
    }

    /**
     * 新建生产流程主档。
     *
     * @param input 新增请求参数
     * @return 新建流程主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_ADD, type = "admin")
    @Operation(summary = "新建生产流程")
    public ResponseDTO<Long> create(@Valid @RequestBody ApsWorkflowAddDTO input) {
        return ResponseDTO.ok(apsWorkflowService.create(input));
    }

    /**
     * 编辑生产流程主档。
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_UPDATE, type = "admin")
    @Operation(summary = "编辑生产流程")
    public ResponseDTO<Void> update(@Valid @RequestBody ApsWorkflowUpdateDTO input) {
        apsWorkflowService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除生产流程主档。
     *
     * @param input 批量删除定位与版本配对参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_DELETE, type = "admin")
    @Operation(summary = "删除生产流程")
    public ResponseDTO<Void> delete(@Validated(ApsWorkflowActionDTO.Delete.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定生产流程的节点行及子流程节点（含父流程版本）。
     *
     * @param id    生产流程主键 ID
     * @param query 可选节点筛选参数
     * @return 包含父版本号与流程行列表的视图对象
     */
    @GetMapping("/{id}/rows")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产流程节点列表")
    public ResponseDTO<ApsWorkflowVO> queryRows(@PathVariable Long id,
                                                @Validated(PageParam.Filter.class) @ModelAttribute ApsWorkflowQueryDTO query) {
        ApsWorkflowQueryDTO bound = query == null ? new ApsWorkflowQueryDTO() : query;
        bound.setWorkflowId(id);
        return ResponseDTO.ok(apsWorkflowService.queryRows(bound));
    }

    /**
     * 保存流程节点行及子流程节点增改删差异（服务层按实际增改删动作精准复核各子权限）。
     *
     * @param input 流程行与子流程节点保存入参
     * @return 空成功响应
     */
    @PutMapping("/rows")
    @RepeatSubmit
    @SaCheckPermission(
            value = {
                    ApsWorkflowEntity.PERM_ROW_ADD,
                    ApsWorkflowEntity.PERM_ROW_UPDATE,
                    ApsWorkflowEntity.PERM_CHILD_ADD,
                    ApsWorkflowEntity.PERM_CHILD_UPDATE,
                    ApsWorkflowEntity.PERM_CHILD_DELETE
            },
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "保存生产流程节点与子节点")
    public ResponseDTO<Void> updateRows(@Validated(ApsWorkflowActionDTO.SaveRows.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.saveRows(input);
        return ResponseDTO.ok();
    }

    /**
     * 明确删除流程行或子流程节点（服务层按实际删除目标精准复核对应删除权与引用关系）。
     *
     * @param input 待删除流程行或子节点定位入参
     * @return 空成功响应
     */
    @DeleteMapping("/rows")
    @RepeatSubmit
    @SaCheckPermission(
            value = {ApsWorkflowEntity.PERM_ROW_DELETE, ApsWorkflowEntity.PERM_CHILD_DELETE},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "删除生产流程节点或子节点")
    public ResponseDTO<Void> deleteRows(@Validated(ApsWorkflowActionDTO.DeleteRows.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.deleteRows(input);
        return ResponseDTO.ok();
    }

    /**
     * 相邻上下移调整流程节点序号。
     *
     * @param input 调序请求入参
     * @return 空成功响应
     */
    @PutMapping("/sequence")
    @RepeatSubmit
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_ROW_SORT, type = "admin")
    @Operation(summary = "调整生产流程节点排序")
    public ResponseDTO<Void> updateSequence(@Validated(ApsWorkflowActionDTO.Sequence.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定生产流程的推算目标与参与周期节点。
     *
     * @param id    生产流程主键 ID
     * @param query 可选起点类别与起点行筛选参数
     * @return 包含父版本、流程行与推算列表的视图对象
     */
    @GetMapping("/{id}/calculations")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产流程推算设置")
    public ResponseDTO<ApsWorkflowVO> queryCalculations(@PathVariable Long id,
                                                        @Validated(PageParam.Filter.class) @ModelAttribute ApsWorkflowQueryDTO query) {
        ApsWorkflowQueryDTO bound = query == null ? new ApsWorkflowQueryDTO() : query;
        bound.setWorkflowId(id);
        return ResponseDTO.ok(apsWorkflowService.queryCalculations(bound));
    }

    /**
     * 保存推算目标与参与周期节点增改删差异（服务层按实际操作精准复核新增/编辑/删除权）。
     *
     * @param input 推算保存入参
     * @return 空成功响应
     */
    @PutMapping("/calculations")
    @RepeatSubmit
    @SaCheckPermission(
            value = {
                    ApsWorkflowEntity.PERM_CALC_ADD,
                    ApsWorkflowEntity.PERM_CALC_UPDATE,
                    ApsWorkflowEntity.PERM_CALC_DELETE
            },
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "保存生产流程推算设置")
    public ResponseDTO<Void> updateCalculations(
            @Validated(ApsWorkflowActionDTO.SaveCalculations.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.saveCalculations(input);
        return ResponseDTO.ok();
    }

    /**
     * 按当前流程节点全序生成默认推算（缺新行必填动态字段时回滚并返回授权缺项与业务键）。
     *
     * @param input 生成默认推算入参（含可选补填新行动态值及设计版本）
     * @return 空成功响应
     */
    @PutMapping("/calculation-defaults")
    @RepeatSubmit
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_CALC_DEFAULT, type = "admin")
    @Operation(summary = "生成默认推算设置")
    public ResponseDTO<Void> resetDefaults(
            @Validated(ApsWorkflowActionDTO.RestoreDefaults.class) @RequestBody ApsWorkflowActionDTO input) {
        apsWorkflowService.restoreDefaults(input);
        return ResponseDTO.ok();
    }

    /**
     * 导出指定生产流程当前筛选条件下的流程节点列表（上限 10,000 行）。
     *
     * @param query    查询与筛选参数（须带 {@code workflowId}）
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ApsWorkflowEntity.PERM_EXPORT, type = "admin")
    @Operation(summary = "导出生产流程节点列表")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ApsWorkflowQueryDTO query,
                            HttpServletResponse response) throws IOException {
        List<ApsWorkflowExcelVO> rows = apsWorkflowService.queryExport(query);
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ApsWorkflowExcelVO.class, rows);
    }

    /**
     * 导出当前生产流程指定明细分组的已保存动态列工作簿（支持 rows、calculations、terms、children）。
     *
     * @param id       生产流程主键 ID
     * @param section  明细分组编码
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {ApsWorkflowEntity.PERM_QUERY, ApsWorkflowEntity.PERM_EXPORT}, mode = SaMode.AND, type = "admin")
    @Operation(summary = "导出当前生产流程明细动态列")
    public void exportRowFields(@PathVariable Long id,
                                @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        ApsWorkflowVO detail = apsWorkflowService.queryWorkbookDetail(id);
        rowWorkbook.exportRows(PageModule.apsWorkflow, section, detail, detail.getVersion(), response);
    }

    /**
     * 预览当前生产流程明细动态列工作簿导入补丁（仅返回草稿补丁，随原页面保存生效）。
     *
     * @param id      生产流程主键 ID
     * @param section 明细分组编码
     * @param file    上传的 xlsx 工作簿文件
     * @return 按明细主键索引的动态列草稿补丁
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(
            value = {ApsWorkflowEntity.PERM_QUERY, ApsWorkflowEntity.PERM_IMPORT, ApsWorkflowEntity.PERM_UPDATE},
            mode = SaMode.AND,
            type = "admin"
    )
    @OperateLog(recordResponseData = false)
    @Operation(summary = "预览生产流程明细动态列导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id,
            @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        ApsWorkflowVO detail = apsWorkflowService.queryWorkbookDetail(id);
        return ResponseDTO.ok(rowWorkbook.previewRows(PageModule.apsWorkflow, section, detail, detail.getVersion(), file));
    }
}
