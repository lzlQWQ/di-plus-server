package com.diluxue.diplus.boot.module.support.bizno.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.support.bizno.domain.vo.BizNoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统支撑下的通用单号目录。
 * @author Codex
 * @since 2026/12/23
 */
@Tag(name = "系统支撑·通用单号")
@OperateLog(recordResponseData = false)
@RestController
@RequestMapping("/admin/support/bizNo")
public class AdminBizNoController extends SupportBaseController {

    /**
     * 执行流程：枚举登记场景，复用通用工具生成展示样例，经字段授权裁剪。
     * @return 全部编号类型
     */
    @Operation(summary = "查询通用单号定义")
    @GetMapping("/list")
    @SaCheckPermission(value = "support:bizNo:query", type = "admin")
    public ResponseDTO<List<BizNoVO>> queryList() {
        return ResponseDTO.ok(Arrays.stream(BizOrderTypeEnum.values()).map(type -> {
            var row = new BizNoVO();
            row.setId(type.name());
            row.setName(type.getLabel());
            row.setPrefix(type.getPrefix());
            row.setExample(BizNoUtil.example(type));
            return row;
        }).toList());
    }
}
