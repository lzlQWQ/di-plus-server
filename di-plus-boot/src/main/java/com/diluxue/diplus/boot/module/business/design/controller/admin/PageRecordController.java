package com.diluxue.diplus.boot.module.business.design.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.design.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/admin/pageFields/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@OperateLog(recordResponseData=false)
public class PageRecordController {
    private final PageRecords records;
    private final PageWorkbook workbook;

    @GetMapping("/extensions")
    @Operation(summary="读取动态字段与布局")
    public ResponseDTO<PageDesignService.Schema> querySchema(@PathVariable PageModule kind) {
        return ResponseDTO.ok(records.schema(kind));
    }

    @GetMapping("/page")
    @Operation(summary="筛选动态字段记录")
    public ResponseDTO<PageRecords.Listing> queryPage(@PathVariable PageModule kind,
            @RequestParam(required=false) String keyword,@RequestParam(required=false) String extensionFilter,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) List<Long> ids) {
        return ResponseDTO.ok(records.list(kind,keyword,extensionFilter,page,size,ids));
    }

    @PutMapping("/values")
    @Operation(summary="修改记录动态字段")
    @RepeatSubmit
    public ResponseDTO<Integer> updateValues(@PathVariable PageModule kind,@RequestBody PageRecords.Patch input) {
        return ResponseDTO.ok(records.update(kind,List.of(input)));
    }

    @GetMapping("/export")
    @Operation(summary="导出动态字段或维护模板")
    public void exportFields(@PathVariable PageModule kind,@RequestParam(required=false) String keyword,
            @RequestParam(required=false) String extensionFilter,@RequestParam(defaultValue="false") boolean template,
            HttpServletResponse response) throws IOException {
        workbook.download(kind,keyword,extensionFilter,template,response);
    }

    @PostMapping(value="/import",consumes="multipart/form-data")
    @Operation(summary="导入动态字段更新")
    @RepeatSubmit
    public ResponseDTO<Integer> importFields(@PathVariable PageModule kind,@RequestPart("file") MultipartFile file) {
        return ResponseDTO.ok(workbook.upload(kind,file));
    }
}
