package com.diluxue.diplus.boot.module.support.serialnumber.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.serialnumber.constant.SerialNumberIdEnum;
import com.diluxue.diplus.base.module.support.serialnumber.dao.SerialNumberDao;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.dto.SerialNumberGenerateDTO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberRecordEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.dto.query.SerialNumberRecordQueryDTO;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberRecordService;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 单据序列号
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.SERIAL_NUMBER)
@OperateLog
@RestController
@RequestMapping("/admin/support/serialNumber")
public class AdminSerialNumberController extends SupportBaseController {

    @Resource
    private SerialNumberDao serialNumberDao;

    @Resource
    private SerialNumberService serialNumberService;

    @Resource
    private SerialNumberRecordService serialNumberRecordService;

    @Operation(summary = "生成单号")
    @PostMapping
    @SaCheckPermission(value = "support:serialNumber:generate", type = "admin")
    /**
     * Controller 端点 generate 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param generateForm 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<List<String>> generate(@RequestBody @Valid SerialNumberGenerateDTO generateForm) {
        SerialNumberIdEnum serialNumberIdEnum = EnumUtil.getEnumByValue(generateForm.getId(), SerialNumberIdEnum.class);
        if (null == serialNumberIdEnum) {
            return ResponseDTO.userErrorParam("SerialNumber id，不存在" + generateForm.getId());
        }
        return ResponseDTO.ok(serialNumberService.generate(serialNumberIdEnum, generateForm.getCount()));
    }

    @Operation(summary = "获取所有单号定义")
    @GetMapping("/list")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:serialNumber:query", type = "admin")
    public ResponseDTO<List<SerialNumberEntity>> queryList() {
        return ResponseDTO.ok(serialNumberDao.selectList(null));
    }

    @Operation(summary = "获取生成记录")
    @GetMapping("/record")
    @SaCheckPermission(value = "support:serialNumber:record", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<SerialNumberRecordEntity>> queryPage(@ModelAttribute @Valid SerialNumberRecordQueryDTO queryDTO) {
        return ResponseDTO.ok(serialNumberRecordService.queryPage(queryDTO));
    }

}
