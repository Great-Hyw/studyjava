package project_coach_practice;

import java.util.concurrent.*;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 基于「令牌桶」的异步限流工具。
 * <p>
 * 用法：调用 completableFuture() 申请一个令牌，
 *      桶里有令牌 -> future 立刻 complete(true)；
 *      桶里没令牌 -> 按补足所需时间延迟重试，直到拿到令牌或超过 1 秒 deadline。
 * <p>
 * 注意：桶状态（nowCatacity / lastTime）是实例级的，
 *      同一个实例的所有调用共享同一个桶；线程池是全局共享的。
 */
public class TimeGetTool  {
    private final long capaCity ;//桶容量：桶里最多能攒多少个令牌（突发上限）
    private final Lock lock;    //保护 nowCatacity / lastTime 这两个可变状态
    private double nowCapacity;//当前的容量：桶里现有的令牌数，用 double 是为了支持"攒了半个令牌"
    private long lastTime;     //上一次补桶的时间戳（纳秒），用于计算时间差
    private static   final ThreadPoolExecutor executor=poolExecutor();//全局共享的重试调度池，类加载时创建一次
    private final double rate;//生成速率：每秒往桶里补充多少个令牌

    /**
     * @param capaCity 桶容量，即允许的突发请求数上限，必须 >= 1
     * @param rate     令牌生成速率（个/秒），限制在 (0, 10]
     */
    TimeGetTool(long capaCity,double rate) {
        if (capaCity < 1) throw new IllegalArgumentException("catacit必须大于1");
        if(rate<=0||rate>capaCity) throw new IllegalArgumentException("rate必须小于capacity和大于0");
        this.capaCity = capaCity;
        this.lock = new ReentrantLock();
        this.nowCapacity = capaCity;      //初始化为满桶：启动时允许先放过 cataCity 个突发请求
        this.lastTime = System.nanoTime();//记录创建时刻，作为第一次补桶的基准时间
        this.rate=rate;
    }

    /**
     * 申请一个令牌，最多等待 1 秒。
     *
     * @return true  = 在 1 秒内拿到了令牌；
     *         false = 1 秒内桶里始终没攒够一个令牌（超时放弃）；
     *         异常 = 线程池拒绝任务，或补桶过程中出现其他异常。
     */
    public CompletableFuture<Boolean> completableFuture() {
        CompletableFuture<Boolean> returns = new CompletableFuture<>();
        long deline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1L);//截止时间点，整条重试链共享
        getToken(returns, deline);//首次尝试：同步执行，桶里有令牌就直接完成
        return returns;
    }

    /**
     * 构建全局重试调度池。
     * 这个池只负责"到点后把重试任务再跑一遍"，任务本身很轻（加锁算一下时间），
     * 所以线程数按核数放大即可，不需要很大。
     */
    private static  ThreadPoolExecutor poolExecutor(){

        int core=Runtime.getRuntime().availableProcessors();
        ThreadPoolExecutor pool= new ThreadPoolExecutor(
                2 * core,//核心线程
                4 * core,//其他线程
                4, TimeUnit.SECONDS,//空闲存活时间；必须 > 0，否则下面 allowCoreThreadTimeOut 会抛异常
                new LinkedBlockingDeque<>(200),//有界队列，防止重试任务无限堆积打爆内存
                new ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable r) {
                        return new Thread(r,"my-pool"+System.nanoTime());//用纳秒做后缀区分线程名
                    }
                },
                new ThreadPoolExecutor.AbortPolicy());//池满了抛异常
        pool.allowCoreThreadTimeOut(true);//允许核心线程被回收
        // 上面这行的作用：默认核心线程即使空闲也会一直 park 在 queue.take() 上永不退出，
        // 开启后改用 poll(4s) 取任务，空闲超过 4 秒的核心线程也会自行结束，
        // 于是限流器空闲时线程数会降到 0，不占资源；后续再来请求会自动重建线程。

        return pool;

    }


    /**
     * 令牌申请的核心逻辑：补桶 -> 尝试扣减 -> 不够就按"补足所需时间"延迟重试。
     * 该方法会被线程池反复回调，形成一条重试链，直到 future 到达终态或超过 deadline。
     *
     * @param returns 本次申请的 future，整条重试链共用同一个实例
     * @param deline  截止时间点（纳秒），超时则 complete(false)
     */
    public void getToken(CompletableFuture<Boolean> returns, long deline) {
        if (returns.isDone()) return;//future 已完成（拿到令牌 / 超时 / 异常 / 被取消），重试链到此终止
        try {
            lock.lock();//进入临界区：补桶 + 扣减必须是原子的，否则并发下会超发令牌
            long require;//本次需要延迟多久再重试（纳秒）
            try {
                long now = System.nanoTime();

                // ---- 惰性补桶：不启定时任务，每次调用时按流逝时间一次性补齐 ----
                double between = (now - lastTime) / 1_000_000_000.0;//距上次补桶过去了多少秒
                lastTime = now;
                nowCapacity = Math.min(nowCapacity + between*rate, capaCity);//按速率补充，上限为桶容量
                if (nowCapacity >= 1) {//桶里有完整的一个令牌
                    nowCapacity -= 1;//扣减一个令牌
                    returns.complete(true);//申请成功，future 完成
                    return;//直接返回，不再安排重试
                }
                // ---- 令牌不足：计算攒够 1 个令牌还需要多久 ----
                long need = (long) Math.ceil((1 - nowCapacity)/rate * 1_000_000_000L);//向上取整，避免提前醒来又不够
                long remaing=deline-now;//距离 deadline 还剩多少纳秒
                if (remaing <= 0L) {//已经过了 deadline，即使马上补满也来不及了
                    returns.complete(false);//以"未获取到令牌"结束，而不是抛异常
                    return ;
                }
                // 取两者较小值：既不超过 deadline，也不做无意义的长等待
                require  = Math.min(need, remaing);


            } finally {
                lock.unlock();//无论走哪条 return 分支都要释放锁
            }
            // ---- 安排下一次重试（放在锁外，避免持锁期间做调度）----
            Executor gruad=(cmd)->{
                try{
                    executor.execute(cmd);//把重试任务提交给全局池
                }catch (RejectedExecutionException e){
                    // 池已关闭或队列已满：任务没被接走，重试链会断掉，
                    // 这里必须让 future 到达终态，否则调用方会永久等待
                    returns.completeExceptionally(e);
                }
            };
            // delayedExecutor：require 纳秒后，由 CompletableFuture 的全局延迟调度器
            // 把任务转交给上面的 gruad，再由线程池执行下一次 getToken
            CompletableFuture.delayedExecutor(require, TimeUnit.NANOSECONDS,gruad)
                    .execute(()->getToken(returns,deline));//递归重试，deadline 一路传下去

        } catch (Exception e)
        {//兜底：补桶或调度过程中的任何异常都转成 future 异常，保证一定有终态
            returns.completeExceptionally(e);
            e.printStackTrace();
        }

    }

    /**
     * 关闭全局线程池。
     * 因为池是 static final 的，且线程默认是非守护线程，
     * 不关掉的话即使 main 方法跑完 JVM 也不会退出。
     */
    public static void shutdown() {   // 应用退出时调一次
        executor.shutdown();//温和关闭：不再接新任务，已排队的重试任务仍可执行完
        try {
            if (!executor.awaitTermination(5L, TimeUnit.SECONDS)) executor.shutdownNow();//5 秒还没结束就强制中断
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();//恢复中断标志，遵循"吞掉中断要重新标记"的约定
        }
    }
}