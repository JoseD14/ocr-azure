package com.ocr.service;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.enterprise.context.ApplicationScoped;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

@ApplicationScoped
public class LlamaService {
    
    private static final Logger LOG = Logger.getLogger(LlamaService.class.getName());
    
    @ConfigProperty(name = "huggingface.api.token")
    String apiToken;
    
    @ConfigProperty(name = "huggingface.api.base-url")
    String baseUrl;
    
    @ConfigProperty(name = "huggingface.api.fixed-prompt")
    String fixedPrompt;
    
    @ConfigProperty(name = "huggingface.api.timeout", defaultValue = "60000")
    int timeout;
    
    public String generateResponseWithFixedPrompt() {
        return callHuggingFaceApi(fixedPrompt);
    }
    
    private String callHuggingFaceApi(String prompt) {
        HttpURLConnection connection = null;
        try {
            LOG.info("Enviando prompt fijo a Llama 3.1-8B: " + prompt.substring(0, Math.min(50, prompt.length())) + "...");
            
            // Crear conexión HTTP
            java.net.URI uri = java.net.URI.create(baseUrl);
            URL url = uri.toURL();
            connection = (HttpURLConnection) url.openConnection();
            
            // Configurar conexión
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + apiToken);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setDoOutput(true);
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            
            // Crear JSON del request (formato completions)
            JSONObject requestJson = new JSONObject();
            requestJson.put("model", "meta-llama/Meta-Llama-3.1-8B");
            requestJson.put("prompt", prompt);
            requestJson.put("max_tokens", 200);
            requestJson.put("temperature", 0.7);
            requestJson.put("top_p", 0.9);
            
            // Enviar request
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = requestJson.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            // Leer respuesta
            int responseCode = connection.getResponseCode();
            LOG.info("Código de respuesta HTTP: " + responseCode);
            
            BufferedReader reader;
            if (responseCode >= 200 && responseCode < 300) {
                reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
            } else {
                reader = new BufferedReader(new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8));
            }
            
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();
            
            String responseBody = response.toString();
            LOG.info("Respuesta cruda recibida: " + responseBody.substring(0, Math.min(200, responseBody.length())) + "...");
            
            // Procesar respuesta
            if (responseCode >= 200 && responseCode < 300) {
                return processSuccessResponse(responseBody, prompt);
            } else {
                return processErrorResponse(responseBody, responseCode);
            }
            
        } catch (Exception e) {
            LOG.severe("Error al conectar con Hugging Face API: " + e.getMessage());
            e.printStackTrace();
            return "Error interno al procesar la solicitud: " + e.getMessage();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
    
    private String processSuccessResponse(String responseBody, String originalPrompt) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);
            
            // Formato de respuesta de completions API
            if (jsonResponse.has("choices")) {
                JSONArray choices = jsonResponse.getJSONArray("choices");
                if (choices.length() > 0) {
                    JSONObject firstChoice = choices.getJSONObject(0);
                    if (firstChoice.has("text")) {
                        String generatedText = firstChoice.getString("text").trim();
                        
                        if (!generatedText.isEmpty()) {
                            LOG.info("Respuesta generada exitosamente, longitud: " + generatedText.length());
                            return generatedText;
                        }
                    }
                }
            }
            
            // Verificar si hay error
            if (jsonResponse.has("error")) {
                String error = jsonResponse.getString("error");
                LOG.warning("Error de Hugging Face API: " + error);
                return "Error del modelo: " + error;
            }
            
            return "No se pudo generar una respuesta válida del modelo.";
            
        } catch (Exception e) {
            LOG.severe("Error al procesar respuesta JSON: " + e.getMessage());
            return "Error al procesar la respuesta del modelo: " + e.getMessage();
        }
    }
    
    private String processErrorResponse(String responseBody, int responseCode) {
        LOG.warning("Error HTTP " + responseCode + ": " + responseBody);
        
        try {
            JSONObject errorJson = new JSONObject(responseBody);
            if (errorJson.has("error")) {
                return "Error del servidor: " + errorJson.getString("error");
            }
        } catch (Exception e) {
            // Si no es JSON válido, devolver mensaje genérico
        }
        
        return "Error HTTP " + responseCode + ": " + responseBody;
    }
    
    /**
     * Método para verificar si el servicio está funcionando
     */
    public boolean isServiceAvailable() {
        try {
            String testResponse = callHuggingFaceApi("Test");
            return !testResponse.contains("Error") && 
                   !testResponse.contains("modelo está cargándose");
        } catch (Exception e) {
            return false;
        }
    }
}