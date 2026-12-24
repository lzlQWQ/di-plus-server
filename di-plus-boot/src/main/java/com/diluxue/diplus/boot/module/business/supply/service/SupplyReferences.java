package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 客户等外部模块只可选用已审核的共享档案，历史停用值可回显。 */
@Service
@RequiredArgsConstructor
public class SupplyReferences {
    private final SupplyDao dao;
    private final FieldAccess fields;
    private final org.springframework.beans.factory.ObjectProvider<SupplyService> documents;

    public Long createFinished(Long customer,String name,boolean create,Long existing) {
        SupplyService.check(existing==null,"已有默认仓库，不能同时自动创建成品仓");
        return documents.getObject().finishedWarehouse(customer,name,create);
    }

    public boolean readable(SupplyKind kind) {
        return (kind==SupplyKind.Warehouse || kind==SupplyKind.Subject)
                && SupplyService.allowed(kind.permission+"query")
                && fields.canView(kind.resource,"name") && fields.canView(kind.resource,"number")
                && fields.canView(kind.resource,"status");
    }

    public void verify(SupplyKind kind,Long id) {
        SupplyService.require(readable(kind));
        if (id==null) return;
        SupplyService.check(dao.selectOne(Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getKind,kind.name()).eq(SupplyRecord::getId,id)
                .eq(SupplyRecord::getStatus,"APPROVED").last("FOR SHARE"))!=null,"请重新选择已审核的"+kind.title);
    }

    public Map<Long,String> labels(SupplyKind kind,Set<Long> ids) {
        if (ids.isEmpty() || !readable(kind)) return Map.of();
        return dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).in(SupplyRecord::getId,ids)
                .eq(SupplyRecord::getKind,kind.name()).in(SupplyRecord::getStatus,"APPROVED","DISABLED"))
                .stream().collect(Collectors.toMap(SupplyRecord::getId,SupplyService::label));
    }

    public List<SelectOptionVO> options(SupplyKind kind) {
        SupplyService.require(readable(kind));
        return dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,kind.name())
                .eq(SupplyRecord::getStatus,"APPROVED").orderByAsc(SupplyRecord::getName))
                .stream().map(r->new SelectOptionVO(r.id,SupplyService.label(r))).toList();
    }
}
