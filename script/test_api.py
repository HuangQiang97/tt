"""
WebSocket 测试脚本
需要安装依赖: pip install websocket-client requests kafka-python
"""

import json
import random
import requests
import websocket  # 需要: pip install websocket-client
import threading
import time
import struct
import ssl
import uuid
from kafka import KafkaProducer  # 需要: pip install kafka-python


def api_request(method, url, token=None, headers=None, params=None, body=None):
    """
    Args:
        method (str): 请求方法, 如 'GET', 'POST'。
        url (str): 接口地址。
        token (str, optional): Bearer Token。
        headers (dict, optional): 自定义请求头。
        params (dict, optional): URL 查询参数 (for GET)。
        body (dict, optional): JSON 请求体 (for POST)。

    Returns:
        成功则返回解析后的 JSON (dict) 或文本 (str)，失败则返回 None。
    """
    # 准备请求头
    request_headers = headers.copy() if headers else {}
    if token:
        request_headers['Authorization'] = f'Bearer {token}'
    
    # 如果是 POST 且 body 存在，确保 Content-Type
    if method.upper() == 'POST' and body and 'Content-Type' not in request_headers:
        request_headers['Content-Type'] = 'application/json'

    print(f"--> {method.upper()} {url}")

    try:
        # 使用 requests.request 发起通用请求
        response = requests.request(
            method=method.upper(),
            url=url,
            headers=request_headers,
            params=params,
            json=body,
            timeout=15
        )

        # 打印最终请求的 URL (包含 params) 和响应状态
        print(f"<-- {response.status_code} {response.url}")

        # 检查 HTTP 错误 (4xx or 5xx)
        response.raise_for_status()

        # 尝试返回 JSON，如果失败则返回文本
        try:
            return response.json()
        except json.JSONDecodeError:
            return response.text

    except requests.exceptions.RequestException as e:
        print(f"[请求失败] Error: {e}")
        # 如果有响应体，也打印出来，便于调试
        if e.response is not None:
            print(f"[失败响应] Body: {e.response.text}")
        return None


def test_video_msg_api():

    for _ in range(1):
        post_result = api_request(
            method='POST',
            url="http://localhost:19900/srv-msg/msg/video",
            token="eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJsb2dpblR5cGUiOiJNZW1iZXJMb2dpbiIsImxvZ2luSWQiOjMsInJuU3RyIjoidTZMVnRTeEp2WFhjeFVWZWVsNWNiVEtFektaMFgwSDgifQ.dr15hwQlXz3ygAG0L5KrjFAmGeB24aUe-PSEaGxmY04", 
            body={
                "type": "PUSH_MSG_VIDEO_ROOM",
                "speed": 1,
                "room": "999",
                "messageAt": str(random.randint(1, 128*60)),
                "recipients": [],
                "msg": str(random.randint(10000, 99999)),
                "memberId": 3
            }
        )
        
        if post_result:
            print("[响应结果]", json.dumps(post_result, indent=2, ensure_ascii=False))

def test_private_msg_api():

    for _ in range(1):
        post_result = api_request(
            method='POST',
            url="http://localhost:19900/srv-msg/msg/member",
            token="eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJsb2dpblR5cGUiOiJNZW1iZXJMb2dpbiIsImxvZ2luSWQiOjEsInJuU3RyIjoiMFEySTMyN1VBYjNSUUpQZmxZdTY5TEs1RU5tSFl0cjcifQ.VMWEW8eA-Q-E6Fhh_nvARSKCbYGXuXRp6iQ5LkQFToE", 
            body={
                "type": "PUSH_MSG_PRIVATE",
                "speed": 1,
                "room": "999",
                "messageAt": str(random.randint(1, 128*60)),
                "recipients": ["2"],
                "msg": str(random.randint(10000, 99999)),
                "memberId": 3
            }
        )
        
        if post_result:
            print("[响应结果]", json.dumps(post_result, indent=2, ensure_ascii=False))

