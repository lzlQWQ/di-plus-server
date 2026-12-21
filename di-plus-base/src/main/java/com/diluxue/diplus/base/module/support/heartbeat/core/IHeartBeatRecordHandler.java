package com.diluxue.diplus.base.module.support.heartbeat.core;

/**
 * 心跳处理接口
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface IHeartBeatRecordHandler {

    /**
     * 心跳日志处理方法
     *
     * @param heartBeatRecord
     */
    void handler(HeartBeatRecord heartBeatRecord);
}
