package com.founderslab.common;

import java.util.List;

public final class ChatModels {

    public static final String PICKER_DEFAULT = "gpt-6.2-astra";

    public static final List<String> CATALOG = List.of(
            "gpt-6.2-astra",
            "gpt-6.2-sol",
            "gpt-6.1-sol",
            "gpt-6.1-terra",
            "gpt-6-astra",
            "gpt-6-sol",
            "gpt-6-luna",
            "gpt-5.6-sol"
    );

    private ChatModels() {
    }

    public static String pickerDefault(String configured) {
        String resolved = ModelName.resolve(configured);
        if (CATALOG.contains(resolved)) {
            return resolved;
        }
        return PICKER_DEFAULT;
    }

    public static boolean allowed(String model) {
        return CATALOG.contains(model);
    }
}
