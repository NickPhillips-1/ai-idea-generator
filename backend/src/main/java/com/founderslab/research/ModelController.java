package com.founderslab.research;

import com.founderslab.common.ChatModels;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ModelController {

    private final String model;

    public ModelController(@Value("${AI_MODEL:}") String configured) {
        this.model = ChatModels.pickerDefault(configured);
    }

    @GetMapping("/api/v1/model")
    public ModelResponse current() {
        return new ModelResponse(model, ChatModels.CATALOG);
    }

    public record ModelResponse(String model, List<String> models) {
    }
}
