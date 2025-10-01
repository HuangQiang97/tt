package tiktoc.upload.config;


import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 限流控制
 *
 * @author huangqiang 2025/5/18 下午8:03
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    @PostConstruct
    public void initRules() {
        List<FlowRule> rules = new ArrayList<>();

        // 为资源 "followUserApi" 配置流控规则
        FlowRule flowRule = new FlowRule();
        flowRule.setResource("uploadVideoApi");
        // 按QPS限流
        flowRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 每秒允许100个请求
        flowRule.setCount(100);
        // 直接拒绝
        flowRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(flowRule);

        FlowRuleManager.loadRules(rules);
        log.info("Sentinel rules loaded via code.");
    }
}