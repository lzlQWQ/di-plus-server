package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 生产制单联动声明。配置由公司自动化服务统一授权与审计。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
public final class MpsPolicies implements AutomationService.Policies {
    /** 关停时不改变生产订单审核流程。 */
    static final Key<Boolean> ENABLED = Key.flag("orderGenMpsEnabled", "生产制单", "生产订单审核时下达制单",
            "客户启用按子款生成制单时按套装组成拆单，其余按款号下达。缺少转单权限或配码无效会撤销本次审核。");
    /** 与旧订单参数 4、5 对应，普通制单继续使用原有编码规则。 */
    static final Key<String> MODE = Key.choice("orderGenMps", "生产制单", "子款制单编号后缀",
            "追加在制单流水号之后，仅适用于自动拆出的子款。",
            List.of(new Option("4", "子款编码"), new Option("5", "组成序号")));
    /** 选择自动审核仍须具有制单审核权限。 */
    static final Key<Boolean> APPROVE = Key.flag("orderGenMpsApprove", "生产制单", "自动审核下达的制单",
            "关闭时只下达草稿。开启时需要制单审核权，任一制单审核失败将整批撤销。").requires(ENABLED);
    /** 客户已启用的子款拆分优先，只有普通款与不拆子款的套装适用分色。 */
    static final Key<Boolean> BY_COLOR = Key.flag("orderGenMpsByColor", "生产制单", "普通制单按款色下达",
            "生产订单审核时每款每色生成一张制单。已按客户设置拆出的子款仍按组成下达，缺少分色权限或颜色时整批回滚。").requires(ENABLED);
    /** 仅对没有既有来源的独立录入开放，人工确认后同步生成两张已审单据。 */
    static final Key<Boolean> REVERSE = Key.flag("mpsGenOrder", "生产制单", "允许制单并生成生产订单",
            "在生产制单中独立录入，手工确认审核两单，沿用生产订单和制单各自的新增、审核及转单权限。每个客户的同一外部单号只能办理一次。");

    /**
     * 向公司配置页登记本组参数 → 由配置服务按字段过滤。
     * @return 本组配置定义
     */
    @Override
    public List<Key<?>> keys() {
        return List.of(ENABLED, MODE, APPROVE, BY_COLOR, REVERSE);
    }
}
