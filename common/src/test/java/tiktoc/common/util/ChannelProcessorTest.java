package tiktoc.common.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import tiktoc.common.component.ChannelProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;


class ChannelProcessorTest {

    // 默认的处理器名称
    private final String defaultProcessorName = "TestProcessor";
    // 测试用的阻塞队列
    private BlockingQueue<String> testQueue;
    // 存储消费到的元素的列表，用于验证
    private List<String> consumedItems;
    // 模拟的消费者逻辑
    private Consumer<String> testConsumerLogic;
    // 被测试的 ChanProcessor 实例
    private ChannelProcessor<String> processor;

    // 在每个测试方法执行前运行
    @BeforeEach
    void setUp() {
        // 初始化一个容量为10的链接阻塞队列
        testQueue = new LinkedBlockingQueue<>(10);
        // 初始化用于存储消费结果的列表
        consumedItems = new ArrayList<>();
        // 定义消费者逻辑：将消费到的元素添加到 consumedItems 列表中
        testConsumerLogic = item -> {
            // System.out.println(Thread.currentThread().getName() + " consumed: " + item); // 调试时可以取消注释
            consumedItems.add(item);
        };
        // 创建 ChanProcessor 实例
        processor = new ChannelProcessor<>(testQueue, testConsumerLogic, defaultProcessorName);
    }

    // 在每个测试方法执行后运行
    @AfterEach
    void tearDown() throws InterruptedException {
        // 如果处理器仍在运行，则停止它
        if (processor != null && processor.isRunning()) {
            processor.stop();
            // 等待一段时间确保线程完全停止，避免影响后续测试
            // 实际等待时间可能需要根据具体情况调整
            // 使用一个更可靠的方式来等待线程结束，比如 join，但 ChanProcessor 没有直接暴露 Thread 对象供 join
            // 因此，这里我们依赖 isRunning() 状态和短暂的休眠
            int attempts = 0;
            while (processor.isRunning() && attempts < 100) { // 最多等待1秒 (100 * 10ms)
                Thread.sleep(10);
                attempts++;
            }
        }
        // 清理队列和消费列表
        if (testQueue != null) testQueue.clear();
        if (consumedItems != null) consumedItems.clear();
    }

