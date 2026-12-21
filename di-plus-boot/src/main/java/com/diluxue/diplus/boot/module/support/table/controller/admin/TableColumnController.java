package com.diluxue.diplus.boot.module.support.table.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.module.support.table.TableColumnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.module.support.table.domain.dto.TableColumnUpdateDTO;
import org.springframework.web.bind.annotation.*;

/**
 * 表格自定义列（前端用户自定义表格列，并保存到数据库里）
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.TABLE_COLUMN)
@RequestMapping("/admin/support/tableColumn")
public class TableColumnController extends SupportBaseController {

    @Resource
    private TableColumnService tableColumnService;

    @Operation(summary = "修改表格列")
    @PutMapping
    @RepeatSubmit
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:tableColumn:update", type = "admin")
    public ResponseDTO<String> update(@RequestBody @Valid TableColumnUpdateDTO updateDTO) {
        return ResponseDTO.ok(tableColumnService.updateTableColumns(RequestUtil.getRequestUser(), updateDTO));
    }

    @Operation(summary = "恢复默认（删除）")
    @DeleteMapping("/{tableId}")
    @RepeatSubmit
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param tableId 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:tableColumn:delete", type = "admin")
    public ResponseDTO<String> delete(@PathVariable Integer tableId) {
        return ResponseDTO.ok(tableColumnService.deleteTableColumn(RequestUtil.getRequestUser(), tableId));
    }

    @Operation(summary = "查询表格列")
    @GetMapping("/{tableId}")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param tableId 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:tableColumn:query", type = "admin")
    public ResponseDTO<String> queryList(@PathVariable Integer tableId) {
        return ResponseDTO.ok(tableColumnService.getTableColumns(RequestUtil.getRequestUser(), tableId));
    }
}
