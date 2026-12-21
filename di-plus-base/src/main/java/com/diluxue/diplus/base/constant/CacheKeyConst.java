package com.diluxue.diplus.base.constant;

/**
 * 缓存key常量
 *
 * @author lzl
 * @date 2026-08-19
 */
public class CacheKeyConst {

    public static class Dict {

        /**
         * 字典数据缓存名，最终 Redis key 形态为 {项目名}:{环境}:cache:dict-data-cache:{dictCode}:{dataValue}
         */
        public static final String DICT_DATA = "dict-data-cache";

    }

}
