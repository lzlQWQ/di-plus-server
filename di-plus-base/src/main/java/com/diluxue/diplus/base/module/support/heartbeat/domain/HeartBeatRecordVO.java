package com.diluxue.diplus.base.module.support.heartbeat.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 心跳记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HeartBeatRecordVO {

    /**
     * 心跳记录 Snowflake 主键。
     */
    @Schema(description = "心跳记录 Snowflake 主键", type = "string", format = "int64")
    @SerializeAsString
    private Long id;

    @Schema(description = "项目路径")
    private String projectPath;

    @Schema(description = "服务器ip")
    private String serverIp;

    @Schema(description = "进程号")
    private Integer processNo;

    @Schema(description = "进程开启时间")
    private Date processStartTime;

    @Schema(description = "心跳当前时间")
    private Date heartBeatTime;


}
