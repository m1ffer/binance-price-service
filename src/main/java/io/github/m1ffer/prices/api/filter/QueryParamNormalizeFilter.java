package io.github.m1ffer.prices.api.filter;

import io.github.m1ffer.prices.util.Normalizer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Component
public class QueryParamNormalizeFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        filterChain.doFilter(new NormalizedRequestWrapper(request), response);
    }

    private static final class NormalizedRequestWrapper extends HttpServletRequestWrapper {
        private final Map<String, String[]> cachedParameterMap;

        NormalizedRequestWrapper(HttpServletRequest request) {
            super(request);
            this.cachedParameterMap = normalizeMap(request.getParameterMap());
        }

        @Override
        public String getParameter(String name) {
            String[] values = getParameterValues(name);
            return values != null ? values[0] : null;
        }

        @Override
        public String[] getParameterValues(String name) {
            return name != null ? cachedParameterMap.get(name) : null;
        }

        @Override
        public Enumeration<String> getParameterNames() {
            return Collections.enumeration(cachedParameterMap.keySet());
        }

        @Override
        public Map<String, String[]> getParameterMap() {
            return cachedParameterMap;
        }

        private static Map<String, String[]> normalizeMap(Map<String, String[]> parameterMap) {
            Map<String, String[]> result = new HashMap<>();
            for (Map.Entry<String, String[]> entry : parameterMap.entrySet()) {
                String[] normalized = normalizeArray(entry.getValue());
                if (normalized != null) {
                    result.put(entry.getKey(), normalized);
                }
            }
            return Map.copyOf(result);
        }

        private static String[] normalizeArray(String[] values) {
            if (values == null) {
                return null;
            }
            String[] normalized = Arrays.stream(values)
                    .map(Normalizer::defaultNormalize)
                    .filter(Objects::nonNull)
                    .toArray(String[]::new);
            return normalized.length == 0 ? null : normalized;
        }
    }
}
