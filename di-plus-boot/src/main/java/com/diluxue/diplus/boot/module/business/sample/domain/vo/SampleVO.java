package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.*;

/** 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。 */
public record SampleVO(@JsonValue Map<String,Object> fields) {
    /** 已授权记录及总数。 */
    public record Listing(long total, List<SampleVO> list) {}
}
