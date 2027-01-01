package com.diluxue.diplus.boot.module.business.cost.domain.bo;

import java.util.List;

/**
 * 已确认修订及其已审分摊依据。保留十进制原值，历史不按当前分摊或工资重算。
 * @param quantity 原核算制单件数
 * @param baseAmount 原确认成本
 * @param sources 同一制单、修订的分摊项目，按分摊单主键升序
 * @author DiPlus
 * @since 2027/01/01
 */
public record CostClosureBO(String quantity, String baseAmount, List<Source> sources) {
    /**
     * 单个分摊项目归集时的实际依据。人员、工资金额和其他制单不进入归集记录。
     * @param shareId 分摊单
     * @param projectId 制造项目
     * @param version 分摊单版本
     * @param number 分摊单号
     * @param date 归属日期
     * @param status 采集时审核或结转状态
     * @param allocated 仅该制单分得的本币金额
     * @param wageId 可选工资来源
     * @param wageVersion 原工资版本
     */
    public record Source(Long shareId, Long projectId, Integer version, String number, String date,
                         String status, String allocated, Long wageId, Integer wageVersion) {}
}
