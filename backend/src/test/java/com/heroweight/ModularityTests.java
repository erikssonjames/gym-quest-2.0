package com.heroweight;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {

    /** Fails when a module reaches into another module's internals or modules form a cycle. */
    @Test
    void modulesRespectTheirBoundaries() {
        ApplicationModules.of(HeroWeightApplication.class).verify();
    }
}
