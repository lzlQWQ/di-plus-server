package com.diluxue.diplus.base.module.support.serialnumber.service.impl;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberGenerateResultBO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberInfoBO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberLastGenerateBO;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberBaseService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单据序列号 基于内存锁实现
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class SerialNumberInternService extends SerialNumberBaseService {

    /**
     * 按照单号 id 进行锁
     */
    private static final Interner<Integer> POOL = Interners.newStrongInterner();


    private ConcurrentHashMap<Integer, SerialNumberLastGenerateBO> serialNumberLastGenerateMap = new ConcurrentHashMap<>();

    @Override
    public void initLastGenerateData(List<SerialNumberEntity> serialNumberEntityList) {
        if (serialNumberEntityList == null) {
            return;
        }

        for (SerialNumberEntity serialNumberEntity : serialNumberEntityList) {
            SerialNumberLastGenerateBO lastGenerateBO = SerialNumberLastGenerateBO
                    .builder()
                    .id(serialNumberEntity.getId())
                    .lastNumber(serialNumberEntity.getLastNumber())
                    .lastTime(serialNumberEntity.getLastTime())
                    .build();
            serialNumberLastGenerateMap.put(serialNumberEntity.getId(), lastGenerateBO);
        }
    }

    @Override
    public List<String> generateSerialNumberList(SerialNumberInfoBO serialNumberInfo, int count) {
        SerialNumberGenerateResultBO serialNumberGenerateResult = null;
        synchronized (POOL.intern(serialNumberInfo.getId())) {

            // 获取上次的生成结果
            SerialNumberLastGenerateBO lastGenerateBO = serialNumberLastGenerateMap.get(serialNumberInfo.getId());

            // 生成
            serialNumberGenerateResult = super.loopNumberList(lastGenerateBO, serialNumberInfo, count);

            // 将生成信息保存的内存和数据库
            lastGenerateBO.setLastNumber(serialNumberGenerateResult.getLastNumber());
            lastGenerateBO.setLastTime(serialNumberGenerateResult.getLastTime());
            serialNumberDao.updateLastNumberAndTime(serialNumberInfo.getId(),
                    serialNumberGenerateResult.getLastNumber(),
                    serialNumberGenerateResult.getLastTime());

            // 把生成过程保存到数据库里
            super.saveRecord(serialNumberGenerateResult);
        }

        return formatNumberList(serialNumberGenerateResult, serialNumberInfo);
    }


}
