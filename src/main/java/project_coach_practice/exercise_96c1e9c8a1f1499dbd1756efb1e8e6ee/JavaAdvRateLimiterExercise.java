package project_coach_practice.exercise_96c1e9c8a1f1499dbd1756efb1e8e6ee;

/*
 * 练习契约（与下方代码框架配套）
 * # 滑动窗口限流器
 * 
 * 技术：Java | 难度：进阶
 * 
 *
 * ## 验收清单
 * - [ ] 窗口满后拒绝请求且不记录被拒绝的请求
 * - [ ] 时间推进超过窗口长度后重新允许请求
 * - [ ] 并发调用下通过请求数不超过 limit
 * - [ ] 拒绝与允许的判定使用调用方传入的时间戳而不是系统时钟
 * - [ ] 提供可重复运行的自动化测试，记录输入、断言和实际结果
 * 
 * ## 难度约束
 * 增加边界与异常路径测试，拆分职责并解释 API 设计；根据本题知识点选择实现，不强制使用并发。
 * 
 * ## 提交证据
 * 记录测试命令、运行环境、断言、实际结果和剩余风险。静态线索不等于通过。
 * 
 * ## 难度
 * 进阶
 * 
 * ## 学习路径
 * Java → 进阶专题 → 并发与限流
 * 题目 ID：java-adv-rate-limiter
 * 
 * 环境基线：JDK 21
 * 体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发
 * 
 * ## 参数、返回值与边界
 *
 * ### 参数与含义
 * limit：窗口允许的通过次数，<=0 抛 IllegalArgumentException；windowMillis：窗口毫秒数，<=0 抛
 *  IllegalArgumentException；clock：返回毫秒时间戳的 LongSupplier
 * 
 * ### 返回值
 * tryAcquire(timestamp)：是否通过；available(timestamp)：当前剩余名额；tryAcquire()：使用 clock 当前时间
  ? 场景与任务
 ? 实现一个
 !线程安全
 ?的滑动窗口限流器 RateLimiter：
 ? 构造函数接收 limit（窗口内允许的最大请求数，必须大于 0）与 windowMillis（窗口长度毫秒，必须大于 0），
 ?时间由构造时传入的 LongSupplier 提供（便于测试）。
 *调用 tryAcquire(timestamp) 时，
 * 若 [timestamp - windowMillis, timestamp) 内已通过的请求数小于 limit，
 * 则记录本次请求并返回 true；否则返回 false。窗口内多个请求共享同一个计时器，窗口外的记录必须被淘汰，不得无限增长。
 *
 *
 * * ### 边界与错误
 * 时间戳可乱序或跳跃；过期记录必须清理；null 参数抛 NullPointerException
 */

/*
!CountDownLatch latch = new CountDownLatch(3);
可以让线程同时开始
让一个或多个线程阻塞等待，直到其他线程完成一组操作（计数归零）才放行
     latch.await();                    // 阻塞，直到计数=0
     latch.await(5, TimeUnit.SECONDS); // 最多等 5 秒，超时返回 false
     latch.countDown();                // 计数 -1，减到 0 唤醒所有 await 的线程
*/

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

public class JavaAdvRateLimiterExercise {
    private final int limit;
    private final long windowMillis;
    private final LongSupplier clock;
    private final java.util.ArrayDeque<Long> accepted = new java.util.ArrayDeque<>();//*记录请求的时间戳
    private final Lock lock = new ReentrantLock();

