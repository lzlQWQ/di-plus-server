package com.diluxue.diplus.base.module.support.apiencrypt.service;

/**
 * 接口加密、解密 Service
 *
 * @author lzl
 * @date 2026-08-19
 */

public interface ApiEncryptService {

    /**
     * 解密
     * @param data
     * @return
     */
    String decrypt(String data);

    /**
     * 加密
     *
     * @param data
     * @return
     */
    String encrypt(String data);

}
