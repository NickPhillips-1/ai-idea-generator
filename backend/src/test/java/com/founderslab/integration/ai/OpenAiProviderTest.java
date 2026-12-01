package com.founderslab.integration.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiChatOptions;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenAiProviderTest {

    @Test
    void requestOptionsKeepTheApiKeyWhenTheModelChanges() {
        OpenAiChatOptions defaults = OpenAiChatOptions.builder()
                .apiKey("sk-test")
                .model("gpt-5-mini")
                .build();

        OpenAiChatOptions request = OpenAiProvider.requestOptions(defaults, "gpt-5").build();

        assertEquals("sk-test", request.getApiKey());
        assertEquals("gpt-5", request.getModel());
    }

    @Test
    void aBlankOverrideKeepsTheConstructorModel() {
        OpenAiChatOptions defaults = OpenAiChatOptions.builder()
                .apiKey("sk-test")
                .model("gpt-5")
                .build();

        OpenAiChatOptions request = OpenAiProvider.requestOptions(defaults, null).build();

        assertEquals("sk-test", request.getApiKey());
        assertEquals("gpt-5", request.getModel());
    }
}
