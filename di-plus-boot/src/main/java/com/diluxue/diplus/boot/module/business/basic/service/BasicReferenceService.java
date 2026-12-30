package com.diluxue.diplus.boot.module.business.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicAgreementEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicAgreementService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicCapacityService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractPartyService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractTitleService;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import com.diluxue.diplus.boot.module.business.basic.freight.service.BasicFreightService;
import com.diluxue.diplus.boot.module.business.basic.paymethod.dao.BasicPayMethodDao;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import com.diluxue.diplus.boot.module.business.basic.purpose.dao.BasicPurposeDao;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * 为基础资料引用提供原档可见主键。托盘另由托盘业务复核仓库及档案双重范围。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BasicReferenceService implements PageRecords.ReferenceSource {
    private final BasicAgreementService agreements;
    private final BasicCapacityService capacities;
    private final BasicContractPartyService parties;
    private final BasicContractTitleService titles;
    private final BasicFreightService freight;
    private final BasicPayMethodDao methods;
    private final BasicPurposeDao purposes;
    private final BasicTradeService trade;
    private final DataScopeOperations scopes;

    /** 仅登记原业务具有独立查询入口的档案 -> 固定来源与实体的映射。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 其他模块不能借用基础资料的查询规则。
        return Set.of(PageModule.basicAgreement, PageModule.basicCapacity, PageModule.basicContractParty,
                PageModule.basicContractTitle, PageModule.basicFreight, PageModule.basicPayMethod,
                PageModule.basicPurpose, PageModule.basicTrade);
    }

    /**
     * 公用入口已核对模块查询权和字段权 -> 拒绝未登记来源，空集合直接返回 ->
     * 按原档详情范围和逻辑删除条件筛选本批主键，仅返回交集。
     *
     * @param module 已通过查询权限检查的来源
     * @param ids 本批真实主键，不接受编码或其他档案的关联键
     * @return 当前身份可读取的本地档案主键
     * @throws BusinessException 请求不属于本服务的来源时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 空批次也先确认来源，禁止从未知资源退化成无范围查询。
        if (module == null || !referenceModules().contains(module)) {
            // 不记录来源行及传入的具体业务数据。
            log.error("基础资料 - 引用来源未登记, module: {}", module);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 控制日志只记录批次大小，空批次仅供公共层取得列定义。
        log.info("基础资料 - 复核引用范围, size: {}", ids.size());
        if (ids.isEmpty()) return List.of();
        // 协议和产能与各自详情保持一致，不能借列表关联查看获得原单范围以外的值。
        return switch (module) {
            case basicAgreement -> keys(BasicAgreementEntity.class, BasicAgreementEntity::getId, ids,
                    q -> agreements.list(scopes.query(q, DataScopeTypeEnum.BASIC_AGREEMENT, BasicAgreementEntity::getDepartmentId)));
            case basicCapacity -> keys(BasicCapacityEntity.class, BasicCapacityEntity::getId, ids,
                    q -> capacities.list(scopes.query(q, DataScopeTypeEnum.BASIC_CAPACITY, BasicCapacityEntity::getDepartmentId)));
            // 下列主档的原详情无部门范围，仍按本表真实主键和逻辑删除状态取交集。
            case basicContractParty -> keys(BasicContractPartyEntity.class, BasicContractPartyEntity::getId, ids, parties::list);
            case basicContractTitle -> keys(BasicContractTitleEntity.class, BasicContractTitleEntity::getId, ids, titles::list);
            case basicFreight -> keys(BasicFreightEntity.class, BasicFreightEntity::getId, ids, freight::list);
            case basicTrade -> keys(BasicTradeEntity.class, BasicTradeEntity::getId, ids, trade::list);
            // 付款方式和结算用途接口不暴露通用查询，只通过本域实体映射器取主键。
            case basicPayMethod -> keys(BasicPayMethodEntity.class, BasicPayMethodEntity::getId, ids, methods::selectList);
            case basicPurpose -> keys(BasicPurposeEntity.class, BasicPurposeEntity::getId, ids, purposes::selectList);
            default -> throw new BusinessException(UserErrorCode.NO_PERMISSION);
        };
    }

    /**
     * 限制实体和主键投影 -> 将本批条件交给所选原档范围 -> 只取主键。
     *
     * @param type 业务静态指定的实体类
     * @param key 该实体的主键访问器
     * @param ids 经过公共层限量的非空本地键
     * @param select 与原详情一致的领域范围查询
     * @return 未删除且在本次查询范围内的实体键
     */
    private <T> List<Long> keys(Class<T> type, SFunction<T, Long> key, List<Long> ids,
                                Function<LambdaQueryWrapper<T>, List<T>> select) {
        // 全部条件绑定到一条查询，不回传档案内容或关联对象。
        return select.apply(Wrappers.lambdaQuery(type).select(key).in(key, ids)).stream().map(key).toList();
    }
}
