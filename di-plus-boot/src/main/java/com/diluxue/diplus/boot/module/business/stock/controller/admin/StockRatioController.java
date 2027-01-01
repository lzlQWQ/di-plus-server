package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockRatioVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 单张配货单独立保存配比，再按已审核过账的实际原行逐箱生成销售出库草稿。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/stock/allocate")
@Tag(name="配货单")
@OperateLog(recordResponseData=false)
public class StockRatioController {
    private final StockService service;

    /**
     * 在配货操作范围内整单复核原行后读取已保存配比。
     * @param id 原配货主键
     * @return 原单与逐行版本及配比，首次读取不创建空方案
     */
    @GetMapping("/{id}/ratios")
    @SaCheckPermission(value={"stock:allocate:query","basic:warehouse:query"},type="admin")
    @Operation(summary="查询配货配比")
    public ResponseDTO<StockRatioVO> queryRatios(@PathVariable Long id) {
        // 读取不占用原行。
        return ResponseDTO.ok(service.ratios(id));
    }

    /**
     * 核准草稿版本和明细后整体替换或显式清空配比。
     * @param input 已保存配货草稿与配比组
     * @return 原配货主键
     */
    @PutMapping("/ratios")
    @SaCheckPermission(value={"stock:allocate:query","basic:warehouse:query","stock:allocate:update","stock:allocate:ratio"},type="admin")
    @RepeatSubmit
    @Operation(summary="编辑配货配比")
    public ResponseDTO<String> updateRatios(@Valid @RequestBody StockRatioDTO input) {
        // 不改变原配货数量和预占。
        return ResponseDTO.ok(service.replaceRatios(input));
    }

    /**
     * 从已锁定原单读取配比，按组序和箱次逐箱生成出库草稿。
     * @param input 已过账配货的主键及版本
     * @return 原箱序对应的销售出库草稿主键
     */
    @PostMapping("/ratio-dispatches")
    @SaCheckPermission(value={"stock:allocate:query","basic:warehouse:query","stock:allocate:ratioDispatch","stock:allocate:pack",
            "stock:sale:query","stock:sale:add","stock:sale:transfer"},type="admin")
    @RepeatSubmit
    @Operation(summary="按配比转出")
    public ResponseDTO<List<String>> createRatioDispatch(@Valid @RequestBody StockRatioDTO.Source input) {
        // 不自动审核、收货、过账或制箱。
        return ResponseDTO.ok(service.dispatchRatios(input));
    }
}
