<!-- project-coach-exercise: java-adv-queue -->
# 有界阻塞队列与关闭语义

技术：Java | 难度：进阶

## 场景与任务
实现 BoundedQueue<T>(int capacity)：offer 在队列满时最多等待给定超时，成功返回 true，超时或队列已关闭返回 false；poll 在空队列上等待，超时返回 null；close 必须唤醒所有等待者，之后 offer 返回 false，poll 取完剩余元素后返回 null。超时为负数或为 null、容量小于 1 时明确拒绝；等待被中断时抛出 InterruptedException 且不丢失元素。

## 验收清单
- [ ] 容量 1 时第二个 offer 超时返回 false
- [ ] 阻塞的 poll 被 offer 唤醒取得元素
- [ ] close 后阻塞中的 poll 立即返回 null、offer 返回 false
- [ ] 非法超时抛 IllegalArgumentException
- [ ] 提供可重复运行的自动化测试，记录输入、断言和实际结果

## 难度约束
增加边界与异常路径测试，拆分职责并解释 API 设计；根据本题知识点选择实现，不强制使用并发。

## 提交证据
记录测试命令、运行环境、断言、实际结果和剩余风险。静态线索不等于通过。

## 难度
进阶

## 学习路径
Java → 进阶专题 → 并发与阻塞队列
题目 ID：java-adv-queue

环境基线：JDK 21
体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发

## 参数、返回值与边界

### 参数与含义
BoundedQueue<T>(int capacity)：正容量；offer(T,Duration)/poll(Duration)/close()/size()。

### 返回值
offer 成功入队 true，超时或已关闭 false；poll 取到元素返回元素，超时或已关闭且无元素返回 null；close 为 void；size 返回当前元素数。

### 边界与错误处理
capacity<1、Duration 为负抛 IllegalArgumentException；item/Duration 为 null 抛 NullPointerException。等待使用 lockInterruptibly，线程被中断抛 InterruptedException。close 后 offer 立即 false，poll 取完剩余元素再返回 null，阻塞中的线程被唤醒。不提供公平锁、持久化与跨进程能力。

未明确规定的额外输入类型、长度或业务上限，不作为本题隐含要求；以给定签名及源码中的校验为准。
