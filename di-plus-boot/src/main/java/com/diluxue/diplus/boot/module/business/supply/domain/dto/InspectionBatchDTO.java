package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 一次提交最多五十张独立检验单，每张独立校验动态字段。
 * @param rows 仅允许新增的检验命令，顺序与返回主键对应
 * @author Codex
 * @since 2026/12/28
 */
public record InspectionBatchDTO(@NotNull @Size(min = 1, max = 50) List<@Valid @NotNull Command> rows) {}
