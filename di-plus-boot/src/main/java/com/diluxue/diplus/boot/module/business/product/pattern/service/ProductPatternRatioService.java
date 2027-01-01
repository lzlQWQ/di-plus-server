package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternRatioVO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单版尺码比，服务端复用原单状态、主档锁和版单审计，不改动部位尺寸、工艺或报价单耗。
 * @author Codex
 * @since 2027/01/01
 */
@Service
@RequiredArgsConstructor
public class ProductPatternRatioService {
    private final ProductPatternService owner;
    private final ProductPatternDao dao;
    private final ProductItemDao items;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeResolver resolver;

    /** 读取已授权原单和本款尺码，在保存时锁定两侧及系数行，预览不写入。 */
    private ProductPatternRatios load(Long id, Integer expected, Integer itemVersion,
                                      boolean editing, boolean upload, boolean lock) {
        // 导入文件、纠错和真正写入必须带两份版本，防止空参数使写操作退化为只读加载。
        if ((upload || lock) && (expected == null || expected < 0 || itemVersion == null || itemVersion < 0)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请读取最新的版单和款号版本");
        }
        // 先核身份、字段、版单与实际来源，再核两侧版本，不接受用户另传款号。
        var pattern = owner.ratioRecord(id, lock ? expected : null, editing, upload);
        // 仅按已核原版的所属款号取明细，不从文件猜测。
        var item = owner.ratioItem(pattern, editing, lock);
        if ((upload || lock) && (!Objects.equals(pattern.getVersion(), expected)
                || !Objects.equals(item.getVersion(), itemVersion))) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "版单或款号已变化，请重新读取");
        }
        // 只在已核范围内按本款主键加载全部未删除尺码。写入时款号锁阻断并发删换。
        var sizes = items.readSizes(item.getId(), false, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
        // 预览、查询仅取有效系数，真正写入时连同历史键一并锁定。
        return new ProductPatternRatios(pattern, item, sizes, dao.ratioRows(pattern.getId(), lock));
    }

    /**
     * 执行流程：查询原版与本款尺码 -> 返回已保存值和可选空行 -> 单独过滤合计。
     * @param id 版单主键
     * @return 本次授权可见的真实本款尺码和系数
     */
    @Transactional(readOnly = true)
    public ProductPatternRatioVO detail(Long id) {
        // 只读入口不要求修改权限或草稿状态。
        return load(id, null, null, false, false, false).view(design, fields.canView("productPattern", "ratioTotal"));
    }

    /** 复用独立读取鉴权和稳定行键，空白候选不进入动态列工作簿。 */
    @Transactional(readOnly = true)
    public ProductPatternVO sheet(Long id, boolean editing) {
        // 原工作簿路由不能替代独立尺码比读取权，编辑预览另核原版与列修改权。
        RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}/size-ratios");
        // 动态工作簿沿用主单范围校验，不需要读取系数合计。
        var section = load(id, null, null, editing, false, false).view(design, false);
        // 仅构造工作簿所需的父键、版本和已存在行，其他分组不会被误投影。
        var result = new ProductPatternVO();
        result.setId(section.id());
        result.setVersion(section.version());
        result.setSizeRatios(section.rows().stream().filter(row -> row.getId() != null).toList());
        return result;
    }

    /** 读取本次导入的既定版单、版号、版次和本款尺码映射，模板和两轮校验共用。 */
    @Transactional(readOnly = true)
    public ProductPatternRatios importSource(Long id, Integer version, Integer itemVersion) {
        // 不持有跨请求锁，真正保存时再按同一版本锁定和复核。
        return load(id, version, itemVersion, true, true, false);
    }

    /** 锁定并复核全部行后一次写入，版本或扩展字段失败使整批回滚。 */
    private Long apply(Long id, ProductPatternRatioDTO input, boolean importing) {
        // 不允许内部调用用空版本绕开锁和权限。
        if (input == null) throw new BusinessException(UserErrorCode.PARAM_ERROR, "请填写尺码比");
        // 锁顺序为版单、款号、系数。导入也不得信任预检的已通过状态。
        var book = load(id, input.version(), input.itemVersion(), true, importing, true);
        // 仅以当前会话通过的实际修改刷新版单版本，重复提交同值不制造历史。
        RequestUtil.verifyCurrentSession();
        if (book.apply(dao, design, input.rows())) owner.updateRatioVersion(book.pattern);
        return book.pattern.getId();
    }

    /**
     * 执行流程：核准待修改的版单与款码 -> 逐项登记或显式清除 -> 保存同版独立动态列并记录审计。
     * @param id 目标版单主键
     * @param input 两侧版本及本次变更行
     * @return 更新的版单主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "保存版单尺码比")
    public Long save(Long id, ProductPatternRatioDTO input) {
        // 手工维护允许明确清除已存系数或仅修改已授权的动态列。
        return apply(id, input, false);
    }

    /**
     * 执行流程：整批导入合法输入 -> 排除删除和扩展列 -> 重验资格和版本 -> 在同一事务中落库。
     * @param id 预先选择的版单
     * @param version 下载或上传前读取的原单版本
     * @param itemVersion 本次读取的本款版本
     * @param prepared 导入器从本款唯一编码映射得到的真实行键
     * @return 原版单主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "导入版单尺码比")
    public Long saveImported(Long id, Integer version, Integer itemVersion, List<ProductPatternRatioDTO.Row> prepared) {
        // Excel 不能通过空值删除已有行，也不能覆盖未获授权的明细扩展。
        if (prepared == null || prepared.stream().anyMatch(row -> row == null || Boolean.TRUE.equals(row.remove())
                || row.rowExtensions() != null)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "尺码比导入内容不正确");
        }
        // 从公共导入组件跨 Bean 进入唯一的事务和审计边界。
        return apply(id, new ProductPatternRatioDTO(version, itemVersion, prepared), true);
    }
}
