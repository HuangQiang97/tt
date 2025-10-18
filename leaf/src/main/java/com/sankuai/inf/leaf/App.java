package com.sankuai.inf.leaf;

import com.sankuai.inf.leaf.snowflake.SnowflakeIDGenImpl;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class App {
    public static void main(String[] args) {
        final String ZK_ADDRESS = "127.0.0.1";
        final int SERVICE_PORT = 99999;
        var snowflake = new SnowflakeIDGenImpl(ZK_ADDRESS, SERVICE_PORT);
        log.info(snowflake.get().toString());
    }
}
