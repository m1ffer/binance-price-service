package io.github.m1ffer.prices.api.swagger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.m1ffer.prices.api.PriceController;
import io.github.m1ffer.prices.service.PriceService;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PriceController.class)
@Import(OpenApiConfiguration.class)
@ImportAutoConfiguration({
        SpringDocConfiguration.class,
        SpringDocConfigProperties.class,
        SpringDocSpecPropertiesConfiguration.class,
        SpringDocWebMvcConfiguration.class,
        MultipleOpenApiSupportConfiguration.class
})
@TestPropertySource(properties = "springdoc.default-flat-param-object=true")
class OpenApiTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PriceService priceService;

    @Test
    void shouldExposeValidOpenApiSpecification() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode root = objectMapper.readTree(json);

        // Info metadata
        JsonNode info = root.path("info");
        assertEquals("Binance Price Service API", info.path("title").asText());
        assertEquals("1.0.0", info.path("version").asText());
        assertFalse(info.path("description").asText().isBlank());

        // All 5 endpoints exist with Prices tag and summary
        JsonNode paths = root.path("paths");
        List<String> expectedPaths = List.of(
                "/api/v1/prices/symbols",
                "/api/v1/prices/latest",
                "/api/v1/prices",
                "/api/v1/prices/statistics",
                "/api/v1/prices/trend"
        );
        for (String path : expectedPaths) {
            JsonNode getOp = paths.path(path).path("get");
            assertFalse(getOp.isMissingNode(), "Missing GET operation for " + path);
            assertFalse(getOp.path("summary").asText().isBlank(), "Missing summary for " + path);
            assertTrue(containsText(getOp.path("tags"), "Prices"), "Missing Prices tag for " + path);
            assertTrue(getOp.path("responses").has("500"), "Missing 500 response for " + path);
        }

        // Flattened query parameters without DTO wrappers or @AssertTrue helper methods
        assertEquals(
                List.of("symbol", "from", "to", "cursor", "size", "direction"),
                parameterNames(paths.path("/api/v1/prices").path("get").path("parameters"))
        );
        assertEquals(
                List.of("symbol", "from", "to"),
                parameterNames(paths.path("/api/v1/prices/statistics").path("get").path("parameters"))
        );
        assertEquals(
                List.of("symbol", "from", "to", "algorithm"),
                parameterNames(paths.path("/api/v1/prices/trend").path("get").path("parameters"))
        );

        // symbols parameter on /latest is array of string (not array of SymbolRequest objects)
        JsonNode latestParams = paths.path("/api/v1/prices/latest").path("get").path("parameters");
        assertEquals(List.of("symbols"), parameterNames(latestParams));
        JsonNode symbolsSchema = latestParams.get(0).path("schema");
        assertEquals("array", symbolsSchema.path("type").asText());
        assertEquals("string", symbolsSchema.path("items").path("type").asText());

        // 400 response is added only on endpoints with parameters
        assertFalse(paths.path("/api/v1/prices/symbols").path("get").path("responses").has("400"));
        assertTrue(paths.path("/api/v1/prices/latest").path("get").path("responses").has("400"));
        assertTrue(paths.path("/api/v1/prices").path("get").path("responses").has("400"));
        assertTrue(paths.path("/api/v1/prices/statistics").path("get").path("responses").has("400"));
        assertTrue(paths.path("/api/v1/prices/trend").path("get").path("responses").has("400"));

        // Polymorphic PriceTrendDetails and concrete detail schemas
        JsonNode schemas = root.path("components").path("schemas");
        assertFalse(schemas.has("SymbolRequest"), "SymbolRequest schema should be removed");

        JsonNode trendDetailsOneOf = schemas.path("PriceTrendDetails").path("oneOf");
        List<String> oneOfRefs = new ArrayList<>();
        trendDetailsOneOf.forEach(node -> oneOfRefs.add(node.path("$ref").asText()));
        assertTrue(oneOfRefs.contains("#/components/schemas/FirstLastTrendDetails"));
        assertTrue(oneOfRefs.contains("#/components/schemas/LinearRegressionTrendDetails"));

        JsonNode firstLastProps = schemas.path("FirstLastTrendDetails").path("properties");
        assertTrue(firstLastProps.has("first"));
        assertTrue(firstLastProps.has("last"));

        JsonNode linearProps = schemas.path("LinearRegressionTrendDetails").path("properties");
        assertTrue(linearProps.has("slope"));
        assertTrue(linearProps.has("relativeChangePercent"));

        // ProblemDetail schemas
        assertNotNull(schemas.path("ProblemDetail").path("properties").get("detail"));
        assertTrue(schemas.has("ValidationProblemDetail"));
        boolean hasErrorsProperty = false;
        for (JsonNode allOfItem : schemas.path("ValidationProblemDetail").path("allOf")) {
            if (allOfItem.path("properties").has("errors")) {
                hasErrorsProperty = true;
            }
        }
        assertTrue(hasErrorsProperty, "ValidationProblemDetail should declare errors property");
    }

    private static List<String> parameterNames(JsonNode paramsNode) {
        List<String> names = new ArrayList<>();
        paramsNode.forEach(param -> names.add(param.path("name").asText()));
        return names;
    }

    private static boolean containsText(JsonNode arrayNode, String expected) {
        for (JsonNode node : arrayNode) {
            if (expected.equals(node.asText())) {
                return true;
            }
        }
        return false;
    }
}
