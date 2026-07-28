package com.orchestrator.llm;

import org.springframework.stereotype.Component;

@Component
public class ExternalMcpLlmProvider implements LlmProvider {
    @org.springframework.beans.factory.annotation.Value("${agent.llm.endpoint:}") private String endpoint;
    @org.springframework.beans.factory.annotation.Value("${agent.llm.model:}") private String model;
    @org.springframework.beans.factory.annotation.Value("${agent.llm.api-key-env:AGENT_MCP_API_KEY}") private String keyEnv;
    private LlmResult unavailable(String message) { return new LlmResult("external-mcp", model.isBlank()?"unconfigured":model, false, true, false, false, "", message); }
    private LlmResult invoke(String prompt) { if(endpoint.isBlank()) return unavailable("Endpoint is empty."); if(System.getenv(keyEnv)==null || System.getenv(keyEnv).isBlank()) return unavailable("API key environment variable is missing."); return unavailable("MCP transport requires reviewed endpoint contract; no request was sent."); }
    public LlmResult generatePlan(String prompt) { return invoke(prompt); }
    public LlmResult generateCodingProposal(String prompt) { return invoke(prompt); }
    public LlmResult generateReview(String prompt) { return invoke(prompt); }
}
