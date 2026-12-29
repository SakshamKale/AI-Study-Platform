package com.saksham.Aistudyplatform.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "ai.gemini")
public class AiProperties {

    private String apiKey = "";
    private String baseUrl;
    private String model;
    private String embeddingModel;
    private int embeddingDimensions = 768;
    private int embeddingBatchSize = 32;
    private long connectTimeoutMs;
    private long readTimeoutMs;
    private int maxRetries;
    private long retryDelayMs;
    private int maxOutputTokens;
    private Integer thinkingBudget;
    private String thinkingLevel;
    private String xaiApiKey = "";
    private String xaiBaseUrl = "https://api.x.ai/v1";
    private String xaiModel = "grok-4.7";

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public void setEmbeddingModel(String embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public int getEmbeddingDimensions() {
        return embeddingDimensions;
    }

    public void setEmbeddingDimensions(int embeddingDimensions) {
        this.embeddingDimensions = embeddingDimensions;
    }

    public int getEmbeddingBatchSize() {
        return embeddingBatchSize;
    }

    public void setEmbeddingBatchSize(int embeddingBatchSize) {
        this.embeddingBatchSize = embeddingBatchSize;
    }

    public long getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(long connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public long getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(long readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public long getRetryDelayMs() {
        return retryDelayMs;
    }

    public void setRetryDelayMs(long retryDelayMs) {
        this.retryDelayMs = retryDelayMs;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public Integer getThinkingBudget() {
        return thinkingBudget;
    }

    public void setThinkingBudget(Integer thinkingBudget) {
        this.thinkingBudget = thinkingBudget;
    }

    public String getThinkingLevel() {
        return thinkingLevel;
    }

    public void setThinkingLevel(String thinkingLevel) {
        this.thinkingLevel = thinkingLevel;
    }

    public String getXaiApiKey() {
        return xaiApiKey;
    }

    public void setXaiApiKey(String xaiApiKey) {
        this.xaiApiKey = xaiApiKey;
    }

    public String getXaiBaseUrl() {
        return xaiBaseUrl;
    }

    public void setXaiBaseUrl(String xaiBaseUrl) {
        this.xaiBaseUrl = xaiBaseUrl;
    }

    public String getXaiModel() {
        return xaiModel;
    }

    public void setXaiModel(String xaiModel) {
        this.xaiModel = xaiModel;
    }
}
