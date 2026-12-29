package com.diluxue.diplus.boot.module.business.basic.contract.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractPartyVO;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractPartyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 合同主体业务接口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "基础档案·合同主体")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/basic/contract-party")
public class BasicContractPartyController {
    private final BasicContractPartyService service;

    /** 分页查询合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"basic:contractParty:query"}, type = "admin")
    @Operation(summary = "分页查询合同主体")
    public ResponseDTO<PageResult<BasicContractPartyVO>> queryPage(@Valid @ModelAttribute BasicContractPartyQueryDTO query) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"basic:contractParty:query"}, type = "admin")
    @Operation(summary = "查看合同主体")
    public ResponseDTO<BasicContractPartyVO> queryDetail(@PathVariable Long id) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 新增合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:contractParty:query", "basic:contractParty:add"}, type = "admin")
    @Operation(summary = "新增合同主体")
    public ResponseDTO<String> create(@Valid @RequestBody BasicContractPartyAddDTO input) {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:contractParty:query", "basic:contractParty:update"}, type = "admin")
    @Operation(summary = "修改合同主体")
    public ResponseDTO<Void> update(@Valid @RequestBody BasicContractPartyUpdateDTO input) {
        // 来源范围和业务状态由服务复核。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 查询可选合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"basic:contractParty:query"}, type = "admin")
    @Operation(summary = "查询可选合同主体")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 来源范围和业务状态由服务复核。
        return ResponseDTO.ok(service.queryOptions());
    }

    /** 设置共享合同主体。校验权限及输入 -> 领域服务复核 -> 返回授权结果。 */
    @PutMapping("/sharing")
    @RepeatSubmit
    @SaCheckPermission(value = {"basic:contractParty:query", "basic:contractParty:share"}, type = "admin")
    @Operation(summary = "设置共享合同主体")
    public ResponseDTO<Void> updateSharing(@Valid @RequestBody BasicContractPartyUpdateDTO.Action input) {
        // 来源范围和业务状态由服务复核。
        service.share(input);
        return ResponseDTO.ok();
    }
}
