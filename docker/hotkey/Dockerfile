# 使用一个包含 OpenJDK 8 的精简基础镜像
FROM openjdk:8-jdk-slim

# 设置工作目录
WORKDIR /app

# 将当前目录下的两个jar包复制到镜像的 /app 目录下
COPY hotkey-worker.jar .
COPY hotkey-dashboard.jar .

# 暴露端口
# dashboard 服务运行在 20000 端口
EXPOSE 20000