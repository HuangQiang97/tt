import time
import uuid
from rocketmq.client import Producer, PushConsumer, Message, ConsumeFromWhere, ConsumeStatus

# --- 配置 ---
# RocketMQ NameServer 地址，可以是一个或多个，用分号分隔
# 如果你的脚本运行在宿主机，并且 NameServer 端口映射到了宿主机
NAMESRV_ADDR = 'localhost:9876'

# 如果你的脚本运行在同一个Docker网络中的容器里
# 使用服务名作为host
# NAMESRV_ADDR = 'rmqnamesrv:9876'

TEST_TOPIC = 'VerificationTopic'  # 用于测试的 Topic 名称
PRODUCER_GROUP = 'VerificationProducerGroup'  # 生产者组名称
CONSUMER_GROUP_PREFIX = 'VerificationConsumerGroup_'  # 消费者组前缀

# --- 结束配置 ---

# 用于消费者回调函数和主线程通信的全局标志和变量
message_received_flag = False
target_message_body = None


# 消费者消息监听回调函数


def message_listener(msg):
    """PushConsumer 接收到消息时的回调函数."""
    global message_received_flag
    global target_message_body

    # 尝试解码消息体并与目标消息体比较
    try:
        decoded_body = msg.body.decode('utf-8')
        # print(f"Received message in callback: {decoded_body}") # 可选：打印收到的每条消息
        if decoded_body == target_message_body:
            print(
                f"Verification PASSED: Received expected message: '{decoded_body}'")
            message_received_flag = True  # 设置标志
            return ConsumeStatus.CONSUME_SUCCESS  # 成功消费
    except Exception as e:
        print(f"Error processing received message: {e}")

    # 如果不是目标消息或处理失败，可以稍后重试或直接成功（测试中我们直接成功）
    return ConsumeStatus.CONSUME_SUCCESS


# 核心验证函数


def verify_rocketmq_simple(namesrv_addr, topic, producer_group, consumer_group_prefix):
    """
    简单的 RocketMQ 验证：发送一条唯一消息并尝试接收。
    返回 True 表示成功，False 表示失败。
    """
    global target_message_body
    global message_received_flag

    producer = None
    consumer = None
    test_uuid = str(uuid.uuid4())
    # 生成唯一的测试消息体
    target_message_body = f"RocketMQ verification message {test_uuid}"
    # 生成唯一的消费者组ID
    unique_consumer_group = f"{consumer_group_prefix}{test_uuid}"
    message_received_flag = False  # 重置标志

    print(
        f"Attempting verification on topic '{topic}' via NameServer: {namesrv_addr}")
    print(
        f"Using Producer Group: {producer_group}, Consumer Group: {unique_consumer_group}")
    print(f"Sending message: '{target_message_body}'")

    try:
        # 1. 生产者: 发送消息
        producer = Producer(producer_group)
        producer.set_namesrv_addr(namesrv_addr)
        producer.start()  # 启动生产者

        # 创建消息对象 (消息体必须是 bytes)
        msg = Message(topic, target_message_body.encode('utf-8'))
        # msg.set_tags("TestTag") # 可选：设置Tag

        # 同步发送消息，等待结果
        send_result = producer.send_sync(msg)
        print(f"Message sent. Status: {send_result.status}")

        # 确保生产者关闭
        producer.shutdown()
        print("Producer shutdown.")

        # 给 RocketMQ 一点时间处理消息，特别是 Topic 刚创建时
        time.sleep(2)

        # 2. 消费者: 接收消息
        print("Creating consumer...")
        consumer = PushConsumer(unique_consumer_group)
        consumer.set_namesrv_addr(namesrv_addr)
        # 对于新的消费者组，从 Topic 的最早偏移量开始消费，确保能读到测试消息
        consumer.set_consume_from_where(
            ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET)

        # 订阅 Topic 并设置消息监听回调
        consumer.subscribe(topic, message_listener)  # 使用 '*' 订阅所有Tag

        print("Starting consumer and waiting for message (max 20s)...")
        consumer.start()  # 启动消费者线程

        # 主线程等待消息接收标志或超时
        timeout_seconds = 20
        start_time = time.time()
        while not message_received_flag and (time.time() - start_time) < timeout_seconds:
            time.sleep(1)  # 每隔1秒检查一次标志

        # 无论是否收到消息，都停止消费者
        consumer.shutdown()
        print("Consumer shutdown.")

        if message_received_flag:
            return True  # 验证成功
        else:
            print(
                f"Verification FAILED: Target message not received within {timeout_seconds} seconds.")
            return False  # 验证失败

    except Exception as e:
        # 捕获任何异常，打印错误并报告失败
        print(f"Verification FAILED: An error occurred - {e}")
        # 尝试关闭可能已启动的服务
        if producer:
            try:
                producer.shutdown()
            except:
                pass
        if consumer:
            try:
                consumer.shutdown()
            except:
                pass
        return False  # 验证失败


# --- 主执行块 ---
if __name__ == "__main__":
    # 可选：在运行验证前稍微等待一下，给 Docker Compose 启动集群的时间
    # 如果你的集群启动很慢，可以取消注释下面两行并调整时间
    # print("\nWaiting a few seconds for cluster startup (optional)...")
    # time.sleep(15) # 例如等待15秒
    # print("Waiting finished. Starting verification.")

    if verify_rocketmq_simple(NAMESRV_ADDR, TEST_TOPIC, PRODUCER_GROUP, CONSUMER_GROUP_PREFIX):
        print("\n--- RocketMQ System is Basic Functional ---")
    else:
        print("\n--- RocketMQ System Verification FAILED ---")