def test_ws_msg_api():
    """
    测试WebSocket消息API
    1. 向localhost:19941/msg/push发起ws请求，携带token
    2. 每隔5s发起一次Ping请求，携带int4随机数，读取pong响应中的int4并输出
    """

    # WebSocket连接URL，携带token参数
    ws_url = "ws://localhost:19941/msg/push?token=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJsb2dpblR5cGUiOiJNZW1iZXJMb2dpbiIsImxvZ2luSWQiOjMsInJuU3RyIjoiVFVPdnBSQjN2Rm1QZUI5bk4yUkNPbXZ5TWhOQTdjcGIifQ.KSJ21fd9pCSp2YU50K8JgifgwOnlCwZtayOyUFSZbdo"

    # 控制标志
    stop_threads = threading.Event()
    ws_conn = None

    def message_receiver():
        """消息接收线程"""
        while not stop_threads.is_set() and ws_conn:
            try:
                # 设置较短的超时以便响应停止信号
                opcode, data = ws_conn.recv_data(control_frame=True)

                if opcode == websocket.ABNF.OPCODE_PONG:
                    # 处理pong响应
                    if len(data) >= 4:
                        pong_value = struct.unpack('>I', data[:4])[0]
                        print(f"[PONG响应] 收到pong响应: {pong_value}")
                    else:
                        print(f"[PONG响应] pong数据长度不足: {len(data)} bytes")

                elif opcode == websocket.ABNF.OPCODE_TEXT:
                    # 处理文本消息
                    try:
                        message = data.decode('utf-8')
                        print(f"[文本消息] 收到: {message}")
                    except UnicodeDecodeError:
                        print(f"[文本消息] 收到无法解码的数据: {data}")

                elif opcode == websocket.ABNF.OPCODE_BINARY:
                    # 处理二进制消息
                    print(f"[二进制消息] 收到 {len(data)} bytes")

                elif opcode == websocket.ABNF.OPCODE_CLOSE:
                    print("[连接关闭] 服务器关闭了连接")
                    break

            except websocket.WebSocketTimeoutException:
                # 超时是正常的，继续循环
                continue
            except websocket.WebSocketConnectionClosedException:
                print("[连接断开] WebSocket连接已关闭")
                break
            except Exception as e:
                print(f"[接收错误] {e}")
                break

    def ping_sender():
        idx=0
        ts=[1,3,5,7,9,20,20]
        """ping发送线程"""
        while not stop_threads.is_set():
            try:
                if ws_conn and ws_conn.connected:
                    # 生成随机int4数据
                    ping_data = random.randint(1, 2**31 - 1)
                    # 打包为4字节的大端序二进制数据
                    ping_bytes = struct.pack('>I', ping_data)

                    print(f"[PING请求] 发送ping数据: {ping_data}")
                    # 使用ping方法发送ping帧
                    ws_conn.ping(ping_bytes)

                print(f"[等待] 等待 {ts[idx]:.1f} 秒后发送下一个ping...")
                if stop_threads.wait(ts[idx]):
                    break
                idx=(idx+1)%len(ts)

            except Exception as e:
                print(f"[PING错误] 发送ping失败: {e}")
                break

    try:
        print(f"[开始连接] 正在连接到 {ws_url}")

        # 启用调试日志（可选）
        # websocket.enableTrace(True)

        # 创建WebSocket连接（使用低级API）
        ws_conn = websocket.create_connection(
            ws_url,
            timeout=10,
            # 如果是wss需要设置ssl参数
            # sslopt={"cert_reqs": ssl.CERT_NONE}
        )

        # 设置接收超时
        ws_conn.settimeout(1)  # 1秒超时，便于响应停止信号

        print("[WebSocket连接] 连接已建立")
        print(f"[连接信息] 远程地址: {ws_conn.sock.getpeername() if ws_conn.sock else 'unknown'}")

        # 启动消息接收线程
        receiver_thread = threading.Thread(target=message_receiver, daemon=True)
        receiver_thread.start()

        # 启动ping发送线程
        ping_thread = threading.Thread(target=ping_sender, daemon=True)
        ping_thread.start()

        print("[开始运行] WebSocket客户端开始运行，按Ctrl+C退出...")

        # ��线程等待
        try:
            while not stop_threads.is_set():
                time.sleep(0.1)
        except KeyboardInterrupt:
            print("\n[用户中断] 正在关闭连接...")

    except KeyboardInterrupt:
        print("\n[用户中断] 正在关闭连接...")
    except Exception as e:
        print(f"[连接错误] WebSocket连接失败: {e}")
        print("请确保:")
        print("1. 服务器正在运行并监听端口19941")
        print("2. WebSocket路径 /msg/push 存在")
        print("3. token有效")
    finally:
        # 清理资源
        stop_threads.set()
        if ws_conn:
            try:
                ws_conn.close()
                print("[连接关闭] WebSocket连接已关闭")
            except:
                pass

