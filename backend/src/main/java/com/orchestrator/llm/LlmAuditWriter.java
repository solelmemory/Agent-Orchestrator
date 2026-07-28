package com.orchestrator.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

@Component
public class LlmAuditWriter {
  private final ObjectMapper json = new ObjectMapper();
  public void write(long taskId, String agent, LlmResult r, String prompt, String endpoint, String reason, long durationMs) {
    try { var now=OffsetDateTime.now(); Path dir=Path.of(System.getProperty("user.dir")).getParent().resolve("agent-artifacts/audit").resolve(now.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))); Files.createDirectories(dir);
      Map<String,Object> row=new LinkedHashMap<>(); row.put("taskId",taskId);row.put("agentName",agent);row.put("provider",r.provider());row.put("model",r.model());row.put("endpointHost",host(endpoint));row.put("sanitized",r.sanitized());row.put("requestHash",hash(prompt));row.put("promptPreview",preview(prompt));row.put("responseHash",hash(r.content()));row.put("responsePreview",preview(r.content()));row.put("success",r.success());row.put("fallbackUsed",r.fallbackUsed());row.put("blockedReason",reason);row.put("durationMs",durationMs);row.put("createdAt",now.toString());
      Files.writeString(dir.resolve("llm-audit-"+System.currentTimeMillis()+".json"),json.writeValueAsString(row),StandardCharsets.UTF_8);
    } catch(Exception ignored) { }
  }
  private String preview(String s){return s==null?"":s.substring(0,Math.min(500,s.length()));} private String host(String s){try{return s==null||s.isBlank()?"":java.net.URI.create(s).getHost();}catch(Exception e){return "";}} private String hash(String s){try{return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((s==null?"":s).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){return "";}}
}
