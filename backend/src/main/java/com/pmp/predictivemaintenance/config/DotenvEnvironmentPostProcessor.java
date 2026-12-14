package com.pmp.predictivemaintenance.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads key-value pairs from a local .env file (if present) into the Spring Environment
 * and System properties with highest priority, ensuring local .env configuration
 * reliably takes precedence over stale host environment variables.
 */
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        File[] candidates = new File[] {
                new File(".env"),
                new File("backend/.env"),
                new File("../.env")
        };

        File envFile = null;
        for (File candidate : candidates) {
            if (candidate.isFile() && candidate.exists()) {
                envFile = candidate;
                break;
            }
        }

        if (envFile == null) {
            return;
        }

        Map<String, Object> dotenvProps = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(envFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eqIdx = line.indexOf('=');
                if (eqIdx > 0) {
                    String key = line.substring(0, eqIdx).trim();
                    String val = line.substring(eqIdx + 1).trim();
                    if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                        val = val.substring(1, val.length() - 1);
                    }
                    dotenvProps.put(key, val);
                    System.setProperty(key, val);
                }
            }
        } catch (IOException ignored) {
        }

        if (!dotenvProps.isEmpty()) {
            if (dotenvProps.containsKey("GEMINI_API_KEY")) {
                String key = (String) dotenvProps.get("GEMINI_API_KEY");
                dotenvProps.put("spring.ai.google.genai.api-key", key);
                dotenvProps.put("spring.ai.google.genai.embedding.api-key", key);
                System.setProperty("spring.ai.google.genai.api-key", key);
                System.setProperty("spring.ai.google.genai.embedding.api-key", key);
            }
            environment.getPropertySources().addFirst(new MapPropertySource("dotenvFileProperties", dotenvProps));
        }
    }
}
