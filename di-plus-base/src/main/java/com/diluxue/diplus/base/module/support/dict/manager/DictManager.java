package com.diluxue.diplus.base.module.support.dict.manager;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.constant.CacheKeyConst;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;


/**
 * 数据字典 缓存
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
public class DictManager {

    /** 往来单位加工类型专管字典编码，禁止通过通用字典入口读写或缓存读取。 */
    public static final String PARTNER_FACTORY_TYPE_DICT_CODE = "partner_factory_type";

    @Resource
    private DictDao dictDao;

    @Resource
    private DictDataDao dictDataDao;

    /**
     * 判断指定字典编码是否属于通用字典隔离的专管目录。
     *
     * <p>执行流程：步骤一 -> 编码为空时返回 false ->
     * 步骤二 -> 去除首尾空白后与专管字典编码常量精确比对并返回结果。</p>
     *
     * @param dictCode 待判断的字典编码
     * @return 命中专管隔离编码返回 {@code true}
     */
    public static boolean isIsolatedDictCode(String dictCode) {
        return dictCode != null && PARTNER_FACTORY_TYPE_DICT_CODE.equals(dictCode.trim());
    }

    /**
     * 获取字典项详情并缓存普通字典结果，专管隔离字典直接返回空且不参与缓存。
     *
     * <p>执行流程：步骤一 -> 命中专管隔离字典编码时直接返回 null ->
     * 步骤二 -> 按字典编码查询有效目录，不存在返回 null ->
     * 步骤三 -> 按目录与项值查询字典项并转为视图返回。</p>
     *
     * @param dictCode  字典编码
     * @param dataValue 字典项值
     * @return 普通字典项视图；专管字典或未命中时返回 {@code null}
     */
    @Cacheable(
            value = CacheKeyConst.Dict.DICT_DATA,
            key = "#dictCode + ':' + #dataValue",
            condition = "!T(com.diluxue.diplus.base.module.support.dict.manager.DictManager).isIsolatedDictCode(#dictCode)"
    )
    public DictDataVO getDictData(String dictCode, String dataValue) {
        // 专管字典仅允许所属业务入口访问，通用字典缓存与直查入口一律隔离返回空
        if (isIsolatedDictCode(dictCode)) {
            return null;
        }
        // 按字典编码读取有效目录，目录不存在时无需继续查项
        DictEntity dictEntity = dictDao.selectByCode(dictCode);
        if (dictEntity == null) {
            return null;
        }

        // 读取目标字典目录下的有效字典项并转换为对外视图对象
        DictDataEntity dictDataEntity = dictDataDao.selectByDictIdAndValue(dictEntity.getId(), dataValue);
        return BeanUtil.copy(dictDataEntity, DictDataVO.class);
    }

}
