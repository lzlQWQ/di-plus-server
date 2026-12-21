package com.diluxue.diplus.base.module.support.config.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 配置信息
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class ConfigVO {
    @Schema(description = "主键")
    @SerializeAsString
    private Long id;

    @Schema(description = "参数key")
    private String configKey;

    @Schema(description = "参数的值")
    private String configValue;

    @Schema(description = "参数名称")
    private String configName;

    @Schema(description = "备注")
    private String remark;

    /**
     * 轮播图片文件信息列表，仅用户端首页轮播配置返回，供管理端上传组件回显。
     */
    @Schema(description = "轮播图片文件信息列表")
    private List<FileVO> bannerFiles;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "上次修改时间")
    private LocalDateTime updateTime;
}
