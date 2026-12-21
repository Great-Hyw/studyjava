package project_coach_practice.exercise_d7b7c0b9668c42bda5868cd717ee8b75;

/*
 * 练习契约（与下方代码框架配套）
 * # 并发计数器：volatile 不能保证自增原子性
 *
 * 技术：Java | 难度：基础
 *
 *
 * ## 验收清单
 * - [ ] 32 个线程各递增 10000 次，最终恰好 320000
 * - [ ] 等待所有工作线程完成后断言
 * - [ ] 说明可见性与复合操作原子性的区别
 * - [ ] 比较两种正确方案的语义和适用场景
 *
 * ## 难度约束
 * 先实现最小正确版本；写出失败示例与至少一个自动化测试。
 *
 * ## 提交证据
 * 记录测试命令、运行环境、断言、实际结果和剩余风险。静态线索不等于通过。
 *
 * ## 难度
 * 基础
 *
 * ## 学习路径
 * Java → 多线程与并发 → 原子变量与可见性
 * 题目 ID：legacy-1
 *
 * 环境基线：JDK 21
 * 体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发
 *
 * ## 参数、返回值与边界
 *
 * ### 参数与含义
 * RequestCounter.increment()/count()均无参数。
 *
 * ### 返回值
 * increment为void；count返回long，但来源是AtomicInteger的int值。
 *
 * ### 边界与错误处理
 * 初始0，increment原子加1；int越界会回绕，返回long不意味着64位计数容量；没有显式溢出错误处理。
 *
 * 未明确规定的额外输入类型、长度或业务上限，不作为本题隐含要求；以给定签名及源码中的校验为准。
 *  ## 场景与任务
 * 实现请求成功数计数器。先用 volatile int 的 ++ 演示丢失更新，再比较 AtomicInteger 与 LongAdder；解释高并发下读数一致性差异。
 *
 */

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

//线程池工厂
class namedThreadFactory implements ThreadFactory {

    private final String name;
    private final AtomicInteger atomicInteger = new AtomicInteger(1);

    namedThreadFactory(String name) {
        this.name = name;
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread t = new Thread(r, this.name + "-" + atomicInteger.getAndIncrement());
        t.setUncaughtExceptionHandler((th, e) -> {
            System.out.println("[异常]线程" + th.getName() + e);
        });
        return t;

    }

}


public final class RequestCounter {
    private final AtomicInteger count = new AtomicInteger();
    private final int core = Runtime.getRuntime().availableProcessors();
    static ThreadPoolExecutor pool;

    public RequestCounter() {
        pool = new ThreadPoolExecutor(
                core * 2,
                core * 4,
                60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(10),
                new namedThreadFactory("number"),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }


    public void increment() {
        count.getAndIncrement();
    }

    public long count() {
        return count.get();
    }

    public static void main(String[] args) throws Exception {
        RequestCounter requestCounter = new RequestCounter();
        for (int j = 0; j < 33; j++) {
            pool.execute(() -> {
                for (int i = 0; i < 100; i++) {
                    requestCounter.increment();
                }
            });
        }
        pool.shutdown();
        if(!pool.awaitTermination(10L,TimeUnit.SECONDS)){
            pool.shutdownNow();
        }
            System.out.println(requestCounter.count());
    }
}
