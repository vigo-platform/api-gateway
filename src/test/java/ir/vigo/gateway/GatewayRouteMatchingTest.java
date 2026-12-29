package ir.vigo.gateway;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webflux.autoconfigure.WebFluxProperties;
import org.springframework.cloud.gateway.handler.predicate.MethodRoutePredicateFactory;
import org.springframework.cloud.gateway.handler.predicate.PathRoutePredicateFactory;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayRouteMatchingTest {
    private static final URI USER = URI.create("http://user:8081");
    private static final URI NOTIFICATION = URI.create("http://notification:8085");
    private static GenericApplicationContext context;
    private static List<Route> routes;

    @BeforeAll static void createRoutes() {
        context = new GenericApplicationContext();
        context.registerBean(PathRoutePredicateFactory.class,
                () -> new PathRoutePredicateFactory(new WebFluxProperties()));
        context.registerBean(MethodRoutePredicateFactory.class, MethodRoutePredicateFactory::new);
        context.refresh();
        var settings = new GatewayRoutes.Settings(URI.create("http://auth:8080"), "/api/v1/auth", "/.well-known/jwks.json",
                USER, "/api/v1/users", "/api/v1/coaches", "/api/v1/admin", "/api/v1/program-catalog",
                URI.create("http://storage:8083"), "/api/v1/files", 5000,
                NOTIFICATION, "/api/v1/notification", URI.create("http://order:8086"), "/api/v1/orders");
        routes = new GatewayRoutes().serviceRoutes(new RouteLocatorBuilder(context), settings)
                .getRoutes().collectList().block();
    }

    @AfterAll static void closeContext() {
        if (context != null) context.close();
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/users/me, user",
            "GET, /api/v1/coaches/me/profile, user",
            "GET, /api/v1/admin, user",
            "GET, /api/v1/admin/dashboard, user",
            "GET, /api/v1/admin/coaches/applications, user",
            "GET, /api/v1/program-catalog/exercises?q=squat, user",
            "GET, /api/v1/program-catalog/foods, user",
            "GET, /api/v1/program-catalog/supplements, user",
            "GET, /api/v1/notification/notifications, notification",
            "GET, /api/v1/notification/notifications/unread-count, notification",
            "PATCH, /api/v1/notification/notifications/00000000-0000-0000-0000-000000000001/read, notification"
    })
    void matchesExactlyOneExpectedUpstream(String method, String path, String service) {
        assertThat(matchingRoutes(HttpMethod.valueOf(method), path)).singleElement().satisfies(route -> {
            assertThat(route.getId()).isEqualTo(service);
            assertThat(route.getUri()).isEqualTo("user".equals(service) ? USER : NOTIFICATION);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/admin-other/dashboard", "/api/v1/admin/%2e%2e/private",
            "/api/v1/program-catalog-other/exercises", "/api/v1/notification-other/notifications",
            "/internal/v1/notification"})
    void doesNotMatchOutsideConfiguredPrefixes(String path) {
        assertThat(matchingRoutes(HttpMethod.GET, path)).isEmpty();
    }

    private static List<Route> matchingRoutes(HttpMethod method, String path) {
        return routes.stream().filter(route -> {
            var exchange = MockServerWebExchange.from(MockServerHttpRequest.method(method, URI.create(path)).build());
            return Boolean.TRUE.equals(Mono.from(route.getPredicate().apply(exchange)).block());
        }).toList();
    }
}
