-- 连接到主节点并设置复制
-- MASTER_HOST 使用主节点的服务名 'mysql-master'
-- MASTER_USER 和 MASTER_PASSWORD 使用上面创建的复制账号 'repl_user' / 'root'
-- MASTER_AUTO_POSITION=1 开启 GTID 自动定位，需要主从都开启 GTID

CHANGE
MASTER TO
    MASTER_HOST ='mysql-master',
    MASTER_PORT =3306,
    MASTER_USER ='repl_user',
    MASTER_PASSWORD ='root',
    MASTER_AUTO_POSITION =1;

-- 启动从节点复制进程
START
SLAVE;

-- 可以添加 SHOW SLAVE STATUS\G; 来查看复制状态，但直接在 init 脚本中可能不方便看输出
-- 可以在容器启动后手动进入容器查看