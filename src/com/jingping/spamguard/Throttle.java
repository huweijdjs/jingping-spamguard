package com.jingping.spamguard;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * 重复推送节流（v1.8，纯 Java，无 Android 依赖，可在电脑 JVM 上单测）。
 *
 * 语义：同一个 key（App 包名 + 渠道 ID）在 windowMs 时间窗内，最多允许放行 limit 条
 * 「本来已判定为放行」的普通通知；第 limit + 1 条起 shouldThrottle() 返回 true（应节流拦截）。
 * 被节流拦截的通知不计入时间窗；超出时间窗的旧记录自动淘汰。
 */
public final class Throttle {
    public static final int WINDOW_MIN = 10;
    public static final int LIMIT = 5;

    private final Map<String, ArrayDeque<Long>> map = new HashMap<String, ArrayDeque<Long>>();

    public synchronized boolean shouldThrottle(String key, long now, long windowMs, int limit) {
        if (key == null || windowMs <= 0 || limit <= 0) return false;
        ArrayDeque<Long> q = map.get(key);
        if (q == null) {
            q = new ArrayDeque<Long>();
            map.put(key, q);
        }
        while (!q.isEmpty() && now - q.peekFirst() > windowMs) q.pollFirst();
        if (q.size() >= limit) return true;
        q.addLast(now);
        return false;
    }

    public synchronized void clear() {
        map.clear();
    }
}
