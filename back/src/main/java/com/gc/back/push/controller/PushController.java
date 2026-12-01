package com.gc.back.push.controller;

import com.gc.back.common.response.ApiResponse;
import com.gc.back.push.dto.ClavePushResponse;
import com.gc.back.push.dto.EndpointPushRequest;
import com.gc.back.push.dto.EstadoPushResponse;
import com.gc.back.push.dto.SuscripcionPushRequest;
import com.gc.back.push.service.PushService;
import com.gc.back.security.UsuarioPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Avisos push", description = "Suscripciones del navegador para recibir avisos con la app cerrada")
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final PushService pushService;

    @Operation(summary = "Clave pública VAPID; activo=false si el servidor no tiene push")
    @GetMapping("/clave")
    public ResponseEntity<ApiResponse<ClavePushResponse>> clave() {
        return ResponseEntity.ok(ApiResponse.ok("Clave de avisos", pushService.clave()));
    }

    @Operation(summary = "Activa los avisos en este navegador para mi cuenta")
    @PostMapping("/suscripcion")
    public ResponseEntity<ApiResponse<EstadoPushResponse>> suscribir(
            @Valid @RequestBody SuscripcionPushRequest request, @AuthenticationPrincipal UsuarioPrincipal actual) {
        return ResponseEntity.ok(ApiResponse.ok("Avisos activados en este dispositivo", pushService.guardar(request, actual)));
    }

    @Operation(summary = "¿Este navegador recibe mis avisos?")
    @PostMapping("/suscripcion/estado")
    public ResponseEntity<ApiResponse<EstadoPushResponse>> estado(
            @Valid @RequestBody EndpointPushRequest request, @AuthenticationPrincipal UsuarioPrincipal actual) {
        return ResponseEntity.ok(ApiResponse.ok("Estado de los avisos", pushService.estado(request.endpoint(), actual)));
    }

    @Operation(summary = "Apaga los avisos en este navegador")
    @DeleteMapping("/suscripcion")
    public ResponseEntity<ApiResponse<Void>> desuscribir(
            @Valid @RequestBody EndpointPushRequest request, @AuthenticationPrincipal UsuarioPrincipal actual) {
        pushService.borrar(request.endpoint(), actual);
        return ResponseEntity.ok(ApiResponse.ok("Avisos apagados en este dispositivo"));
    }
}
