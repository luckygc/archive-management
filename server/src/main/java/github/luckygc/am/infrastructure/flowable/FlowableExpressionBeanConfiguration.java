package github.luckygc.am.infrastructure.flowable;

import java.util.Map;

import org.flowable.spring.SpringProcessEngineConfiguration;
import org.flowable.spring.boot.EngineConfigurationConfigurer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 限制 Flowable JUEL 表达式仅可解析受控的审批条件评估器 Bean。
 */
@Configuration(proxyBeanMethods = false)
public class FlowableExpressionBeanConfiguration {

    private static final String APPROVAL_CONDITION_EVALUATOR_BEAN = "approvalConditionEvaluator";

    @Bean
    public EngineConfigurationConfigurer<SpringProcessEngineConfiguration>
            flowableExpressionBeanConfigurer(
                    @Qualifier(APPROVAL_CONDITION_EVALUATOR_BEAN) Object approvalConditionEvaluator) {
        return engineConfiguration ->
                engineConfiguration.setBeans(
                        Map.of(APPROVAL_CONDITION_EVALUATOR_BEAN, approvalConditionEvaluator));
    }
}
