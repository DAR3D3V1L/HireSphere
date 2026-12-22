package com.jobportal.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class OpenAiResponsesClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Value("${openai.api-key}")
    private String apiKey;

    @Value("${openai.model}")
    private String defaultModel;

    @Value("${openai.base-url}")
    private String baseUrl; // e.g. https://api.openai.com/v1

    public OpenAiResponsesClient(ObjectMapper objectMapper) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
    }

    /**
     * Calls OpenAI Responses API and returns the first output_text "text" as a String.
     * For v1 extraction we expect this text to be a valid JSON string.
     */
    public String generateJsonFromPrompt(String prompt) throws IOException, InterruptedException {
        ObjectNode req = objectMapper.createObjectNode();
        req.put("model", defaultModel);
        req.put("temperature", 0);
        req.put("input", prompt);

        ObjectNode responseFormat = req.putObject("response_format");
        responseFormat.put("type", "json_object");

        // Keep responses deterministic and compact.
        req.put("max_output_tokens", 900);

        String url = baseUrl.endsWith("/") ? (baseUrl + "responses") : (baseUrl + "/responses");

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(70))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(req.toString()))
                .build();

        HttpResponse<String> resp = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException("OpenAI request failed. status=" + resp.statusCode() + ", body=" + resp.body());
        }

        JsonNode root = objectMapper.readTree(resp.body());
        JsonNode output = root.get("output");
        if (output == null || !output.isArray() || output.isEmpty()) {
            throw new IOException("OpenAI response missing output array: " + resp.body());
        }

        for (JsonNode outputItem : output) {
            // Typical shape:
            // outputItem.type == "message"
            // outputItem.content[] contains { type: "output_text", text: "..." }
            if (outputItem.has("content") && outputItem.get("content").isArray()) {
                for (JsonNode contentItem : outputItem.get("content")) {
                    if ("output_text".equals(contentItem.path("type").asText())) {
                        String text = contentItem.path("text").asText(null);
                        if (text != null) {
                            return text;
                        }
                    }
                }
            }
        }

        // Fallback: search for any output_text.text field.
        return findFirstOutputText(root);
    }

    private String findFirstOutputText(JsonNode node) {
        if (node == null) return null;
        if (node.isObject()) {
            if ("output_text".equals(node.path("type").asText()) && node.has("text")) {
                String text = node.path("text").asText(null);
                if (text != null) return text;
            }
            var it = node.fields();
            while (it.hasNext()) {
                var entry = it.next();
                String maybe = findFirstOutputText(entry.getValue());
                if (maybe != null) return maybe;
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                String maybe = findFirstOutputText(child);
                if (maybe != null) return maybe;
            }
        }
        return null;
    }
}

