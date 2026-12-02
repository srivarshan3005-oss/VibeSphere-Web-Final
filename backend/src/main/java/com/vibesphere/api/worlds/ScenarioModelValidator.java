package com.vibesphere.api.worlds;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Server-side checks for a scenario model, mirroring the browser simulation core
 * (web/src/lib/worlds/simulation.ts). Invalid models are rejected before they are stored, so stored
 * data can always be simulated. Structure only: the server does not run simulations.
 */
final class ScenarioModelValidator {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern KEY = Pattern.compile("^[a-z][a-z0-9_]{0,39}$");
    static final int MAX_VARIABLES = 100;
    static final int MAX_DEPENDENCIES = 500;

    private ScenarioModelValidator() {}

    static void validate(String json) {
        JsonNode root;
        try {
            root = JSON.readTree(json);
        } catch (Exception e) {
            throw bad("modelJson must be valid JSON");
        }
        if (root == null || !root.isObject()) throw bad("modelJson must be a JSON object");

        Map<String, double[]> ranges = new HashMap<>();
        JsonNode vars = root.path("variables");
        if (!vars.isArray()) throw bad("variables must be an array");
        if (vars.size() > MAX_VARIABLES) throw bad("too many variables (max " + MAX_VARIABLES + ")");
        for (JsonNode v : vars) {
            String key = v.path("key").asText("");
            if (!KEY.matcher(key).matches()) throw bad("invalid variable key: \"" + key + "\"");
            if (ranges.containsKey(key)) throw bad("duplicate variable key: \"" + key + "\"");
            double low = num(v, "low", key), base = num(v, "base", key), high = num(v, "high", key);
            if (!(low <= base && base <= high)) throw bad("variable \"" + key + "\" must satisfy low <= base <= high");
            ranges.put(key, new double[]{low, base, high});
        }

        JsonNode deps = root.path("dependencies");
        if (!deps.isArray()) throw bad("dependencies must be an array");
        if (deps.size() > MAX_DEPENDENCIES) throw bad("too many dependencies (max " + MAX_DEPENDENCIES + ")");
        Map<String, Set<String>> graph = new HashMap<>();
        for (JsonNode d : deps) {
            String from = d.path("from").asText(""), to = d.path("to").asText("");
            if (!ranges.containsKey(from) || !ranges.containsKey(to)) throw bad("dependency references an unknown variable");
            if (from.equals(to)) throw bad("a variable cannot depend on itself");
            if (!d.path("weight").isNumber() || !Double.isFinite(d.path("weight").asDouble())) throw bad("dependency weight must be a finite number");
            graph.computeIfAbsent(from, k -> new HashSet<>()).add(to);
        }
        if (hasCycle(graph)) throw bad("dependencies must not contain cycles");

        JsonNode outcome = root.path("outcome");
        if (!outcome.isArray()) throw bad("outcome must be an array");
        for (JsonNode t : outcome) {
            if (!ranges.containsKey(t.path("variable").asText(""))) throw bad("outcome references an unknown variable");
            if (!t.path("weight").isNumber()) throw bad("outcome weight must be a number");
        }

        JsonNode overrides = root.path("overrides");
        if (!overrides.isObject()) throw bad("overrides must be an object");
        Iterator<Map.Entry<String, JsonNode>> it = overrides.fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> e = it.next();
            double[] r = ranges.get(e.getKey());
            if (r == null) throw bad("override references an unknown variable");
            double x = e.getValue().asDouble(Double.NaN);
            if (!e.getValue().isNumber() || !(x >= r[0] && x <= r[2])) throw bad("override for \"" + e.getKey() + "\" must be within its low..high range");
        }
    }

    private static double num(JsonNode v, String field, String key) {
        JsonNode n = v.path(field);
        if (!n.isNumber() || !Double.isFinite(n.asDouble())) throw bad("variable \"" + key + "\" must have finite numbers");
        return n.asDouble();
    }

    private static boolean hasCycle(Map<String, Set<String>> graph) {
        Map<String, Integer> state = new HashMap<>(); // 1 visiting, 2 done
        for (String n : graph.keySet()) if (dfs(n, graph, state)) return true;
        return false;
    }

    private static boolean dfs(String n, Map<String, Set<String>> g, Map<String, Integer> state) {
        Integer s = state.get(n);
        if (s != null && s == 1) return true;
        if (s != null && s == 2) return false;
        state.put(n, 1);
        for (String next : g.getOrDefault(n, Set.of())) if (dfs(next, g, state)) return true;
        state.put(n, 2);
        return false;
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
