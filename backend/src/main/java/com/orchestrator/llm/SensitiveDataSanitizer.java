package com.orchestrator.llm;

import org.springframework.stereotype.Component;

@Component
public class SensitiveDataSanitizer {
    public boolean mustBlock(String value) { return value != null && value.matches("(?is).*(\\.env|application-prod\\.ya?ml|BEGIN [A-Z ]*PRIVATE KEY|jdbc:[a-z]+:|password\\s*[=:]|token\\s*[=:]|cookie\\s*[=:]).*"); }
    public String sanitize(String value) {
        if (value == null) return "";
        return value.replaceAll("(?is)(password|secret|token|api[_-]?key|cookie)\\s*[=:]\\s*[^\\s\\n]+", "$1=[REDACTED]")
                .replaceAll("(?i)-----BEGIN [A-Z ]*PRIVATE KEY-----.*?-----END [A-Z ]*PRIVATE KEY-----", "[REDACTED_PRIVATE_KEY]")
                .replaceAll("(?i)(\\d{1,3}\\.){3}\\d{1,3}", "[REDACTED_IP]")
                .replaceAll("(?i)(\\.env|application-prod\\.ya?ml)[^\\n]*", "[REDACTED_SENSITIVE_FILE]");
    }
}
