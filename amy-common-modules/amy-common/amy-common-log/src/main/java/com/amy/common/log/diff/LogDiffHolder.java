package com.amy.common.log.diff;

import org.springframework.core.NamedThreadLocal;

/**
 * 业务方法 → LogAspect 的字段级变更差异传递（基于 ThreadLocal）。
 *
 * <p>使用方式：业务方法在修改数据前调用 {@link #set(OperateDiff)} 写入差异，
 * {@code LogAspect.handleLog} 在同线程内 {@link #poll()} 取出并写入操作日志，
 * 取出即清除；业务方法无需手动清理。</p>
 *
 * @author amy
 */
public final class LogDiffHolder {

    private static final ThreadLocal<OperateDiff> DIFF = new NamedThreadLocal<>("Operate Diff");

    private LogDiffHolder() {
    }

    public static void set(OperateDiff diff) {
        DIFF.set(diff);
    }

    /**
     * 取出并清除当前线程的差异（无差异返回 null）。
     */
    public static OperateDiff poll() {
        OperateDiff diff = DIFF.get();
        DIFF.remove();
        return diff;
    }

    public static void clear() {
        DIFF.remove();
    }
}
