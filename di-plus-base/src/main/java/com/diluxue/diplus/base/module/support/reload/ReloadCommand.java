package com.diluxue.diplus.base.module.support.reload;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.reload.core.AbstractReloadCommand;
import com.diluxue.diplus.base.module.support.reload.core.domain.ReloadItem;
import com.diluxue.diplus.base.module.support.reload.core.domain.ReloadResult;
import com.diluxue.diplus.base.module.support.reload.dao.ReloadItemDao;
import com.diluxue.diplus.base.module.support.reload.dao.ReloadResultDao;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadItemEntity;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadResultEntity;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * reload 操作
 *
 * @author lzl
 * @date 2026-08-19
 */
@Component
public class ReloadCommand extends AbstractReloadCommand {

    @Resource
    private ReloadItemDao reloadItemDao;

    @Resource
    private ReloadResultDao reloadResultDao;

    /**
     * 读取数据库中Reload项
     *
     * @return List<ReloadItem>
     */
    @Override
    public List<ReloadItem> readReloadItem() {
        List<ReloadItemEntity> reloadItemEntityList = reloadItemDao.selectList(null);
        return BeanUtil.copyList(reloadItemEntityList, ReloadItem.class);
    }


    /**
     * 保存reload结果
     *
     * @param reloadResult
     */
    @Override
    public void handleReloadResult(ReloadResult reloadResult) {
        ReloadResultEntity reloadResultEntity = BeanUtil.copy(reloadResult, ReloadResultEntity.class);
        reloadResultDao.insert(reloadResultEntity);
    }
}
