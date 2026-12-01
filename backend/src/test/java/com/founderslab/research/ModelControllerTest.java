package com.founderslab.research;

import com.founderslab.common.ChatModels;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModelControllerTest {

    @Test
    void theCatalogStaysClosedWhenTheConfiguredModelIsOutsideIt() {
        ModelController.ModelResponse response = new ModelController("gpt-5.4").current();

        assertEquals("gpt-6.2-astra", response.model());
        assertEquals(ChatModels.CATALOG, response.models());
    }
}
