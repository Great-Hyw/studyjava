package project_coach_practice.exercise_2e055209f0ac4a0988d06616f677a070;

/*
 * 练习契约（与下方代码框架配套）
 * # 并发安全的 LRU 缓存
 * 
 * 技术：Java | 难度：挑战
 * 

 * ## 验收清单
 * - [ ] 超过容量时淘汰最久未使用的项
 * - [ ] get 命中会刷新最近使用顺序
 * - [ ] 并发 put/get 后容量不超限且结果一致
 * - [ ] update 已存在的 key 不增加容量
 * - [ ] 提供可重复运行的自动化测试，记录输入、断言和实际结果
 * 
 * ## 难度约束
 * 增加可扩展需求、替代实现对比与故障恢复分析；明确性能、正确性与适用边界。
 * 
 * ## 提交证据
 * 记录测试命令、运行环境、断言、实际结果和剩余风险。静态线索不等于通过。
 * 
 * ## 难度
 * 挑战
 * 
 * ## 学习路径
 * Java → 挑战专题 → 数据结构与并发
 * 题目 ID：java-adv-lru-cache
 * 
 * 环境基线：JDK 21
 * 体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发
 * 
 * ## 参数、返回值与边界
 * 
 * ### 参数与含义
 * capacity：缓存容量，<=0 抛 IllegalArgumentException；
 * key、value：非 null，否则抛 NullPointerException
 * 
 * ### 返回值
 * get 返回 Optional<V>；
 * put 无返回值；snapshotKeys 返回从最近使用到最久未使用的 List<K>；
 * size 返回当前条目数
 * 
 * ### 边界与错误
 * 更新已有 key 只刷新顺序不增加大小；淘汰发生在 put 导致超限时
 * * ## 场景与任务
 ? 实现线程安全的 LRU 缓存，容量必须大于 0。
 ? get(key) 命中时返回 Optional，并把该项标记为最近使用；
 ? 未命中返回 Optional.empty()。put(key, value) 插入或更新，若超过容量则淘汰最久未使用的项；
 ? key 或 value 为 null 时抛 NullPointerException。
 ? 另提供 snapshotKeys() 返回从最近使用到最久未使用的 key 列表副本。
 ! LinkedHashMap
 ! protected boolean removeEldestEntry(Map.Entry<K,V> eldest)//默认返回true;
 # new LinkedHashMap<>(16,0.75f,true);
 # 16 —— initialCapacity（初始容量）
 # 0.75f —— loadFactor（负载因子）含义：扩容阈值比例。当 元素个数 > 桶数 × loadFactor 时触发扩容。
 # true —— accessOrder（访问顺序)
 # false（默认）	get 不影响顺序，put 新 key 加到尾部
 # true	get / put 命中已有 key 时，把该节点移到尾部
 * */

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JavaAdvLruCacheExercise<K, V> {
    private final int capacity;
    private final java.util.LinkedHashMap<K, V> map;

    public JavaAdvLruCacheExercise(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity必须>0");
        this.capacity = capacity;
        this.map = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<K, V> eldest) {
                return size() > JavaAdvLruCacheExercise.this.capacity;
            }
        };

    }

    public synchronized Optional<V> get(K key) {
        Objects.requireNonNull(key);
        if (map.containsKey(key)) {
            return Optional.of(map.get(key));
        }
        return Optional.empty();
    }

    public synchronized void put(K key, V value) {
        map.put(key, value);

    }

    public synchronized java.util.List<K> snapshotKeys() {
        return new java.util.ArrayList<>(map.keySet()).reversed();

    }

    public synchronized int size() {

        return map.size();

    }
}