def test_leaderboard_api(total_messages=10240):
    """
    测试排行榜API - 向SendGiftEventConsumer监听的kafka队列发送消息
    """
    # 积分统计字典
    member_scores = {}
    # 使用(0,1)正态分布生成成员发送消息的次数分布
    member_message_counts = {}
    member_ids = list(range(128))
    
    for member_id in member_ids:
        message_count = max(0, random.normalvariate(0, 1))
        member_message_counts[member_id] = message_count
    
    scale_factor = total_messages / sum(member_message_counts.values())
    
    # 按比例调整并重新分配
    adjusted_counts = {}
    remaining_messages = total_messages
    
    for i, (member_id, count) in enumerate(member_message_counts.items()):
        # 最后一个成员分配剩余消息
        if i == len(member_message_counts) - 1:  
            adjusted_counts[member_id] = remaining_messages
        else:
            adjusted_count = int(count * scale_factor)
            adjusted_counts[member_id] = adjusted_count
            remaining_messages -= adjusted_count
    
    # 创建消息发送队列
    message_queue = []
    for member_id, count in adjusted_counts.items():
        for _ in range(count):
            message_queue.append(member_id)
    
    # 随机打乱发送顺序
    random.shuffle(message_queue)
    

    try:
        # 创建Kafka生产者
        producer = KafkaProducer(
            bootstrap_servers=['localhost:9092'],  
            value_serializer=lambda v: json.dumps(v).encode('utf-8'), 
            key_serializer=lambda k: str(k).encode('utf-8') if k else None
        )

        for i, member_id in enumerate(message_queue):
            send_gift_event = {
                "eventType": "SEND_GIFT",
                "memberId": member_id,
                "broadcasterId": 111,
                "partitionId": 222,
                "roomId": 333,
                "giftId": 4,
                "idempotencyKey": f"{int(time.time() * 1000)}:{str(uuid.uuid4())}", 
                "sessionId": 666,
                "timestamp": int(time.time() * 1000) 
            }

            topic = "SEND_GIFT_EVENT_TOPIC"


            headers = [
                ('__TypeId__', b'tiktoc.leaderboard.dto.SendGiftEvent'), 
                ('content-type', b'application/json')
            ]

            future = producer.send(
                topic=topic,
                value=send_gift_event,
                key=str(send_gift_event["sessionId"]),  # 使用sessionId作为分区键
                headers=headers 
            )

            # 为当前成员增加4积分
            member_scores[member_id] = member_scores.get(member_id, 0) + 4

        # 积分统计结果
        print("\n" + "="*60)
        
        # 按积分从高到低排序
        sorted_scores = sorted(member_scores.items(), key=lambda x: x[1], reverse=True)
        
        for rank, (member_id, score) in enumerate(sorted_scores, 1):
            print(f"{rank:3d} :  {member_id:3d} - {score:3d}")
        # # plot 分数histogram
        # import matplotlib.pyplot as plt
        # plt.hist(member_scores.values(), bins=range(0, max(member_scores.values()) + 5, 5), edgecolor='black')
        # plt.title('Member Scores Distribution')
        # plt.xlabel('Scores')
        # plt.ylabel('Number of Members')
        # plt.grid(axis='y', alpha=0.75)
        # plt.show()
        
    except Exception as e:
        print(f"[发送失败] Error: {e}")
    finally:
        # 关闭生产者
        if 'producer' in locals():
            producer.close()
            print("[Kafka生产者] 已关闭")

def test_leaderboard_api_once():
    """
    测试排行榜API - 向SendGiftEventConsumer监听的kafka队列发送消息
    """
    
    producer = KafkaProducer(
        bootstrap_servers=['localhost:9092'],  # Kafka服务器地址
        value_serializer=lambda v: json.dumps(v).encode('utf-8'),  # JSON序列化
        key_serializer=lambda k: str(k).encode('utf-8') if k else None
    )
    
    # 构造SendGiftEvent消息体
    send_gift_event = {
        "eventType": "SEND_GIFT",
        "memberId": 0,
        "broadcasterId": 11,
        "partitionId": 22,
        "roomId": 33,
        "giftId": 44,
        "idempotencyKey": f"{int(time.time() * 1000)}:{str(uuid.uuid4())}",  # 时间戳:uuid格式
        "sessionId": 55,
        "timestamp": int(time.time() * 1000)  # 当前时间戳，单位毫秒
    }

    # 发送消息到SendGiftEventConsumer监听的topic
    topic = "SEND_GIFT_EVENT_TOPIC"

    # 添加类型信息到消息头
    headers = [
        ('__TypeId__', b'tiktoc.leaderboard.dto.SendGiftEvent'),  # 替换为实际的Java类全限定名
        ('content-type', b'application/json')
    ]

    future = producer.send(
        topic=topic,
        value=send_gift_event,
        key=str(send_gift_event["roomId"]),  # 使用roomId作为分区键
        headers=headers  # 添加消息头
    )

    # 等待发送完成
    record_metadata = future.get(timeout=10)

    print(f"Topic: {record_metadata.topic}, "
            f"Partition: {record_metadata.partition}, Offset: {record_metadata.offset}")

if __name__ == "__main__":
    # test_video_msg_api()
    # test_ws_msg_api()
    test_leaderboard_api()
    # test_leaderboard_api_once()
    
