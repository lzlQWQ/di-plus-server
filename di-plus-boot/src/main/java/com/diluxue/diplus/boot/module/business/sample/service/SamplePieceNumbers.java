package com.diluxue.diplus.boot.module.business.sample.service;

/**
 * 样衣标签行内件序的片段筛选。对 1 至原行件数的正整数区间计数，绝不分配与件数成正比的数组。
 * 每次查询构造一次状态表，各原行共享。状态表示已匹配的连续数字前缀长度，完全匹配后不再回退。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
final class SamplePieceNumbers {
    /** 来源样品数量的最大整数位数。 */
    private static final int WIDTH=18;
    /** 补入一个数字后到达的匹配状态。 */
    private final int[][] next;
    /** 已知当前状态时，补齐剩余长度后匹配的方案数。 */
    private final long[][] completions;
    /** 尚未遇到首个非零数字，左侧补零不属于件序。 */
    private final int start;

    /**
     * 构造前缀转移 -> 区分前导零和匹配失败 -> 逐位累计可接受的件序数量。
     * @param digits 经过校验的 1 到 18 位纯数字
     * @param anchored 搜索词包含末尾分隔符，件序必须以该片段开头
     */
    SamplePieceNumbers(String digits,boolean anchored) {
        int match=digits.length();
        start=match+1;
        int failed=match+2;
        next=new int[failed+1][10];
        // 片段不带分隔符时，匹配失败还能利用当前后缀继续匹配，可正确处理数字重叠。
        for (int digit=0;digit<10;digit++) {
            for (int state=0;state<match;state++) {
                String candidate=digits.substring(0,state)+digit;
                if (anchored && !digits.startsWith(candidate)) {
                    next[state][digit]=failed;
                    continue;
                }
                while (!digits.startsWith(candidate)) candidate=candidate.substring(1);
                next[state][digit]=candidate.length();
            }
            next[start][digit]=digit==0 ? start : next[0][digit];
            next[failed][digit]=failed;
            next[match][digit]=match;
        }
        // 不计件序零。十八位完整空间为 10^18，仍处于有符号 long 正整数范围内。
        completions=new long[WIDTH+1][next.length];
        completions[0][match]=1;
        for (int width=1;width<=WIDTH;width++) {
            for (int state=0;state<next.length;state++) {
                for (int target:next[state]) completions[width][state]+=completions[width-1][target];
            }
        }
    }

    /**
     * 从最高位到最低位依次统计小于上界的路径，最后计入上界自身。
     * @param limit 原行件数或查询件序上界
     * @return 1 至 limit 闭区间中实际命中的件序数
     */
    long count(long limit) {
        String text=Long.toString(limit);
        long total=0;
        int state=start;
        for (int i=0;i<text.length();i++) {
            int current=text.charAt(i)-'0';
            for (int digit=0;digit<current;digit++) {
                total+=completions[text.length()-i-1][next[state][digit]];
            }
            state=next[state][current];
        }
        return total+completions[0][state];
    }

    /**
     * 在有序件序区间中二分查找第一个达到目标命中数的件序。
     * @param rank 从一开始计算的匹配位置
     * @param limit 来源原行数量
     * @return 不受过滤或排序影响的原始件序
     */
    long serial(long rank,long limit) {
        long low=1;
        while (low<limit) {
            long mid=low+(limit-low)/2;
            if (count(mid)>=rank) limit=mid;
            else low=mid+1;
        }
        return low;
    }
}
