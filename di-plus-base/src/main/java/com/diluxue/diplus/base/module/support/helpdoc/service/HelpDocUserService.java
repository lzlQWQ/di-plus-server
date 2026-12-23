package com.diluxue.diplus.base.module.support.helpdoc.service;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocViewRecordQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocDetailVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocViewRecordVO;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户查看  帮助文档
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class HelpDocUserService {
    @Resource
    private ResolvedDataScope.EmployeeNames employeeNames;


    @Resource
    private HelpDocDao helpDocDao;

    /**
     * 手写帮助文档浏览记录 SQL 使用的 Snowflake 主键生成器。
     */
    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;


    /**
     * 查询全部 帮助文档
     *
     * @return
     */
    public List<HelpDocVO> queryAllHelpDocList() {
        return helpDocDao.queryAllHelpDocList();
    }


    /**
     * 查询我的 待查看的 帮助文档清单
     *
     * @return
     */
    public HelpDocDetailVO view(RequestUser requestUser, Long helpDocId) {
        HelpDocEntity helpDocEntity = helpDocDao.selectById(helpDocId);
        if (helpDocEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "帮助文档不存在");
        }

        HelpDocDetailVO helpDocDetailVO = BeanUtil.copy(helpDocEntity, HelpDocDetailVO.class);
        long viewCount = helpDocDao.viewRecordCount(helpDocId, requestUser.getUserId());
        if (viewCount == 0) {
            // 为首次浏览记录生成主键并写入，避免 Mapper XML 依赖数据库自增。
            helpDocDao.insertViewRecord(snowflakeIdGenerator.nextLongId(), helpDocId, requestUser.getUserId(), requestUser.getUserName(), requestUser.getIp(), requestUser.getUserAgent(), 1);
            helpDocDao.updateViewCount(helpDocId, 1, 1);
            helpDocDetailVO.setPageViewCount(helpDocDetailVO.getPageViewCount() + 1);
            helpDocDetailVO.setUserViewCount(helpDocDetailVO.getUserViewCount() + 1);
        } else {
            helpDocDao.updateViewRecord(helpDocId, requestUser.getUserId(), requestUser.getIp(), requestUser.getUserAgent());
            helpDocDao.updateViewCount(helpDocId, 0, 1);
            helpDocDetailVO.setPageViewCount(helpDocDetailVO.getPageViewCount() + 1);
        }

        return helpDocDetailVO;
    }


    /**
     * 分页查询  查看记录
     *
     * @param helpDocViewRecordQueryDTO
     * @return
     */
    public PageResult<HelpDocViewRecordVO> queryViewRecord(HelpDocViewRecordQueryDTO helpDocViewRecordQueryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(helpDocViewRecordQueryDTO);
        List<HelpDocViewRecordVO> noticeViewRecordVOS = helpDocDao.queryViewRecordList(page, helpDocViewRecordQueryDTO, employeeNames.employeeNameScope());
        return PageUtil.convert2PageResult(page, noticeViewRecordVOS);
    }
}
