package com.diluxue.diplus.base.module.support.config;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.config.domain.ConfigEntity;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigAddDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigUpdateDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.query.ConfigQueryDTO;

/**
 * 系统配置业务类。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface ConfigService extends IService<ConfigEntity> {

    void configReload(String param);

    /** 当前生效的分页设置。 */
    PageSettings pageSettings();

    PageResult<ConfigVO> queryConfigPage(ConfigQueryDTO queryDTO);

    ConfigVO getConfig(ConfigKeyEnum configKey);

    ConfigVO getConfig(String configKey);

    String getConfigValue(ConfigKeyEnum configKey);

    <T> T getConfigValue2Obj(ConfigKeyEnum configKey, Class<T> clazz);

    String add(ConfigAddDTO configAddDTO);

    String updateConfig(ConfigUpdateDTO updateDTO);

    String updateValueByKey(ConfigKeyEnum key, String value);
}
