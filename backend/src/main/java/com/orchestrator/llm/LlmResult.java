package com.orchestrator.llm;

public record LlmResult(String provider, String model, boolean externalCall, boolean sanitized, boolean fallbackUsed, boolean success, String content, String error) {
    public String metadata() { return "- Provider: " + provider + "\n- Model: " + model + "\n- Sanitized: " + sanitized + "\n- External Call: " + externalCall + "\n- Fallback Used: " + fallbackUsed + "\n"; }
}
