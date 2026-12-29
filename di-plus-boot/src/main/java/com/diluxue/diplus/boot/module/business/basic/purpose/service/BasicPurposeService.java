package com.diluxue.diplus.boot.module.business.basic.purpose.service;

import java.util.List;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.query.BasicPurposeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO;

/**
 * 结算用途服务契约。
 * @author Codex
 * @since 2026/12/29
 */
public interface BasicPurposeService {

    /** 分页查询结算用途，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    PageResult<BasicPurposeVO> queryPage(BasicPurposeQueryDTO query);

    /** 查看结算用途，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    BasicPurposeVO queryDetail(Long id);

    /** 新建结算用途，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    String create(BasicPurposeAddDTO input);

    /** 修改结算用途，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void update(BasicPurposeUpdateDTO input);

    /** 删除结算用途，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void delete(BasicPurposeUpdateDTO.Action input);

    /** 按当前用户的记录范围和字段查看权查询指定主键最近百条操作和时间。 */
    List<BasicPurposeVO.History> queryHistory(Long id);
}
