import time
import uuid
from kafka import KafkaProducer, KafkaConsumer
from kafka.errors import KafkaError, NoBrokersAvailable

# --- 配置 ---
BOOTSTRAP_SERVERS = ['localhost:9092']  # 示例：包含一个错误地址
TEST_TOPIC = 'simple_verify_topic'
TEST_MESSAGE = f"Simple verification message {uuid.uuid4()}"
CONSUMER_GROUP_ID_PREFIX = "simple-verifier-"


# --- 结束配置 ---


def verify_kafka_simple(brokers, topic, message):
    """
    极简 Kafka 验证：发送一条消息并尝试接收。
    返回 True 表示成功，False 表示失败。
    """
    producer = None
    consumer = None
    unique_group_id = f"{CONSUMER_GROUP_ID_PREFIX}{uuid.uuid4()}"

    print(f"Attempting verification on topic '{topic}' via {brokers}")

    try:
        # 1. 生产者：发送消息
        producer = KafkaProducer(
            bootstrap_servers=brokers,
            value_serializer=lambda x: x.encode('utf-8'),
            request_timeout_ms=5000  # 更短的连接/请求超时
        )
        future = producer.send(topic, value=message)
        record_metadata = future.get(timeout=5)  # 更短的发送确认超时
        print(
            f"Sent: '{message}' to {record_metadata.topic}:{record_metadata.partition}:{record_metadata.offset}")
        producer.flush()
        producer.close()

        # 短暂等待消息可用
        time.sleep(2)

        # 2. 消费者：接收消息
        consumer = KafkaConsumer(
            topic,
            bootstrap_servers=brokers,
            group_id=unique_group_id,
            auto_offset_reset='earliest',  # 从最早开始读，确保新组能读到
            enable_auto_commit=True,
            value_deserializer=lambda x: x.decode('utf-8'),
            consumer_timeout_ms=10000,  # 消费者poll总超时
        )

        found = False
        # 尝试从 poll 结果中寻找目标消息
        for _ in range(2):  # 尝试 poll 两次，增加找到消息的概率
            messages = consumer.poll(
                timeout_ms=3000, max_records=5)  # 每次poll最多等3秒，最多5条
            if messages:
                for tp, records in messages.items():
                    for record in records:
                        if record.value == message:
                            print(f"Received: '{record.value}'")
                            found = True
                            break
                    if found:
                        break
            if found:
                break

        consumer.close()

        if found:
            print("Verification PASSED.")
            return True
        else:
            print("Verification FAILED: Message not received.")
            return False

    except NoBrokersAvailable:
        print(f"Verification FAILED: Could not connect to brokers.")
        return False
    except KafkaError as e:
        print(f"Verification FAILED: Kafka error - {e}")
        return False
    except Exception as e:
        print(f"Verification FAILED: Unexpected error - {e}")
        return False
    finally:
        # 最后的资源释放尝试
        if producer and not producer._closed:
            try:
                producer.close()
            except:
                pass
        if consumer and not consumer._closed:
            try:
                consumer.close()
            except:
                pass


# --- 主执行块 ---
if __name__ == "__main__":
    if verify_kafka_simple(BOOTSTRAP_SERVERS, TEST_TOPIC, TEST_MESSAGE):
        print("\n--- Kafka System is Basic Functional ---")
    else:
        print("\n--- Kafka System Verification FAILED ---")
