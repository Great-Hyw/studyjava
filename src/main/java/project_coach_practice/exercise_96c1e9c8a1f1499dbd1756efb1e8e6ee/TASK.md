<!-- project-coach-exercise: java-adv-rate-limiter -->
# 滑动窗口限流器

技术：Java | 难度：进阶

## 场景与任务
实现一个线程安全的滑动窗口限流器 RateLimiter：构造函数接收 limit（窗口内允许的最大请求数，必须大于 0）与 windowMillis（窗口长度毫秒，必须大于 0），时间由构造时传入的 LongSupplier 提供（便于测试）。调用 tryAcquire(timestamp) 时，若 [timestamp - windowMillis, timestamp) 内已通过的请求数小于 limit，则记录本次请求并返回 true；否则返回 false。窗口内多个请求共享同一个计时器，窗口外的记录必须被淘汰，不得无限增长。

## 验收清单
- [ ] 窗口满后拒绝请求且不记录被拒绝的请求
- [ ] 时间推进超过窗口长度后重新允许请求
- [ ] 并发调用下通过请求数不超过 limit
- [ ] 拒绝与允许的判定使用调用方传入的时间戳而不是系统时钟
- [ ] 提供可重复运行的自动化测试，记录输入、断言和实际结果

## 难度约束
增加边界与异常路径测试，拆分职责并解释 API 设计；根据本题知识点选择实现，不强制使用并发。

## 提交证据
记录测试命令、运行环境、断言、实际结果和剩余风险。静态线索不等于通过。

## 难度
进阶

## 学习路径
Java → 进阶专题 → 并发与限流
题目 ID：java-adv-rate-limiter

环境基线：JDK 21
体系路线：语法 → 对象 → 集合/泛型 → IO/函数式 → 网络/并发

## 参数、返回值与边界

### 参数与含义
limit：窗口允许的通过次数，<=0 抛 IllegalArgumentException；windowMillis：窗口毫秒数，<=0 抛 IllegalArgumentException；clock：返回毫秒时间戳的 LongSupplier

### 返回值
tryAcquire(timestamp)：是否通过；available(timestamp)：当前剩余名额；tryAcquire()：使用 clock 当前时间

### 边界与错误
时间戳可乱序或跳跃；过期记录必须清理；null 参数抛 NullPointerException