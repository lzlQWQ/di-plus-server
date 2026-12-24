package com.diluxue.diplus.boot.module.business.process.group.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupActionDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupExcelVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupLogVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.group.service.ProcessGroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 工序组档案管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/process/group}，仅负责参数绑定、鉴权、防重、操作日志语义与统一响应组装。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·工序组档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/group")
public class ProcessGroupController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "工序组档案_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "工序组档案";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProcessGroupService processGroupService;

    /**
     * 分页查询工序组档案列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权与筛选参数 -> 步骤二 -> 委托服务层执行分页查询并包装返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 工序组分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_QUERY, type = "admin")
    @Operation(summary = "分页查询工序组档案")
    public ResponseDTO<PageResult<ProcessGroupVO>> queryPage(@Valid @ModelAttribute ProcessGroupQueryDTO query) {
        // 委托服务层执行无数据权限全量分页与表头筛选排序
        return ResponseDTO.ok(processGroupService.queryPage(query));
    }

    /**
     * 查询单条工序组档案详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层查询详情并返回。</p>
     *
     * @param id 工序组主键 ID
     * @return 工序组详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_QUERY, type = "admin")
    @Operation(summary = "查询工序组档案详情")
    public ResponseDTO<ProcessGroupVO> queryDetail(@PathVariable Long id) {
        // 委托服务层按主键查询详情并按字段权裁剪
        return ResponseDTO.ok(processGroupService.queryDetail(id));
    }

    /**
     * 新建工序组档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回主键 ID。</p>
     *
     * @param input 工序组新增参数
     * @return 新建工序组主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_CREATE, type = "admin")
    @Operation(summary = "新建工序组档案")
    public ResponseDTO<Long> create(@Valid @RequestBody ProcessGroupAddDTO input) {
        // 委托服务层完成留空发 PG 码、唯一校验与落库
        return ResponseDTO.ok(processGroupService.create(input));
    }

    /**
     * 编辑工序组档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层差异更新并返回空成功响应。</p>
     *
     * @param input 工序组编辑参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_UPDATE, type = "admin")
    @Operation(summary = "编辑工序组档案")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessGroupUpdateDTO input) {
        // 委托服务层锁行合并受控差异字段并带乐观锁更新
        processGroupService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 同级上移或下移调整工序组排序号。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序操作权与入参 -> 步骤二 -> 委托服务层校验默认序并原子调序。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/move-order")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_SORT, type = "admin")
    @Operation(summary = "调整工序组排序")
    public ResponseDTO<Void> updateOrder(@Valid @RequestBody ProcessGroupOrderMoveDTO input) {
        // 委托服务层校验 sortOrder 字段修改权并执行最小连续行段调序
        processGroupService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除工序组档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与定位列表 -> 步骤二 -> 委托服务层锁检跨表引用后删除。</p>
     *
     * @param input 批量删除定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_DELETE, type = "admin")
    @Operation(summary = "删除工序组档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessGroupActionDTO input) {
        // 委托服务层锁内核验版本与工序/外发工序引用后批量软删
        processGroupService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 按当前筛选与排序跨页全量导出工序组档案（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与筛选条件 -> 步骤二 -> 委托服务查数并转换文本 ->
     * 步骤三 -> 调用 ExcelUtil 按字段查看权裁剪列并输出工作簿。</p>
     *
     * @param query    筛选与排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_EXPORT, type = "admin")
    @Operation(summary = "导出工序组档案")
    public void exportExcel(@Valid @ModelAttribute ProcessGroupQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层核验非空与 10,000 行上限并完成枚举文字转换
        List<ProcessGroupExcelVO> rows = processGroupService.queryExport(query);
        // 拼接上海时区业务日期文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 由 ExcelUtil 在开流前同步裁剪无查看权列（无可见列返回 30005）
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProcessGroupExcelVO.class, rows);
    }

    /**
     * 查询工序组下拉选项列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项。</p>
     *
     * @return 工序组下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_QUERY, type = "admin")
    @Operation(summary = "查询工序组下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 委托服务层仅拼接有权查看的编码与名称，均无权回退主键 ID
        return ResponseDTO.ok(processGroupService.queryOptions());
    }

    /**
     * 分页查询指定工序组的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层绑定业务类型 406 查询受控摘要日志。</p>
     *
     * @param id    工序组主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProcessEnums.PERM_GROUP_LOG_QUERY, type = "admin")
    @Operation(summary = "查询工序组变更记录")
    public ResponseDTO<PageResult<ProcessGroupLogVO>> queryLogs(@PathVariable Long id,
                                                                @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 委托服务层强制绑定业务类型 406 与路径主键返回安全日志摘要
        return ResponseDTO.ok(processGroupService.queryLogs(id, query));
    }
}
