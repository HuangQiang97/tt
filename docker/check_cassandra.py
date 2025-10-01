from cassandra.cluster import Cluster
from cassandra.query import BatchStatement
from cassandra.auth import PlainTextAuthProvider  # 如果你开启了密码认证
import uuid
import time

# --- 配置连接信息 ---
# 如果你的脚本运行在宿主机上，连接到映射出来的端口
CONTACT_POINTS = ['127.0.0.1']
PORT = 9042

# 如果你的脚本运行在同一个Docker网络中的容器里
# CONTACT_POINTS = ['cassandra1'] # 使用服务名作为host
# PORT = 9042

# 如果你的集群有密码认证，解除注释并填写用户名和密码
# AUTH_PROVIDER = PlainTextAuthProvider('your_username', 'your_password')
AUTH_PROVIDER = None  # 默认没有密码

# ---------------------

KEYSPACE_NAME = 'msgkeyspace'  # 替换为你实际的 keyspace 名称
TABLE_NAME = 'bullet_messages'  # 替换为你实际的表名称


def verify_cassandra_connection(contact_points, port, auth_provider=None):
    """
    尝试连接到 Cassandra 集群。
    """
    print(
        f"Attempting to connect to Cassandra cluster via {contact_points}:{port}...")
    try:
        # 创建集群对象
        cluster = Cluster(contact_points, port=port,
                          auth_provider=auth_provider)
        # 连接到一个 session
        session = cluster.connect()
        print("Successfully connected to Cassandra cluster.")
        return session, cluster
    except Exception as e:
        print(f"Failed to connect to Cassandra cluster: {e}")
        return None, None


def create_keyspace_and_table(session, keyspace_name, table_name):
    """
    创建 Keyspace 和 Table (如果不存在)。
    注意：这个脚本假设你允许客户端自动创建 Schema (如你的Spring配置所示)。
    如果你的Spring应用已经创建了，可以跳过这步。
    """
    print(
        f"Ensuring Keyspace '{keyspace_name}' and Table '{table_name}' exist...")
    try:
        # 创建 Keyspace (如果不存在)
        # SimpleStrategy 适用于单数据中心， replication_factor 3 是为了匹配你的3节点集群
        session.execute(
            f"CREATE KEYSPACE IF NOT EXISTS {keyspace_name} WITH replication = {{'class': 'SimpleStrategy', 'replication_factor': 3}};")
        print(f"Keyspace '{keyspace_name}' ensured.")

        # 使用 Keyspace
        session.set_keyspace(keyspace_name)
        print(f"Using Keyspace '{keyspace_name}'.")

        # 创建 Table (如果不存在) - 使用你提供的 DDL
        session.execute(f"""
            CREATE TABLE IF NOT EXISTS {table_name} (
                video_id bigint,
                message_id uuid,
                sender_id bigint,
                content text,
                message_at int,
                sent_at timestamp,
                PRIMARY KEY (video_id, message_id)
            ) WITH CLUSTERING ORDER BY (message_id DESC);
        """)
        print(f"Table '{table_name}' ensured.")
        return True
    except Exception as e:
        print(f"Failed to create Keyspace or Table: {e}")
        return False


def write_data(session, table_name):
    """
    向表中写入一些测试数据。
    """
    print(f"Writing test data to '{table_name}'...")
    try:
        video_id = 12345
        sender_id = 67890
        content = "This is a test message."
        message_at = 100  # 示例值
        sent_at = int(time.time() * 1000)  # 当前时间戳 (毫秒)

        # 批量插入多条数据
        insert_statements = session.prepare(
            f"INSERT INTO {table_name} (video_id, message_id, sender_id, content, message_at, sent_at) VALUES (?, ?, ?, ?, ?, ?)"
        )

        batch = BatchStatement()
        for i in range(5):  # 插入 5 条记录
            message_id = uuid.uuid4()
            batch.add(insert_statements, (video_id, message_id, sender_id,
                      f"{content} {i+1}", message_at + i, sent_at + i * 1000))

        session.execute(batch)
        print(f"Successfully wrote 5 test records to '{table_name}'.")
        return True
    except Exception as e:
        print(f"Failed to write data: {e}")
        return False


def read_data(session, table_name):
    """
    从表中读取数据并验证。
    """
    print(f"Reading data from '{table_name}'...")
    try:
        video_id = 12345
        # 读取所有 video_id 为 12345 的记录
        rows = session.execute(
            f"SELECT * FROM {table_name} WHERE video_id = {video_id}")

        print(f"Read {len(rows.all())} records for video_id = {video_id}:")
        for row in rows:
            print(
                f"  video_id: {row.video_id}, message_id: {row.message_id}, content: {row.content}, sent_at: {row.sent_at}")

        if len(rows.all()) > 0:
            print("Read operation successful and data found.")
            return True
        else:
            print("Read operation successful, but no data found.")
            return False

    except Exception as e:
        print(f"Failed to read data: {e}")
        return False


if __name__ == "__main__":
    session, cluster = None, None
    try:
        # 1. 尝试连接
        session, cluster = verify_cassandra_connection(
            CONTACT_POINTS, PORT, AUTH_PROVIDER)

        if session:
            # 2. 创建 Keyspace 和 Table
            if create_keyspace_and_table(session, KEYSPACE_NAME, TABLE_NAME):
                # 3. 写入数据
                if write_data(session, TABLE_NAME):
                    # 4. 读取数据并验证
                    read_data(session, TABLE_NAME)
                else:
                    print("Data write failed. Read test skipped.")
            else:
                print("Keyspace/Table creation failed. Write/Read tests skipped.")
        else:
            print("Connection failed. Tests aborted.")

    finally:
        # 确保关闭连接
        if cluster:
            cluster.shutdown()
            print("Cassandra cluster connection closed.")
