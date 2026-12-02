package com.vibesphere.api.worlds;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/** Mirrors the browser simulation-core validation so the server rejects the same invalid models. */
class ScenarioModelValidatorTest {

    private static final String VALID = """
        {"variables":[{"key":"demand","label":"D","low":50,"base":100,"high":150}],
         "dependencies":[],"outcome":[{"variable":"demand","weight":1}],"overrides":{}}
        """;

    private static void assertRejected(String json) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> ScenarioModelValidator.validate(json));
        assertEquals(400, e.getStatusCode().value());
    }

    @Test void acceptsAValidModel() {
        assertDoesNotThrow(() -> ScenarioModelValidator.validate(VALID));
    }

    @Test void rejectsMalformedJson() { assertRejected("{not json"); }

    @Test void rejectsNonObjectRoot() { assertRejected("[1,2]"); }

    @Test void rejectsLowAboveBase() {
        assertRejected("{\"variables\":[{\"key\":\"x\",\"label\":\"x\",\"low\":9,\"base\":1,\"high\":2}],\"dependencies\":[],\"outcome\":[],\"overrides\":{}}");
    }

    @Test void rejectsInvalidKey() {
        assertRejected("{\"variables\":[{\"key\":\"Bad Key\",\"label\":\"x\",\"low\":0,\"base\":1,\"high\":2}],\"dependencies\":[],\"outcome\":[],\"overrides\":{}}");
    }

    @Test void rejectsDuplicateKeys() {
        assertRejected("{\"variables\":[{\"key\":\"a\",\"label\":\"x\",\"low\":0,\"base\":1,\"high\":2},{\"key\":\"a\",\"label\":\"x\",\"low\":0,\"base\":1,\"high\":2}],\"dependencies\":[],\"outcome\":[],\"overrides\":{}}");
    }

    @Test void rejectsDependencyCycle() {
        assertRejected("""
            {"variables":[{"key":"a","label":"a","low":0,"base":1,"high":2},{"key":"b","label":"b","low":0,"base":1,"high":2}],
             "dependencies":[{"from":"a","to":"b","weight":1},{"from":"b","to":"a","weight":1}],"outcome":[],"overrides":{}}
            """);
    }

    @Test void rejectsSelfDependency() {
        assertRejected("""
            {"variables":[{"key":"a","label":"a","low":0,"base":1,"high":2}],
             "dependencies":[{"from":"a","to":"a","weight":1}],"outcome":[],"overrides":{}}
            """);
    }

    @Test void rejectsOutcomeReferencingUnknownVariable() {
        assertRejected("{\"variables\":[],\"dependencies\":[],\"outcome\":[{\"variable\":\"ghost\",\"weight\":1}],\"overrides\":{}}");
    }

    @Test void rejectsOverrideOutsideRange() {
        assertRejected("{\"variables\":[{\"key\":\"a\",\"label\":\"a\",\"low\":0,\"base\":1,\"high\":2}],\"dependencies\":[],\"outcome\":[],\"overrides\":{\"a\":99}}");
    }

    @Test void rejectsTooManyVariables() {
        StringBuilder vars = new StringBuilder();
        for (int i = 0; i <= ScenarioModelValidator.MAX_VARIABLES; i++) {
            if (i > 0) vars.append(',');
            vars.append("{\"key\":\"v").append(i).append("\",\"label\":\"v\",\"low\":0,\"base\":1,\"high\":2}");
        }
        assertRejected("{\"variables\":[" + vars + "],\"dependencies\":[],\"outcome\":[],\"overrides\":{}}");
    }
}
