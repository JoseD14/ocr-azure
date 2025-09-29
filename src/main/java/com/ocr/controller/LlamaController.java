package com.ocr.controller;

import com.ocr.service.LlamaService;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.HashMap;
import java.util.logging.Logger;

@Path("/api/llama")
@Produces(MediaType.APPLICATION_JSON)
public class LlamaController {
    
    private static final Logger LOG = Logger.getLogger(LlamaController.class.getName());
    
    @Inject
    LlamaService llamaService;
    
    @ConfigProperty(name = "huggingface.api.fixed-prompt")
    String fixedPrompt;
    
    /**
     * Endpoint para generar respuesta con el prompt fijo configurado
     */
    @GET
    @Path("/generate")
    public Response generateWithFixedPrompt() {
        try {
            LOG.info("Generando respuesta con prompt fijo configurado");
            
            String response = llamaService.generateResponseWithFixedPrompt();
            
            Map<String, Object> result = new HashMap<>();
            result.put("prompt", fixedPrompt);
            result.put("response", response);
            result.put("success", true);
            result.put("model", "meta-llama/Llama-3.1-8B-Instruct");
            
            return Response.ok(result).build();
            
        } catch (Exception e) {
            LOG.severe("Error en generateWithFixedPrompt: " + e.getMessage());
            return Response.status(500)
                .entity(Map.of(
                    "error", "Error interno del servidor: " + e.getMessage(),
                    "success", false,
                    "model", "meta-llama/Llama-3.1-8B-Instruct"
                ))
                .build();
        }
    }
    
    /**
     * Endpoint para verificar el estado del servicio
     */
    @GET
    @Path("/status")
    public Response getStatus() {
        try {
            boolean isAvailable = llamaService.isServiceAvailable();
            
            Map<String, Object> result = new HashMap<>();
            result.put("serviceAvailable", isAvailable);
            result.put("model", "meta-llama/Llama-3.1-8B-Instruct");
            result.put("status", isAvailable ? "ready" : "loading or error");
            result.put("fixedPrompt", fixedPrompt);
            result.put("endpoint", "GET /api/llama/generate");
            
            return Response.ok(result).build();
            
        } catch (Exception e) {
            LOG.severe("Error al verificar estado del servicio: " + e.getMessage());
            return Response.status(500)
                .entity(Map.of(
                    "error", "Error al verificar el estado del servicio",
                    "serviceAvailable", false,
                    "status", "error"
                ))
                .build();
        }
    }
    
    /**
     * Endpoint de información del servicio
     */
    @GET
    @Path("/info")
    public Response getInfo() {
        Map<String, Object> result = new HashMap<>();
        result.put("message", "Servicio Llama 3.1-8B funcionando");
        result.put("model", "meta-llama/Llama-3.1-8B-Instruct");
        result.put("description", "Servicio que usa Llama 3.1-8B-Instruct con un prompt fijo configurado en application.properties");
        result.put("fixedPrompt", fixedPrompt);
        result.put("endpoints", Map.of(
            "generate", "GET /api/llama/generate - Genera respuesta con prompt fijo",
            "status", "GET /api/llama/status - Verifica estado del servicio",
            "info", "GET /api/llama/info - Información del servicio"
        ));
        
        return Response.ok(result).build();
    }
}