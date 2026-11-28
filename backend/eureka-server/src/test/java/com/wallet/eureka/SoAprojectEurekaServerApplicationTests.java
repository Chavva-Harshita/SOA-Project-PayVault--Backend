
package com.wallet.eureka;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SoAprojectEurekaServerApplicationTests {

    @Autowired
    private Environment environment;

    @Test
    void contextLoads() {
        assertNotNull(environment);
    }

    @Test
    void serverPortIsCorrect() {
        assertEquals("8761", environment.getProperty("server.port"));
    }

    @Test
    void eurekaRegistrationIsDisabled() {
        assertEquals("false",
                environment.getProperty("eureka.client.register-with-eureka"));
    }

    @Test
    void eurekaRegistryFetchIsDisabled() {
        assertEquals("false",
                environment.getProperty("eureka.client.fetch-registry"));
    }
}
