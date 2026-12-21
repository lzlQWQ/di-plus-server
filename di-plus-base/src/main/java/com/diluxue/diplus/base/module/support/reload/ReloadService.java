package com.diluxue.diplus.base.module.support.reload;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.reload.dao.ReloadItemDao;
import com.diluxue.diplus.base.module.support.reload.dao.ReloadResultDao;
import com.diluxue.diplus.base.module.support.reload.domain.dto.ReloadDTO;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadItemEntity;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadItemVO;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadResultVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * reload (内存热加载、钩子等)
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class ReloadService {

    @Resource
    private ReloadItemDao reloadItemDao;

    @Resource
    private ReloadResultDao reloadResultDao;

    /**
     * 查询
     *
     * @return
     */
    public List<ReloadItemVO> query() {
        List<ReloadItemVO> list = reloadItemDao.query();
        return list;
    }

    public List<ReloadResultVO> queryReloadItemResult(String tag) {
        List<ReloadResultVO> reloadResultList = reloadResultDao.query(tag);
        return reloadResultList;
    }


    /**
     * 通过标签更新标识符
     *
     * @param reloadDTO
     * @return
     */
    public String updateByTag(ReloadDTO reloadDTO) {
        ReloadItemEntity reloadItemEntity = reloadItemDao.selectById(reloadDTO.getTag());
        if (null == reloadItemEntity) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        reloadItemEntity.setIdentification(reloadDTO.getIdentification());
        reloadItemEntity.setUpdateTime(LocalDateTime.now());
        reloadItemEntity.setArgs(reloadDTO.getArgs());
        reloadItemDao.updateById(reloadItemEntity);
        return null;
    }
}
