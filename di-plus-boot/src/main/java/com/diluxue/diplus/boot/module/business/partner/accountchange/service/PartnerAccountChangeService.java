package com.diluxue.diplus.boot.module.business.partner.accountchange.service;

import java.util.List;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.query.PartnerAccountChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO;

/**
 * 收款账户变更服务契约。
 * @author Codex
 * @since 2026/12/29
 */
public interface PartnerAccountChangeService {

    /** 分页查询收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    PageResult<PartnerAccountChangeVO> queryPage(PartnerAccountChangeQueryDTO query);

    /** 查看收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    PartnerAccountChangeVO queryDetail(Long id);

    /** 新建收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。返回授权结果。 */
    String create(PartnerAccountChangeAddDTO input);

    /** 修改收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void update(PartnerAccountChangeUpdateDTO input);

    /** 删除收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void delete(PartnerAccountChangeUpdateDTO.Action input);

    /** 审核收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void approve(PartnerAccountChangeUpdateDTO.Action input);

    /** 撤审收款账户变更，越权或版本冲突时拒绝。输入为定位与业务参数。 */
    void revoke(PartnerAccountChangeUpdateDTO.Action input);

    /** 按当前用户的记录范围和字段查看权查询指定主键最近百条操作和时间。 */
    List<PartnerAccountChangeVO.History> queryHistory(Long id);
}
