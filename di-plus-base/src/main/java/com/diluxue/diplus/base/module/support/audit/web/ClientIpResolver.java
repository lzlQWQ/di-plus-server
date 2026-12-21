package com.diluxue.diplus.base.module.support.audit.web;

import jakarta.servlet.http.HttpServletRequest;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 基于受信代理 CIDR 解析真实客户端地址。
 *
 * <p>只有连接来源命中受信代理范围时才读取转发头；直连请求始终使用连接地址，避免客户端
 * 伪造 {@code X-Forwarded-For}。解析失败或链路超过上限时会降级为连接地址。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
public class ClientIpResolver {

    /** 转发链允许的最大地址数量，避免恶意头造成过大审计载荷。 */
    private static final int MAX_CHAIN_SIZE = 32;
    /** 单个请求头允许的最大字符数。 */
    private static final int MAX_HEADER_LENGTH = 2000;

    private final List<CidrBlock> trustedProxies;

    /**
     * 使用受信代理 CIDR 初始化解析器。
     *
     * @param trustedProxyCidrs 受信代理网段，空集合表示不信任任何转发头
     */
    public ClientIpResolver(Collection<String> trustedProxyCidrs) {
        List<CidrBlock> blocks = new ArrayList<>();
        if (trustedProxyCidrs != null) {
            for (String cidr : trustedProxyCidrs) {
                CidrBlock block = CidrBlock.parse(cidr);
                if (block != null) {
                    blocks.add(block);
                }
            }
        }
        this.trustedProxies = List.copyOf(blocks);
    }

    /**
     * 使用空受信列表创建解析器，适用于未配置反向代理的直连环境。
     *
     * @return 直连模式解析器
     */
    public static ClientIpResolver directOnly() {
        return new ClientIpResolver(List.of());
    }

    /**
     * 解析请求的客户端地址和经校验的地址链。
     *
     * <p>执行流程：读取连接来源 -> 判断是否为受信代理 -> 受信时按 Forwarded/XFF/Real-IP
     * 顺序解析 -> 校验地址、重复项和长度 -> 返回最左侧非代理地址及链路。</p>
     *
     * @param request 当前 HTTP 请求
     * @return 地址解析结果
     */
    public ClientIpResolution resolve(HttpServletRequest request) {
        String remoteAddress = normalizeAddress(request == null ? null : request.getRemoteAddr());
        if (remoteAddress == null) {
            return new ClientIpResolution(null, null, false, true);
        }
        if (!isTrusted(remoteAddress)) {
            return new ClientIpResolution(remoteAddress, remoteAddress, false, false);
        }

        List<String> chain = new ArrayList<>();
        boolean invalid = false;
        String forwarded = request.getHeader("Forwarded");
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            invalid = appendHeader(chain, forwarded, true);
        } else if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            invalid = appendHeader(chain, xForwardedFor, false);
        } else {
            String realIp = normalizeAddress(request.getHeader("X-Real-IP"));
            if (realIp != null) {
                chain.add(realIp);
            } else if (request.getHeader("X-Real-IP") != null) {
                invalid = true;
            }
        }
        chain.add(remoteAddress);
        if (chain.size() > MAX_CHAIN_SIZE || hasDuplicate(chain)) {
            return new ClientIpResolution(remoteAddress, remoteAddress, true, true);
        }

        String clientIp = chain.stream().filter(address -> !isTrusted(address)).findFirst().orElse(remoteAddress);
        return new ClientIpResolution(clientIp, String.join(",", chain), true, invalid);
    }

    /**
     * 判断地址是否属于受信代理范围。
     *
     * @param address 待判断地址
     * @return 是否受信
     */
    public boolean isTrusted(String address) {
        InetAddress inetAddress = parseAddress(address);
        return inetAddress != null && trustedProxies.stream().anyMatch(block -> block.contains(inetAddress));
    }

    private boolean appendHeader(List<String> chain, String header, boolean forwardedSyntax) {
        if (header == null || header.isBlank()) {
            return false;
        }
        if (header.length() > MAX_HEADER_LENGTH) {
            return true;
        }
        boolean invalid = false;
        String[] entries = header.split(",");
        for (String entry : entries) {
            String token = forwardedSyntax ? extractForwardedFor(entry) : entry.trim();
            String address = normalizeAddress(token);
            if (address == null) {
                invalid = true;
                continue;
            }
            chain.add(address);
        }
        return invalid;
    }

    private String extractForwardedFor(String entry) {
        for (String parameter : entry.split(";")) {
            String trimmed = parameter.trim();
            if (trimmed.toLowerCase(Locale.ROOT).startsWith("for=")) {
                return trimmed.substring(4).trim();
            }
        }
        return null;
    }

    private boolean hasDuplicate(List<String> chain) {
        return chain.size() != new HashSet<>(chain).size();
    }

    private static String normalizeAddress(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().replace("\"", "");
        if (value.startsWith("[")) {
            int closingBracket = value.indexOf(']');
            if (closingBracket <= 1) {
                return null;
            }
            value = value.substring(1, closingBracket);
        } else if (value.indexOf(':') > 0 && value.indexOf(':') == value.lastIndexOf(':')) {
            int portSeparator = value.lastIndexOf(':');
            String port = value.substring(portSeparator + 1);
            if (port.chars().allMatch(Character::isDigit)) {
                value = value.substring(0, portSeparator);
            }
        }
        InetAddress address = parseAddress(value);
        return address == null ? null : address.getHostAddress();
    }

    private static InetAddress parseAddress(String value) {
        if (value == null || value.isBlank() || value.contains("/") || value.contains(" ")
                || !value.matches("[0-9A-Fa-f:.%]+")) {
            return null;
        }
        try {
            return InetAddress.getByName(value);
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    /**
     * 真实 IP 解析结果。
     *
     * @param clientIp 解析后的客户端地址
     * @param ipChain 校验后的地址链
     * @param trustedProxy 是否由受信代理转发
     * @param invalidHeader 是否发现非法或超长头
     */
    public record ClientIpResolution(String clientIp, String ipChain, boolean trustedProxy, boolean invalidHeader) {
    }

    private record CidrBlock(InetAddress network, BigInteger mask) {

        private static CidrBlock parse(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String[] parts = value.trim().split("/", 2);
            InetAddress address = parseAddress(parts[0]);
            if (address == null) {
                return null;
            }
            int bits = address.getAddress().length * 8;
            int prefix = parts.length == 1 ? bits : parsePrefix(parts[1], bits);
            if (prefix < 0 || prefix > bits) {
                return null;
            }
            BigInteger mask = BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.ONE)
                    .shiftRight(bits - prefix).shiftLeft(bits - prefix);
            return new CidrBlock(address, mask);
        }

        private static int parsePrefix(String value, int bits) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException ex) {
                return -1;
            }
        }

        private boolean contains(InetAddress candidate) {
            if (candidate.getAddress().length != network.getAddress().length) {
                return false;
            }
            BigInteger networkValue = new BigInteger(1, network.getAddress());
            BigInteger candidateValue = new BigInteger(1, candidate.getAddress());
            return networkValue.and(mask).equals(candidateValue.and(mask));
        }
    }
}
