package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.swagger.ApiOperationCustomizer;
import com.diluxue.diplus.base.config.SystemEnvironmentConfig;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import java.util.*;

/** 复用开发环境的 Springdoc 开关和 DTO，只发布已登记的业务操作和有效路径组合。 */
@Configuration
@Conditional(SystemEnvironmentConfig.class)
public class OpenSpecification {
    @Bean
    public GroupedOpenApi openPlatformApi(OpenRoutes routes) {
        return GroupedOpenApi.builder().group("open-platform")
                .packagesToScan("com.diluxue.diplus.boot.module.business")
                .addOperationCustomizer(new ApiOperationCustomizer())
                .addOpenApiCustomizer(spec -> {
                    spec.setInfo(new Info().title("DiPlus 开放平台").version("1.0")
                            .description("每次请求携带新请求 ID。先检查 HTTP 状态，再检查业务 code 是否为 0。"
                                    + "接口默认关闭，需同时具备应用授权、专用账号权限和相应记录范围。"));
                    Map<String,SecurityScheme> schemes = new LinkedHashMap<>();
                    for (String header : List.of("X-App-Id","X-App-Key")) {
                        schemes.put(header,new SecurityScheme().name(header).type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER));
                    }
                    spec.getComponents().setSecuritySchemes(schemes);
                    spec.setSecurity(List.of(new SecurityRequirement().addList("X-App-Id").addList("X-App-Key")));
                    var registered = routes.catalog();
                    spec.getPaths().entrySet().removeIf(entry -> {
                        var path = entry.getKey();
                        var item = entry.getValue();
                        item.readOperationsMap().forEach((verb,operation) -> {
                            String key = verb.name()+" "+path;
                            var grants = registered.stream().filter(r -> key.equals(r.key()) ||
                                    path.startsWith("/admin/supply/") && key.equals(r.key()
                                            .replaceFirst("/supply/[^/]+","/supply/{kind}")
                                            .replaceFirst("/transitions/[^/]+","/transitions/{transition}"))).toList();
                            if (grants.isEmpty()) {
                                item.operation(verb,null);
                                return;
                            }
                            operation.setSecurity(null);
                            operation.addExtension("x-open-grants",grants);
                            operation.addParametersItem(new HeaderParameter().name("X-Request-Id").required(true)
                                    .description("应用内唯一，不可重放").schema(new StringSchema().pattern("^[A-Za-z0-9._-]{1,64}$")));
                            operation.addParametersItem(new HeaderParameter().name("X-Act-As").required(false)
                                    .description("可选人员主键。未在代办名单时按应用执行").schema(new StringSchema()));
                            if (path.startsWith("/admin/supply/") && path.endsWith("/{kind}")) {
                                Map<String,Object> schema = new LinkedHashMap<>();
                                for (var k : SupplyKind.values()) schema.put(k.name(),Map.of(
                                        "name",k.title,"values",k.inputs,"required",k.required));
                                operation.addExtension("x-supply-fields",schema);
                            }
                        });
                        return item.readOperations().isEmpty();
                    });
                }).build();
    }
}