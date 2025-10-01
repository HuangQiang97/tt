import time
from rediscluster import RedisCluster
from rediscluster.exceptions import RedisClusterException, AskError, TryAgainError, ClusterError

# --- 配置连接信息 ---
# 客户端只需要连接到集群中的一个或几个节点作为种子 (Seed Nodes)。
# 客户端库会自动发现集群中的其他节点和拓扑信息。
# 使用宿主机映射出来的端口连接，因为你的脚本很可能运行在宿主机上。
# 根据你的 docker-compose.yml 文件，可以连接到 6379, 6380, 6381 端口。
# 通常连接到主节点映射的端口更直接，但连接到任何一个节点都可以。
# 这里列出所有映射端口，增强鲁棒性。
STARTUP_NODES = [
    {"host": "localhost", "port": "6379"},
    {"host": "localhost", "port": "6380"},
    {"host": "localhost", "port": "6381"},
    {"host": "localhost", "port": "6382"},
    {"host": "localhost", "port": "6383"},
    {"host": "localhost", "port": "6384"},
    {"host": "localhost", "port": "6385"},
    {"host": "localhost", "port": "6386"},
    {"host": "localhost", "port": "6387"}  # redis-node-6 映射
    # 如果你映射了更多端口，可以在这里添加
]

# ---------------------

TEST_KEY_PREFIX = "redis_cluster_test_key_"
TEST_VALUE_PREFIX = "hello_redis_cluster_value_"
TEST_COUNT = 20  # 测试写入和读取的 key 数量 (建议大于集群主节点数量，以便测试槽位分布)


def verify_redis_cluster(startup_nodes):
    """
    连接到 Redis 集群，执行一些基本操作并验证。
    """
    print(f"Attempting to connect to Redis Cluster via nodes: {startup_nodes}")

    try:
        # 创建 RedisCluster 客户端实例
        # skip_prepare_slots_for_spring: 用于兼容某些Spring集成，通常不需要
        rc = RedisCluster(startup_nodes=startup_nodes, decode_responses=True)

        print("Connected to Redis Cluster.")

        # --- 1. 基本连接和集群信息验证 ---
        try:
            ping_response = rc.ping()
            print(f"Ping successful: {ping_response}")
            # 获取并打印集群信息
            cluster_info = rc.cluster_info()
            print("Cluster Info:")
            for key, value in cluster_info.items():
                print(f"  {key}: {value}")
            if cluster_info.get('cluster_state') == 'ok':
                print("Cluster state is OK.")
            else:
                print(
                    f"Warning: Cluster state is not OK: {cluster_info.get('cluster_state')}")

            # 获取并打印集群节点信息
            cluster_nodes = rc.cluster_nodes()
            print("\nCluster Nodes:")
            # cluster_nodes 是一个包含每个节点信息的字典
            # 通常会打印更多详细信息，这里只列出节点ID和角色
            for node_id, node_info in cluster_nodes.items():
                role = "master" if node_info.get('is_master') else "slave"
                print(
                    f"  Node ID: {node_id}, Role: {role}, Connected: {node_info.get('connected')}")

        except Exception as e:
            print(f"Failed to get cluster info or ping: {e}")
            return False

        # --- 2. 数据写入和读取验证 ---
        print(f"\n--- Performing data write/read test ({TEST_COUNT} keys) ---")
        successful_writes = 0
        successful_reads = 0

        # 写入数据
        print("Writing data...")
        for i in range(TEST_COUNT):
            key = f"{TEST_KEY_PREFIX}{i}"
            value = f"{TEST_VALUE_PREFIX}{i}"
            try:
                rc.set(key, value)
                # print(f"Set key '{key}' successfully.")
                successful_writes += 1
            except (AskError, TryAgainError, ClusterError) as e:
                print(
                    f"Write failed for key '{key}' due to cluster error: {e}")
            except Exception as e:
                print(f"Write failed for key '{key}': {e}")

        # 读取数据并验证
        print("\nReading data and verifying...")
        for i in range(TEST_COUNT):
            key = f"{TEST_KEY_PREFIX}{i}"
            expected_value = f"{TEST_VALUE_PREFIX}{i}"
            try:
                retrieved_value = rc.get(key)
                # print(f"Get key '{key}' returned '{retrieved_value}'.")
                if retrieved_value == expected_value:
                    # print(f"Verification successful for key '{key}'.")
                    successful_reads += 1
                else:
                    print(
                        f"Verification failed for key '{key}'. Expected '{expected_value}', got '{retrieved_value}'.")
            except (AskError, TryAgainError, ClusterError) as e:
                print(f"Read failed for key '{key}' due to cluster error: {e}")
            except Exception as e:
                print(f"Read failed for key '{key}': {e}")

        print(f"\nWrite/Read Test Summary:")
        print(f"  Successful Writes: {successful_writes}/{TEST_COUNT}")
        print(f"  Successful Reads: {successful_reads}/{TEST_COUNT}")

        if successful_writes == TEST_COUNT and successful_reads == TEST_COUNT:
            print("Data write/read verification PASSED!")
            return True
        else:
            print("Data write/read verification FAILED.")
            return False

    except RedisClusterException as e:
        print(f"Failed to connect to Redis Cluster or initial error: {e}")
        print("Please ensure the Redis Cluster is running and accessible at the provided startup nodes.")
        return False
    except Exception as e:
        print(f"An unexpected error occurred: {e}")
        return False


if __name__ == "__main__":
    print("--- Redis Cluster Verification Script ---")

    # 等待 Redis Cluster 初始化服务执行完成
    # 或者手动检查 docker compose logs redis-cluster-init 确认脚本执行完毕
    # 在 docker compose up -d 后，给足够的延迟，让所有节点启动，并且初始化脚本有时间运行并完成。
    # 手动等待或使用更高级的等待机制（例如检查集群状态）会更可靠。
    print("Waiting for Redis Cluster to be potentially ready (assuming init script finished)...")
    time.sleep(30)  # 根据你的集群启动时间调整这个延迟

    verification_success = verify_redis_cluster(STARTUP_NODES)

    if verification_success:
        print("\nRedis Cluster verification PASSED!")
    else:
        print("\nRedis Cluster verification FAILED.")

    print("\n--- Verification Script Finished ---")