    // 测试构造函数参数校验
    @Test
    void constructor_whenQueueIsNull_thenThrowsIllegalArgumentException() {
        // 断言当队列为 null 时，构造函数会抛出 IllegalArgumentException
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            new ChannelProcessor<>(null, testConsumerLogic, defaultProcessorName);
        });
        assertEquals("Queue cannot be null", exception.getMessage());
    }

    @Test
    void constructor_whenConsumerLogicIsNull_thenThrowsIllegalArgumentException() {
        // 断言当消费者逻辑为 null 时，构造函数会抛出 IllegalArgumentException
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            new ChannelProcessor<>(testQueue, null, defaultProcessorName);
        });
        assertEquals("Consumer logic cannot be null", exception.getMessage());
    }

    @Test
    void constructor_whenProcessorNameIsNull_thenUsesDefaultName() {
        // 测试当处理器名称为 null 时，是否使用默认名称
        ChannelProcessor<String> p = new ChannelProcessor<>(testQueue, testConsumerLogic, null);
        assertEquals("ChanProcessorThread", p.getProcessorName());
    }

    @Test
    void constructor_whenProcessorNameIsEmpty_thenUsesDefaultName() {
        // 测试当处理器名称为空字符串时，是否使用默认名称
        ChannelProcessor<String> p = new ChannelProcessor<>(testQueue, testConsumerLogic, "");
        assertEquals("ChanProcessorThread", p.getProcessorName());
    }

    @Test
    void constructor_whenValidArguments_thenInitializesCorrectly() {
        // 测试使用有效参数构造时，处理器名称是否正确设置，并且初始状态为未运行
        assertEquals(defaultProcessorName, processor.getProcessorName());
        assertFalse(processor.isRunning(), "Processor should not be running initially");
    }

    // 测试启动和停止逻辑
    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    // 设置超时，防止测试因线程问题卡死
    void start_whenNotRunning_startsConsumingAndSetsRunningToTrue() throws InterruptedException {
        // 启动处理器
        processor.start();
        Thread.sleep(1000);
        // 断言处理器状态为正在运行
        assertTrue(processor.isRunning(), "Processor should be running after start()");

        // 往队列中添加元素
        testQueue.put("item1");
        testQueue.put("item2");

        // 等待消费者消费元素 (使用 CountDownLatch 更精确，但这里为了简单，用休眠和轮询)
        // 确保有足够的时间让虚拟线程启动并处理至少一个元素
        int waitCount = 0;
        while (consumedItems.size() < 2 && waitCount < 200) { // 最多等待2秒
            Thread.sleep(10);
            waitCount++;
        }

        // 断言消费到的元素数量和内容正确
        assertEquals(2, consumedItems.size(), "Should have consumed 2 items");
        assertTrue(consumedItems.contains("item1"), "Consumed items should contain 'item1'");
        assertTrue(consumedItems.contains("item2"), "Consumed items should contain 'item2'");
    }

    @Test
    void start_whenAlreadyRunning_doesNothingAndLogsWarning() throws InterruptedException {
        // 首次启动处理器
        processor.start();
        Thread.sleep(1000);
        assertTrue(processor.isRunning(), "Processor should be running after first start()");

        // 尝试再次启动 (此处需要验证日志，单元测试中验证日志通常比较复杂，
        // 可以通过 Mock SLF4J Logger，或依赖日志输出被捕获到控制台等方式。
        // 这里我们主要验证其行为：isRunning 状态不变，且不会创建新线程或出问题)
        // 为了简单起见，我们不直接验证日志，而是验证状态不变
        long initialThreadId = -1; // 无法直接获取 virtualThread 的 ID 来比较是否新建
        // 如果能访问到 virtualThread (例如通过反射或修改 ChanProcessor 使其可访问)，可以比较线程对象

        processor.start(); // 再次调用 start
        Thread.sleep(1000);
        assertTrue(processor.isRunning(), "Processor should still be running");
        // 验证没有因为重复启动而导致状态错误或抛出异常
        // (更深入的验证可能需要检查是否创建了新的内部线程，但这超出了简单单元测试的范围，
        //  除非 ChanProcessor 暴露更多内部状态)
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void stop_whenRunning_interruptsThreadAndSetsRunningToFalse() throws InterruptedException {
        // 启动处理器
        processor.start();
        Thread.sleep(1000);
        assertTrue(processor.isRunning(), "Processor should be running");

        // 往队列中添加一个元素，确保线程在 take() 方法阻塞或正在处理
        testQueue.put("item-before-stop");
        // 等待元素被消费
        while (consumedItems.isEmpty()) {
            Thread.sleep(10);
        }

        // 停止处理器
        processor.stop();

        // 等待处理器状态变为 false (使用轮询)
        int waitCount = 0;
        while (processor.isRunning() && waitCount < 200) { // 最多等待2秒
            Thread.sleep(10);
            waitCount++;
        }
        assertFalse(processor.isRunning(), "Processor should not be running after stop()");

        // 尝试往队列中添加更多元素，它们不应该被消费
        testQueue.put("item-after-stop1");
        testQueue.put("item-after-stop2");
        Thread.sleep(100); // 短暂等待，确认没有新的消费发生

        // 断言 "item-after-stop" 没有被消费
        assertEquals(1, consumedItems.size(), "Only one item should have been consumed before stop");
        assertFalse(consumedItems.contains("item-after-stop1"), "Item added after stop should not be consumed");
    }

    @Test
    void stop_whenNotRunning_doesNothingAndLogsWarning() {
        // 处理器未启动
        assertFalse(processor.isRunning(), "Processor should not be running initially");
        // 调用停止
        processor.stop();
        // 状态应保持不变
        assertFalse(processor.isRunning(), "Processor should still not be running");
        // (同样，日志警告的验证比较复杂，这里主要验证行为)
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void processor_handlesInterruptedExceptionDuringTakeGracefully() throws InterruptedException {
        // 启动处理器
        processor.start();
        Thread.sleep(1000);
        assertTrue(processor.isRunning());

        // 手动中断虚拟线程 (通过 ChanProcessor 的 stop 方法实现)
        processor.stop();

        // 等待线程退出
        int attempts = 0;
        while (processor.isRunning() && attempts < 100) {
            Thread.sleep(10);
            attempts++;
        }
        assertFalse(processor.isRunning(), "Processor should stop after interrupt.");
        // 此测试确保 InterruptedException 会被捕获并导致线程正常退出
    }


    // 测试当队列为空时，线程阻塞在 take()，直到有元素或被中断
    @Test
    @Timeout(value = 3, unit = TimeUnit.SECONDS)
    void processor_blocksOnEmptyQueueUntilElementAvailableOrInterrupted() throws InterruptedException {
        processor.start();
        Thread.sleep(1000);
        assertTrue(processor.isRunning());

        // 此时队列为空，线程应该阻塞在 queue.take()
        // 验证此时 consumedItems 为空
        Thread.sleep(50); // 短暂等待，确保线程已启动并可能进入 take()
        assertTrue(consumedItems.isEmpty(), "No items should be consumed yet as queue is empty");

        // 添加一个元素
        String item = "delayed-item";
        testQueue.put(item);

        // 等待元素被消费
        int waitCount = 0;
        while (consumedItems.isEmpty() && waitCount < 100) {
            Thread.sleep(10);
            waitCount++;
        }
        assertFalse(consumedItems.isEmpty(), "Item should have been consumed");
        assertEquals(item, consumedItems.get(0));

        processor.stop();
    }

    @Test
    void isRunning_reflectsCurrentState() throws InterruptedException {
        assertFalse(processor.isRunning(), "Should not be running before start");
        processor.start();
        Thread.sleep(1000);
        assertTrue(processor.isRunning(), "Should be running after start");
        processor.stop();

        int attempts = 0;
        while (processor.isRunning() && attempts < 100) {
            Thread.sleep(10);
            attempts++;
        }
        assertFalse(processor.isRunning(), "Should not be running after stop and thread termination");
    }
}