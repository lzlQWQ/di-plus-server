package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.*;

/** 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。 */
public record SampleVO(@JsonValue Map<String,Object> fields) {
    /** 专用历史仅返回操作和发生时间，不透出单号、人员和单据内容。 */
    public record History(java.time.LocalDateTime occurTime,String operation) {}
}
