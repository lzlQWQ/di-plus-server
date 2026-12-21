package com.diluxue.diplus.boot.module.system.position.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionAddDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.query.PositionQueryDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionUpdateDTO;
import com.diluxue.diplus.boot.module.system.position.domain.vo.PositionVO;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 职务表 Controller
 *
 * @author lzl
 * @date 2026-08-19
 */

@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_POSITION)
@RequestMapping("/admin/position")
public class PositionController {

    @Resource
    private PositionService positionService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "system:position:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<PositionVO>> queryPage(@ModelAttribute @Valid PositionQueryDTO queryDTO) {
        // 将当前处理数据封装为统一响应；调用 positionService.queryPage 查询 当前端点对应的资源
        return ResponseDTO.ok(positionService.queryPage(queryDTO));
    }

    @Operation(summary = "添加")
    @PostMapping
    @SaCheckPermission(value = "system:position:add", type = "admin")
    /**
     * Controller 端点 add 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> add(@RequestBody @Valid PositionAddDTO addDTO) {
        // 调用 positionService.add 创建或提交 当前端点对应的资源
        return ResponseDTO.ok(positionService.add(addDTO));
    }

    @Operation(summary = "更新")
    @PutMapping
    @SaCheckPermission(value = "system:position:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid PositionUpdateDTO updateDTO) {
        // 调用 positionService.update 更新 当前端点对应的资源
        return ResponseDTO.ok(positionService.update(updateDTO));
    }

    @Operation(summary = "批量删除")
    @DeleteMapping
    @SaCheckPermission(value = "system:position:delete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param idList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@RequestBody ValidateList<Long> idList) {
        // 调用 positionService.batchDelete 处理 当前端点对应的资源
        return ResponseDTO.ok(positionService.batchDelete(idList));
    }

    @Operation(summary = "单个删除")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "system:position:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@PathVariable Long id) {
        // 调用 positionService.delete 删除 当前端点对应的资源
        return ResponseDTO.ok(positionService.delete(id));
    }


    @Operation(summary = "不分页查询")
    @GetMapping("/list")
    @SaCheckPermission(value = {"system:position:query", "system:user:add", "system:user:update"}, mode = SaMode.OR, type = "admin")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<List<PositionVO>> queryList() {
        // 将当前处理数据封装为统一响应；调用 positionService.queryList 查询 当前端点对应的资源
        return ResponseDTO.ok(positionService.queryList());
    }
}
