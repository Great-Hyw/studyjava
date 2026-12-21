package project_coach_practice.exercise_d1c6f27f4d2945b483abe5ad5d1a32dd;

/*
 * 练习契约（与下方代码框架配套）
 * # 并发库存：检查与扣减必须是同一个原子操作
 * 
 * 技术：Java | 难度：基础
 * 
 * ## 场景与任务
 * 电商单进程库存初始为 100。实现 tryReserve(int count)，多个线程并发预订；禁止库存负数和超卖，拒绝非正参数。先复现先检查后扣减的竞态，再修复。不得用 sleep 假装同步。
 * 
 * ## 验收清单
 * - [ ] 100 个线程各请求 2 件，成功恰好 50 次，剩余 0
 * - [ ] 使用 CountDownLatch 同时起跑，重复 100 轮
 * - [ ] 非法参数被拒绝，失败请求不改变库存
 * - [ ] 说明 synchronized、ReentrantLock 或 CAS 的原子边界；异常不泄漏锁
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
 * Java → 多线程与并发 → 锁与线程安全
 * 题目 ID：legacy-0
 * 
 * 环境基线：JDK 21
 * 体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发
 * 
 * ## 参数、返回值与边界
 * 
 * ### 参数与含义
 * Inventory.tryReserve(int count)：正预订数量；remaining()无参；初始stock=100。
 * 
 * ### 返回值
 * tryReserve成功扣减true，库存不足false；remaining返回int剩余库存。
 * 
 * ### 边界与错误处理
 * count<=0抛 IllegalArgumentException；检查与扣减及读取均synchronized保护同一实例；失败库存不变；只保证单JVM同一实例。
 * 
 * 未明确规定的额外输入类型、长度或业务上限，不作为本题隐含要求；以给定签名及源码中的校验为准。
 * 
 */
public final class Inventory {
    private int stock = 100;
    public synchronized boolean tryReserve(int count) {
       if(count<=0)throw new IllegalArgumentException();
       if(stock<count)return false;
       stock-=count;
       return true;
    }
    public synchronized int remaining() { return stock; }
    public static void main(String[] args) throws Exception {
        for (int round = 0; round < 100; round++) {
            Inventory inventory = new Inventory();
            var start = new java.util.concurrent.CountDownLatch(1);
            var success = new java.util.concurrent.atomic.AtomicInteger();
            Thread[] threads = new Thread[100];
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new Thread(() -> { try { start.await(); if (inventory.tryReserve(2)) success.incrementAndGet(); }
                    catch (InterruptedException error) { Thread.currentThread().interrupt(); } });
                threads[i].start();
            }
            start.countDown(); for (Thread thread : threads) thread.join();
            if (success.get() != 50 || inventory.remaining() != 0) throw new AssertionError();
        }
    }
}
