package tiktoc.portal.config;


import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Sentinel流控规则配置类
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

        // 为资源 "authCodeApi" 配置流控规则
        FlowRule authCodeRule = new FlowRule();
        authCodeRule.setResource("authCodeApi");
        // 按QPS限流
        authCodeRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 每秒允许10个请求
        authCodeRule.setCount(10);
        // 直接拒绝
        authCodeRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(authCodeRule);

        // 为资源 "registerApi" 配置流控规则
        FlowRule registerRule = new FlowRule();
        registerRule.setResource("registerApi");
        registerRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        registerRule.setCount(10);
        rules.add(registerRule);

        FlowRuleManager.loadRules(rules);
        log.info("Sentinel rules loaded via code.");
    }
}