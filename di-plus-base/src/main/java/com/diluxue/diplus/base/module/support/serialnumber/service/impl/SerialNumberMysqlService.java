package com.diluxue.diplus.base.module.support.serialnumber.service.impl;

import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberGenerateResultBO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberInfoBO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberLastGenerateBO;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberBaseService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 单据序列号 基于mysql锁实现
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class SerialNumberMysqlService extends SerialNumberBaseService {

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public List<String> generateSerialNumberList(SerialNumberInfoBO serialNumberInfo, int count) {
        // // 获取上次的生成结果
        SerialNumberEntity serialNumberEntity = serialNumberDao.selectForUpdate(serialNumberInfo.getId());
        if (serialNumberEntity == null) {
            throw new BusinessException("cannot found SerialNumber id 数据库不存在:" + serialNumberInfo.getId());
        }
        SerialNumberLastGenerateBO lastGenerateBO = SerialNumberLastGenerateBO
                .builder()
                .lastNumber(serialNumberEntity.getLastNumber())
                .lastTime(serialNumberEntity.getLastTime())
                .id(serialNumberEntity.getId())
                .build();

        // 生成
        SerialNumberGenerateResultBO serialNumberGenerateResult = super.loopNumberList(lastGenerateBO, serialNumberInfo, count);

        // 将生成信息保存的内存和数据库
        lastGenerateBO.setLastNumber(serialNumberGenerateResult.getLastNumber());
        lastGenerateBO.setLastTime(serialNumberGenerateResult.getLastTime());
        serialNumberDao.updateLastNumberAndTime(serialNumberInfo.getId(),
                serialNumberGenerateResult.getLastNumber(),
                serialNumberGenerateResult.getLastTime());

        // 把生成过程保存到数据库里
        super.saveRecord(serialNumberGenerateResult);

        return formatNumberList(serialNumberGenerateResult, serialNumberInfo);
    }

    @Override
    public void initLastGenerateData(List<SerialNumberEntity> serialNumberEntityList) {

    }
}
