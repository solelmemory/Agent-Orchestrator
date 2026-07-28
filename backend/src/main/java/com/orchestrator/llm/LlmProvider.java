package com.orchestrator.llm;

public interface LlmProvider {
    LlmResult generatePlan(String prompt);
    LlmResult generateCodingProposal(String prompt);
    LlmResult generateReview(String prompt);
}
