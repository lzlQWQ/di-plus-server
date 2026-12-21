package com.diluxue.diplus.boot.module.support.helpdoc.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocViewRecordQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocCatalogVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocDetailVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocViewRecordVO;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocCatalogService;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocUserService;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 帮助文档
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.HELP_DOC)
@OperateLog
@RestController
@RequestMapping("/admin/support/helpDoc")
public class HelpDocController extends SupportBaseController {

    @Resource
    private HelpDocCatalogService helpDocCatalogService;

    @Resource
    private HelpDocUserService helpDocUserService;

    // --------------------- 帮助文档 【目录】 -------------------------

    @Operation(summary = "帮助文档目录-获取全部")
    @GetMapping("/catalog")
    /**
     * Controller 端点 queryCatalog 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    public ResponseDTO<List<HelpDocCatalogVO>> queryCatalog() {
        return ResponseDTO.ok(helpDocCatalogService.getAll());
    }

    // --------------------- 帮助文档 【用户】-------------------------

    @Operation(summary = "【用户】帮助文档-查看详情")
    @GetMapping("/user/{id}")
    @RepeatSubmit
    /**
     * Controller 端点 queryDetail 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @param request 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    public ResponseDTO<HelpDocDetailVO> queryDetail(@PathVariable Long id, HttpServletRequest request) {
        return ResponseDTO.ok(helpDocUserService.view(
                RequestUtil.getRequestUser(),
                id));
    }

    @Operation(summary = "【用户】帮助文档-查询全部")
    @GetMapping("/user/list")
    @RepeatSubmit
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    public ResponseDTO<List<HelpDocVO>> queryList() {
        return ResponseDTO.ok(helpDocUserService.queryAllHelpDocList());
    }


    @Operation(summary = "【用户】帮助文档-查询 查看记录")
    @GetMapping("/user/record")
    @RepeatSubmit
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param helpDocViewRecordQueryDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:helpDoc:query", type = "admin")
    public ResponseDTO<PageResult<HelpDocViewRecordVO>> queryPage(@ModelAttribute @Valid HelpDocViewRecordQueryDTO helpDocViewRecordQueryDTO) {
        return ResponseDTO.ok(helpDocUserService.queryViewRecord(helpDocViewRecordQueryDTO));
    }
}
