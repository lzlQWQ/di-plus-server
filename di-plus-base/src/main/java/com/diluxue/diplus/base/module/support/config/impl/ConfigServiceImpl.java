package com.diluxue.diplus.base.module.support.config.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.constant.ReloadConst;
import com.diluxue.diplus.base.module.support.config.ConfigDao;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.ConfigEntity;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigAddDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigUpdateDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.query.ConfigQueryDTO;
import com.diluxue.diplus.base.module.support.reload.core.annoation.Reload;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统配置业务类实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class ConfigServiceImpl extends ServiceImpl<ConfigDao, ConfigEntity> implements ConfigService {

    private final ConcurrentHashMap<String, ConfigEntity> CONFIG_CACHE = new ConcurrentHashMap<>();

    @Resource
    private JsonUtil jsonUtil;

    private volatile PageSettings settings = PageSettings.DEFAULT;

    @Override
    public PageSettings pageSettings() {
        return settings;
    }

    /** 保留唯一规范键，避免大小写不同的数据库记录争用同一个缓存。 */
    private void checkPageSettings(String key, String value) {
        if (ConfigKeyEnum.PAGE_SETTINGS.getValue().equalsIgnoreCase(key)) {
            if (!ConfigKeyEnum.PAGE_SETTINGS.getValue().equals(key)) {
                throw new BusinessException("分页设置键必须使用小写 page_settings");
            }
            PageSettings.parse(value, jsonUtil);
        }
    }

    @Override
    @Reload(ReloadConst.CONFIG_RELOAD)
    public void configReload(String param) {
        this.loadConfigCache();
    }

    @PostConstruct
    private synchronized void loadConfigCache() {
        CONFIG_CACHE.clear();
        List<ConfigEntity> entityList = super.baseMapper.selectList(null);
        if (CollectionUtils.isEmpty(entityList)) {
            settings = PageSettings.DEFAULT;
            return;
        }
        entityList.forEach(entity -> this.CONFIG_CACHE.put(entity.getConfigKey().toLowerCase(), entity));
        ConfigEntity saved = CONFIG_CACHE.get(ConfigKeyEnum.PAGE_SETTINGS.getValue());
        settings = saved == null ? PageSettings.DEFAULT : PageSettings.parse(saved.getConfigValue(), jsonUtil);
        log.info("################# 系统配置缓存初始化完毕:{} ###################", CONFIG_CACHE.size());
    }

    private synchronized void refreshConfigCache(Long id) {
        ConfigEntity configEntity = super.baseMapper.selectById(id);
        if (null == configEntity) {
            return;
        }
        this.CONFIG_CACHE.put(configEntity.getConfigKey().toLowerCase(), configEntity);
        if (ConfigKeyEnum.PAGE_SETTINGS.getValue().equals(configEntity.getConfigKey())) {
            settings = PageSettings.parse(configEntity.getConfigValue(), jsonUtil);
        }
    }

    @Override
    public PageResult<ConfigVO> queryConfigPage(ConfigQueryDTO queryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<ConfigEntity> entityList = super.baseMapper.queryPage(page, queryDTO);
        return PageUtil.convert2PageResult(page, entityList, ConfigVO.class);
    }

    @Override
    public ConfigVO getConfig(ConfigKeyEnum configKey) {
        return this.getConfig(configKey.getValue());
    }

    @Override
    public ConfigVO getConfig(String configKey) {
        if (StrUtil.isBlank(configKey)) {
            return null;
        }
        ConfigEntity entity = this.CONFIG_CACHE.get(configKey.toLowerCase());
        return BeanUtil.copy(entity, ConfigVO.class);
    }

    @Override
    public String getConfigValue(ConfigKeyEnum configKey) {
        ConfigVO config = this.getConfig(configKey);
        return config == null ? null : config.getConfigValue();
    }

    @Override
    public <T> T getConfigValue2Obj(ConfigKeyEnum configKey, Class<T> clazz) {
        String configValue = this.getConfigValue(configKey);
        return jsonUtil.fromJson(configValue, clazz);
    }

    @Override
    public String add(ConfigAddDTO configAddDTO) {
        checkPageSettings(configAddDTO.getConfigKey(), configAddDTO.getConfigValue());
        ConfigEntity entity = super.baseMapper.selectByKey(configAddDTO.getConfigKey());
        if (null != entity) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "编码已存在");
        }
        entity = BeanUtil.copy(configAddDTO, ConfigEntity.class);
        super.baseMapper.insert(entity);
        this.refreshConfigCache(entity.getId());
        return entity.getId().toString();
    }

    @Override
    public String updateConfig(ConfigUpdateDTO updateDTO) {
        Long id = updateDTO.getId();
        ConfigEntity entity = super.baseMapper.selectById(id);
        if (null == entity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        checkPageSettings(updateDTO.getConfigKey(), updateDTO.getConfigValue());
        String pageKey = ConfigKeyEnum.PAGE_SETTINGS.getValue();
        if (pageKey.equals(entity.getConfigKey()) != pageKey.equals(updateDTO.getConfigKey())) {
            throw new BusinessException("分页设置不能与普通参数互相改名");
        }
        ConfigEntity alreadyEntity = super.baseMapper.selectByKey(updateDTO.getConfigKey());
        if (null != alreadyEntity && !Objects.equals(id, alreadyEntity.getId())) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "编码已存在");
        }
        String oldKey = entity.getConfigKey();
        entity = BeanUtil.copy(updateDTO, ConfigEntity.class);
        super.baseMapper.updateById(entity);
        if (oldKey != null && !oldKey.equalsIgnoreCase(updateDTO.getConfigKey())) {
            this.CONFIG_CACHE.remove(oldKey.toLowerCase());
        }
        this.refreshConfigCache(id);
        return null;
    }

    @Override
    public String updateValueByKey(ConfigKeyEnum key, String value) {
        ConfigVO config = this.getConfig(key);
        if (null == config) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        ConfigUpdateDTO updateDTO = new ConfigUpdateDTO();
        updateDTO.setId(config.getId());
        updateDTO.setConfigKey(config.getConfigKey());
        updateDTO.setConfigName(config.getConfigName());
        updateDTO.setConfigValue(value);
        updateDTO.setRemark(config.getRemark());
        return this.updateConfig(updateDTO);
    }
}
