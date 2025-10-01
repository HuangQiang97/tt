-- 创建用于复制的账号，允许从任意主机 '%' 连接，密码为 'root'
CREATE
USER 'repl_user'@'%' IDENTIFIED BY 'root';
-- 授予 REPLICATION SLAVE 权限
GRANT REPLICATION
SLAVE ON *.* TO 'repl_user'@'%';
FLUSH
PRIVILEGES;

-- 你可以在这里添加其他初始化命令，例如创建数据库或用户
-- CREATE DATABASE testdb;