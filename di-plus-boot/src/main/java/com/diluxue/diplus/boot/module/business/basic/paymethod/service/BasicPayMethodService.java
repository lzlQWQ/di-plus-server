package com.diluxue.diplus.boot.module.business.basic.paymethod.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodAddDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.query.BasicPayMethodQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO;
import java.util.List;

/**
 * 付款方式服务契约。
 * @author Codex
 * @since 2026/12/29
 */
public interface BasicPayMethodService {

    /** 分页查询付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    PageResult<BasicPayMethodVO> queryPage(BasicPayMethodQueryDTO query);

    /** 查看付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    BasicPayMethodVO queryDetail(Long id);

    /** 新建付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    String create(BasicPayMethodAddDTO input);

    /** 修改付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void update(BasicPayMethodUpdateDTO input);

    /** 删除付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void delete(BasicPayMethodUpdateDTO.Action input);

    /** 选择上级付款方式，越权或版本冲突时拒绝。返回授权结果。 */
    List<BasicPayMethodVO> queryCategories();

    /** 移动付款方式，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void move(BasicPayMethodUpdateDTO.Position input);

    /** 按当前用户的记录范围和字段查看权查询指定主键最近百条操作和时间。 */
    List<BasicPayMethodVO.History> queryHistory(Long id);
}
