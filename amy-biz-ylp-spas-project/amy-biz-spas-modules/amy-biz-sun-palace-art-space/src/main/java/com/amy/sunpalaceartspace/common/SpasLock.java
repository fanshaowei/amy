package com.amy.sunpalaceartspace.common;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * @ClassName SpasLock
 * @Description TODO
 * @Author fantasyfan
 * @Date 2026-10-10 19:37
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class SpasLock {
    private final RedissonClient redissonClient;

    private Long WAIT_TIME = 3L;
    private Long LEASE_TIME = 15L;

    public void run(Runnable runnable, String lockName, String jobName) {
        RLock lock = redissonClient.getLock(lockName);
        try {
            // 尝试加锁，最多等待 3 秒，上锁以后 15 秒钟自动解锁
            boolean isLocked = lock.tryLock(WAIT_TIME, LEASE_TIME, TimeUnit.SECONDS);
            if (isLocked) {
                log.info("Get the lock: {}, start to execute jobName: {}", lockName, jobName);
                runnable.run();
                log.info("Finish to execute the jobName: {}", jobName);
            }
        } catch (InterruptedException e) {
            log.error("Fail to execute the jobName: {}", jobName, e);
            Thread.currentThread().interrupt();
        } finally {
            // 确认当前线程持有锁再进行解锁
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.info("Release lock: {} successfully", lockName);
            }
        }
    }

    /**
     * 与 {@link #run} 的区别：拿不到锁时返回 false（而不是静默跳过），
     * 让调用方自己决定是「稍后重试」还是「放弃本次」。
     *
     * <p>runnable 里抛出的运行时异常会原样向上抛出（finally 里已确保解锁），
     * 调用方可以据此决定是否重投。</p>
     */
    public boolean tryRun(Runnable runnable, String lockName, String jobName) {
        RLock lock = redissonClient.getLock(lockName);
        boolean isLocked = false;
        try {
            isLocked = lock.tryLock(WAIT_TIME, LEASE_TIME, TimeUnit.SECONDS);
            if (!isLocked) {
                log.warn("Fail to get the lock: {}, jobName: {} 本次未执行", lockName, jobName);
                return false;
            }
            log.info("Get the lock: {}, start to execute jobName: {}", lockName, jobName);
            runnable.run();
            log.info("Finish to execute the jobName: {}", jobName);
            return true;
        } catch (InterruptedException e) {
            log.error("Interrupted while waiting for lock: {}, jobName: {}", lockName, jobName, e);
            Thread.currentThread().interrupt();
            return false;
        } finally {
            if (isLocked && lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.info("Release lock: {} successfully", lockName);
            }
        }
    }
}