    public JavaAdvRateLimiterExercise(int limit, long windowMillis, LongSupplier clock) {
        if (clock == null) throw new NullPointerException("clock");
        if (limit <= 0) throw new IllegalArgumentException("limit");
        if (windowMillis <= 0) throw new IllegalArgumentException("windowMillis");
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    //默认时间一定有序
    public boolean tryAcquire(long timestamp) {
        lock.lock();
        try {
            if (!accepted.isEmpty() && timestamp < accepted.peekLast())
                throw new IllegalArgumentException("时间有误！！！");
            while (!accepted.isEmpty() && accepted.peekFirst() <= timestamp - windowMillis) {
                accepted.pollFirst();
            }//清除过期请求
            if (accepted.size() >= limit) return false;//*拒绝该请求
            accepted.addLast(timestamp);//*放行该请求
            return true;
        } finally {
            lock.unlock();
        }
    }

    public int available(long timestamp) {
        lock.lock();
        try {
            while (!accepted.isEmpty() && accepted.peekFirst() <= timestamp - windowMillis) {
                accepted.pollFirst();
            }//清除过期请求
            return limit - accepted.size();
        } finally {
            lock.unlock();
        }
    }

    public long tryAcquire() {
        return clock.getAsLong();
    }
}

class JavaAdvRateLimiterExerciseTest {
    static void main(String[] args) throws InterruptedException {
        // 限流配置：每 1000ms 窗口内最多允许 5 个请求
        final int limit = 5;
        final long windowMillis = 1000L;

        JavaAdvRateLimiterExercise limiter = new JavaAdvRateLimiterExercise(limit, windowMillis, System::currentTimeMillis);

        // 手动创建 ThreadPoolExecutor
        // 核心线程 5，最大线程 10，空闲存活 60s，有界队列容量 100，自定义线程名，AbortPolicy
        ThreadPoolExecutor pool = new ThreadPoolExecutor(5, 10, 60L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(100), new ThreadFactory() {
            private final AtomicInteger idx = new AtomicInteger(1);

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "rate-limiter-worker-" + idx.getAndIncrement());
                t.setDaemon(false);
                return t;
            }
        }, new ThreadPoolExecutor.AbortPolicy());

        // 统计成功/失败次数
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectCount = new AtomicInteger(0);

        // 第一轮：30 个任务几乎同时发起
        int totalTasks = 30;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalTasks);

        for (int i = 0; i < totalTasks; i++) {
            final int taskId = i;
            pool.submit(() -> {
                try {
                    startLatch.await(); // 让所有线程尽量同时开始，制造并发
                    long ts = System.currentTimeMillis();
                    boolean acquired = limiter.tryAcquire(ts);
                    if (acquired) {
                        successCount.incrementAndGet();
                        System.out.printf("[任务%02d] 线程=%s 时间戳=%d -> 放行 ✅%n", taskId, Thread.currentThread().getName(), ts);
                    } else {
                        rejectCount.incrementAndGet();
                        System.out.printf("[任务%02d] 线程=%s 时间戳=%d -> 拒绝 ❌%n", taskId, Thread.currentThread().getName(), ts);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // 统一放行
        startLatch.countDown();
        doneLatch.await();

        System.out.println("\n========== 第一轮结果 ==========");
        System.out.println("成功: " + successCount.get() + "，拒绝: " + rejectCount.get());
        System.out.println("当前可用许可: " + limiter.available(System.currentTimeMillis()));

        // 等待窗口过期
        System.out.println("\n等待 1200ms 让窗口过期...");
        Thread.sleep(1200);
        System.out.println("窗口过期后可用许可: " + limiter.available(System.currentTimeMillis()));

        // 第二轮：再来 10 个并发请求，验证限流恢复
        AtomicInteger success2 = new AtomicInteger(0);
        AtomicInteger reject2 = new AtomicInteger(0);
        CountDownLatch done2 = new CountDownLatch(10);

        for (int i = 0; i < 10; i++) {
            final int taskId = i;
            pool.submit(() -> {
                try {
                    long ts = System.currentTimeMillis();
                    boolean acquired = limiter.tryAcquire(ts);
                    if (acquired) {
                        success2.incrementAndGet();
                        System.out.printf("[第二轮任务%02d] 线程=%s -> 放行 ✅%n", taskId, Thread.currentThread().getName());
                    } else {
                        reject2.incrementAndGet();
                        System.out.printf("[第二轮任务%02d] 线程=%s -> 拒绝 ❌%n", taskId, Thread.currentThread().getName());
                    }
                } finally {
                    done2.countDown();
                }
            });
        }

        done2.await();

        System.out.println("\n========== 第二轮结果 ==========");
        System.out.println("成功: " + success2.get() + "，拒绝: " + reject2.get());
        System.out.println("当前可用许可: " + limiter.available(System.currentTimeMillis()));

        // 关闭线程池
        pool.shutdown();
        if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
            pool.shutdownNow();
        }
        System.out.println("\n线程池已关闭，最终状态: " + pool.isTerminated());
    }
}
