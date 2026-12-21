package com.diluxue.diplus.boot.module.system.datascope.service;

import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeAndViewTypeVO;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeDTO;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeViewTypeVO;
import com.google.common.collect.Lists;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * 数据范围元数据服务。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@RequiredArgsConstructor
public class DataScopeService {

    public List<DataScopeAndViewTypeVO> dataScopeList() {
        List<DataScopeDTO> dataScopeList = this.getDataScopeType();
        List<DataScopeAndViewTypeVO> dataScopeAndTypeList = BeanUtil.copyList(dataScopeList, DataScopeAndViewTypeVO.class);
        List<DataScopeViewTypeVO> typeList = this.getViewType();
        dataScopeAndTypeList.forEach(e -> e.setViewTypeList(BeanUtil.copyList(typeList, DataScopeViewTypeVO.class)));
        return dataScopeAndTypeList;
    }

    public List<DataScopeViewTypeVO> getViewType() {
        List<DataScopeViewTypeVO> viewTypeList = Lists.newArrayList();
        for (DataScopeViewTypeEnum viewTypeEnum : DataScopeViewTypeEnum.values()) {
            viewTypeList.add(DataScopeViewTypeVO.builder()
                    .viewType(viewTypeEnum.getValue())
                    .viewTypeLevel(viewTypeEnum.getLevel())
                    .viewTypeName(viewTypeEnum.getDesc())
                    .build());
        }
        viewTypeList.sort(Comparator.comparing(DataScopeViewTypeVO::getViewTypeLevel));
        return viewTypeList;
    }

    public List<DataScopeDTO> getDataScopeType() {
        List<DataScopeDTO> dataScopeTypeList = Lists.newArrayList();
        for (DataScopeTypeEnum typeEnum : DataScopeTypeEnum.values()) {
            dataScopeTypeList.add(DataScopeDTO.builder()
                    .dataScopeType(typeEnum.getValue())
                    .dataScopeTypeDesc(typeEnum.getDesc())
                    .dataScopeTypeName(typeEnum.getName())
                    .dataScopeTypeSort(typeEnum.getSort())
                    .build());
        }
        dataScopeTypeList.sort(Comparator.comparing(DataScopeDTO::getDataScopeTypeSort));
        return dataScopeTypeList;
    }
}
