package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 一次提交最多五十张同类检验单或抵扣单，每张独立校验动态字段。
 * @param rows 新增时提交检验内容，审核时仅提交主键和版本，返回主键顺序与请求一致
 * @author Codex
 * @since 2026/12/28
 */
public record InspectionBatchDTO(@NotNull @Size(min = 1, max = 50) List<@Valid @NotNull Command> rows) {}
