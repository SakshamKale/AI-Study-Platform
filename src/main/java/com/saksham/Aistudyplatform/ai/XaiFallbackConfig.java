package com.saksham.Aistudyplatform.ai;

import org.springframework.context.annotation.Configuration;

@Configuration
class XaiFallbackConfig {

    XaiFallbackConfig(AiProperties aiProperties, XaiProperties xaiProperties) {
        aiProperties.setXaiApiKey(xaiProperties.getApiKey());
        aiProperties.setXaiBaseUrl(xaiProperties.getBaseUrl());
        aiProperties.setXaiModel(xaiProperties.getModel());
    }
}
