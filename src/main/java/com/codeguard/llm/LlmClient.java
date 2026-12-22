package com.codeguard.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public LlmClient(RestClient.Builder builder,
                     @Value("${llm.base-url}") String baseUrl,
                     @Value("${llm.api-key:}") String apiKey,
                     @Value("${llm.model}") String model,
                     @Value("${llm.timeout-seconds:20}") int timeoutSeconds) {
        this.apiKey = apiKey;
        this.model = model;

        // 连接和读取超时，避免大模型卡住扫描线程
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutSeconds * 1000);
        factory.setReadTimeout(timeoutSeconds * 1000);

        this.restClient = builder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /** 没有配置 Key 就不调大模型，走降级 */
    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * 让大模型解释一条问题并给修复建议；任何失败都返回 null，不影响扫描结果
     */
    public String explainIssue(String ruleName, String riskLevel, int line, String snippet, String message) {
        if (!isEnabled()) {
            return null;
        }
        try {
            String prompt = "下面这段 Java 代码被静态扫描规则命中，请用中文说明风险并给出修复示例：\n"
                    + "规则：" + ruleName + "（风险等级 " + riskLevel + "，第 " + line + " 行）\n"
                    + "命中代码：" + snippet + "\n"
                    + "规则说明：" + message + "\n"
                    + "要求：1. 用一两句话说明为什么有风险、可能造成什么后果；2. 给出修改后的正确写法；总字数不超过 200 字。";

            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.2,
                    "messages", List.of(
                            Map.of("role", "system", "content", "你是一名严谨的 Java 代码安全审查专家。"),
                            Map.of("role", "user", "content", prompt)
                    )
            );

            JsonNode root = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (root == null) {
                return null;
            }
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            return content.isBlank() ? null : content.trim();
        } catch (Exception e) {
            log.warn("调用大模型失败，本次不生成 AI 建议：{}", e.getMessage());
            return null;
        }
    }
}
