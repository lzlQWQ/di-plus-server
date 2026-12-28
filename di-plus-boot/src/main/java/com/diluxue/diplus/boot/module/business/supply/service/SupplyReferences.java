package com.diluxue.diplus.boot.module.business.supply.service;

import org.apache.commons.lang3.StringUtils;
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

    /** 对外只提供凭证科目，选择及回显均要求来源权限。 */
    public boolean readable(SupplyKind kind) {
        return kind==SupplyKind.Subject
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

    /**
     * 导入先检查来源权限，按批次一次性读取已审科目，不允许调用方直接指定数据库主键。
     * @param needed 本批是否有科目引用
     * @return 完整标签与唯一科目名称到主键的映射，重名项置为零
     */
    public Map<String, Long> subjectIndex(boolean needed) {
        if (!needed) return Map.of();
        return optionIndex(options(SupplyKind.Subject));
    }

    /**
     * 统一处理“编号或类型 · 名称”选项。短名称重名时只接受完整标签。
     * @param options 通过来源权限校验的选项
     * @return 匹配索引，重复名称不会回退成任意一条
     */
    public static Map<String, Long> optionIndex(List<SelectOptionVO> options) {
        Map<String, Long> result = new HashMap<>();
        for (var option : options) {
            String label = option.getLabel();
            result.merge(label, option.getValue(), (a, b) -> Objects.equals(a, b) ? a : 0L);
            int start = label.indexOf(" · ");
            if (start > 0) {
                result.merge(label.substring(start + 3), option.getValue(), (a, b) -> Objects.equals(a, b) ? a : 0L);
            }
        }
        return result;
    }

    /**
     * Excel 仅对显式关联使用“档案:”标识，其他内容按原文字处理。
     * @param text 单元格
     * @return 是否需要校验来源
     */
    public static boolean linked(String text) {
        return StringUtils.startsWith(StringUtils.strip(text), "档案:");
    }

    /**
     * 提取历史文字。对保留前缀使用“文字:”转义，保证旧值往返。
     * @param text 单元格
     * @return 原文字，关联值返回空
     */
    public static String legacyText(String text) {
        String value = StringUtils.stripToNull(text);
        if (linked(value)) return null;
        return StringUtils.removeStart(value, "文字:");
    }

    /**
     * 按已授权的关联 ID 和可见标签生成可回导的单元格。
     * @param id 已有档案关联
     * @param name 可见标签或历史文字
     * @return 关联使用档案前缀，普通文字原样保留
     */
    public static String exportCell(Long id, String name) {
        if (name == null) return null;
        if (id != null) return "档案:" + name;
        return linked(name) || name.startsWith("文字:") ? "文字:" + name : name;
    }

    /**
     * 匹配已授权的唯一选项。出错时仅返回空，交由导入器汇总问题行。
     * @param index 已校验来源的选项
     * @param text 单元格
     * @param tagged 地址及银行用档案前缀，供应商新列直接匹配
     * @return 唯一有效的主键
     */
    public static Long resolve(Map<String, Long> index, String text, boolean tagged) {
        if (StringUtils.isBlank(text) || tagged && !linked(text)) return null;
        String value = text.strip();
        Long id = index.get(tagged ? value.substring("档案:".length()).strip() : value);
        return id != null && id > 0 ? id : null;
    }
}
