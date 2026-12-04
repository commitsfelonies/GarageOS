package com.garageos;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ArchitectureTests {

    @Test
    void verifiesModularMonolithBoundaries() {
        ApplicationModules.of(GarageOsApplication.class).verify();
    }
}
