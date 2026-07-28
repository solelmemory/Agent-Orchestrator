package com.orchestrator.llm;

import org.springframework.stereotype.Component;

@Component
public class LocalMockLlmProvider implements LlmProvider {
    private LlmResult result(String capability) { return new LlmResult("local-mock", "local-rule-v1", false, true, false, true, "本地 Mock 建议：" + capability + "，输出仅用于人工确认。", null); }
    public LlmResult generatePlan(String prompt) { return result("补充技术方案、文件范围与测试点"); }
    public LlmResult generateCodingProposal(String prompt) { return result("补充最小变更、接口兼容性与风险提示"); }
    public LlmResult generateReview(String prompt) { return result("补充风险解释与发布前检查建议"); }
}
