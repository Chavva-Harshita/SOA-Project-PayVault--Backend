
package com.wallet.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    classes = SoAprojectApiGatewayApplication.class,
    properties = "eureka.client.enabled=false"
)
class SoAprojectApiGatewayApplicationTests {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void contextLoads() {
        assertNotNull(routeLocator);
    }

    @Test
    void authRouteExists() {
        assertTrue(getRouteIds().contains("auth-service"));
    }

    @Test
    void authProfileRouteExists() {
        assertTrue(getRouteIds().contains("auth-profile"));
    }

    @Test
    void walletRouteExists() {
        assertTrue(getRouteIds().contains("wallet-service"));
    }

    @Test
    void transactionRouteExists() {
        assertTrue(getRouteIds().contains("transaction-service"));
    }

    private List<String> getRouteIds() {
        return routeLocator.getRoutes()
                .map(Route::getId)
                .collectList()
                .block();
    }
}
