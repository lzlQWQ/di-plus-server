package com.diluxue.diplus.boot.module.business.srm.evidence.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.dto.query.EvidenceQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceVO;
import com.diluxue.diplus.boot.module.business.srm.evidence.service.EvidenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评分页按组合回查，只读，无支付、改价或评分写入动作。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/srm/evidence")
@Tag(name = "评分证据")
@OperateLog(recordResponseData = false)
public class EvidenceController {
    private final EvidenceService service;

    /**
     * 校验组合键与日期 -> 按授权投影原单 -> 包装响应，越权由服务层拒绝。
     * @param query 组合和闭区间
     * @return 按证据来源划分的统计及明细
     */
    @GetMapping
    @Operation(summary = "查看评分证据")
    @SaCheckPermission(value = "srm:evidence:query", type = "admin")
    public ResponseDTO<List<EvidenceVO>> queryList(@Valid @ModelAttribute EvidenceQueryDTO query) {
        // 接口仅承载受控联查结果。
        return ResponseDTO.ok(service.queryList(query));
    }
}
