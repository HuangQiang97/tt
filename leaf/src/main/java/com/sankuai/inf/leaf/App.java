package com.sankuai.inf.leaf;

import com.sankuai.inf.leaf.snowflake.SnowflakeIDGenImpl;

public class App {
    public static void main(String[] args) {
        final String ZK_ADDRESS = "127.0.0.1";
        final int SERVICE_PORT = 99999;
        var snowflake = new SnowflakeIDGenImpl(ZK_ADDRESS, SERVICE_PORT);
        System.out.println(snowflake.get());
    }
}
