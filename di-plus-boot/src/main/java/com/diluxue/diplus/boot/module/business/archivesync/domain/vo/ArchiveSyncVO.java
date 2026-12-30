package com.diluxue.diplus.boot.module.business.archivesync.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 回执只包含定位和处理状态，不返回档案内容。
 * @author lzl
 */
@Getter
@AllArgsConstructor
@Schema(description = "档案接收结果")
public class ArchiveSyncVO {
    @Schema(description = "APPLIED 已接收、ALREADY_APPLIED 已处理过、NOT_FOUND 尚未查到、REJECTED 拒绝")
    private final String status;
    @Schema(description = "事件键")
    private final String eventKey;
    @Schema(description = "回执时间")
    private final LocalDateTime appliedAt;
    @Schema(description = "失败对象的来源键")
    private final String objectKey;
    @Schema(description = "脱敏拒绝原因")
    private final String reason;
}
