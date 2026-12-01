package com.founderslab.integration.ai;

import com.founderslab.common.ModelName;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.stereotype.Component;

@Component
@Conditional(OpenAiProvider.Configured.class)
public class OpenAiProvider implements AIProvider {

    private final ChatClient chatClient;
    private final OpenAiChatOptions defaults;

    public OpenAiProvider(
            @Value("${AI_API_KEY}") String apiKey,
            @Value("${AI_MODEL:}") String model
    ) {
        this.defaults = OpenAiChatOptions.builder()
                .apiKey(apiKey)
                .model(ModelName.resolve(model))
                .build();
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .options(defaults)
                .build();
        this.chatClient = ChatClient.create(chatModel);
    }

    @Override
    public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
        return generateStructuredResponse(prompt, responseType, null);
    }

    @Override
    public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
        return chatClient.prompt()
                .options(requestOptions(defaults, model))
                .user(prompt)
                .call()
                .entity(responseType);
    }

    static OpenAiChatOptions.Builder requestOptions(OpenAiChatOptions defaults, String model) {
        String resolved = model == null || model.isBlank() ? defaults.getModel() : model;
        return defaults.mutate().model(resolved);
    }

    public static final class Configured implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String apiKey = context.getEnvironment().getProperty("AI_API_KEY", "");
            String fixtures = context.getEnvironment().getProperty("founderslab.e2e.fixtures", "false");
            return !apiKey.isBlank() && !"true".equals(fixtures);
        }
    }
}
