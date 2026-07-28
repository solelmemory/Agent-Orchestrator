package com.orchestrator.llm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
public class LlmGateway {
    private final LocalMockLlmProvider local; private final ExternalMcpLlmProvider external; private final SensitiveDataSanitizer sanitizer; private final LlmAuditWriter audit;
    @Value("${agent.llm.enabled:false}") private boolean enabled;
    @Value("${agent.llm.provider:local-mock}") private String provider;
    @Value("${agent.llm.endpoint:}") private String endpoint;
    @Value("${agent.llm.model:}") private String model;
    public LlmGateway(LocalMockLlmProvider local, ExternalMcpLlmProvider external, SensitiveDataSanitizer sanitizer, LlmAuditWriter audit) { this.local=local; this.external=external; this.sanitizer=sanitizer; this.audit=audit; }
    public LlmResult invoke(String capability, String prompt) { long start=System.nanoTime(); String safe=sanitizer.sanitize(prompt); boolean blocked=sanitizer.mustBlock(prompt); String reason=blocked?"Sensitive content blocked external call":(!enabled?"LLM disabled":endpoint.isBlank()?"Endpoint empty":null); LlmResult result; if(blocked || !enabled || !"external-mcp".equals(provider) || endpoint.isBlank()) result=local(capability,safe,false); else { LlmResult attempt=external(capability,safe); result=attempt.success()?attempt:new LlmResult("local-mock","local-rule-v1",false,true,true,true,local(capability,safe,false).content(),attempt.error()); } audit.write(0,capability,result,safe,endpoint,reason,(System.nanoTime()-start)/1_000_000); return result; }
    private LlmResult local(String c,String p,boolean f){ return switch(c){case "PLAN"->local.generatePlan(p);case "CODING"->local.generateCodingProposal(p);default->local.generateReview(p);}; }
    private LlmResult external(String c,String p){ return switch(c){case "PLAN"->external.generatePlan(p);case "CODING"->external.generateCodingProposal(p);default->external.generateReview(p);}; }
    public Map<String,Object> status(){ return Map.of("enabled",enabled,"provider",enabled?provider:"local-mock","endpointConfigured",!endpoint.isBlank(),"model",model.isBlank()?"local-rule-v1":model,"mode",enabled?"LLM Enabled":"LLM Disabled"); }
}
