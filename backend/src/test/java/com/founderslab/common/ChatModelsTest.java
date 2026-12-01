package com.founderslab.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ChatModelsTest {

    @Test
    void anAllowlistedConfigurationStaysTheDefault() {
        assertEquals("gpt-6.2-sol", ChatModels.pickerDefault("gpt-6.2-sol"));
        assertEquals(
                List.of(
                        "gpt-6.2-astra",
                        "gpt-6.2-sol",
                        "gpt-6.1-sol",
                        "gpt-6.1-terra",
                        "gpt-6-astra",
                        "gpt-6-sol",
                        "gpt-6-luna",
                        "gpt-5.6-sol"
                ),
                ChatModels.CATALOG
        );
    }

    @Test
    void aModelOutsideTheCatalogIsClamped() {
        assertEquals("gpt-6.2-astra", ChatModels.pickerDefault("gpt-5.4"));
        assertEquals("gpt-6.2-astra", ChatModels.pickerDefault("gpt-5-mini"));
        assertEquals("gpt-6.2-astra", ChatModels.pickerDefault("  "));
        assertFalse(ChatModels.allowed("gpt-5.4"));
        assertFalse(ChatModels.allowed("gpt-5-mini"));
        assertFalse(ChatModels.CATALOG.contains("gpt-5.4"));
    }
}
