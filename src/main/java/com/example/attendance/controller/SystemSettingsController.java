package com.example.attendance.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import com.example.attendance.entity.SystemSettings;
import com.example.attendance.service.SystemSettingsService;

@RestController
@RequestMapping("/api/system/settings")
@PreAuthorize("hasRole('SYSTEM_OWNER')")
public class SystemSettingsController {

    @Autowired
    private SystemSettingsService systemSettingsService;

    @GetMapping
    public ResponseEntity<SystemSettings> getSystemSettings() {
        SystemSettings settings = systemSettingsService.getCurrentSettings();
        return ResponseEntity.ok(settings);
    }

    @PutMapping
    public ResponseEntity<SystemSettings> updateSystemSettings(@RequestBody SystemSettings newSettings) {
        SystemSettings updatedSettings = systemSettingsService.updateSettings(newSettings);
        return ResponseEntity.ok(updatedSettings);
    }

    @PutMapping("/sidebar-color")
    public ResponseEntity<SystemSettings> updateSidebarColor(@RequestBody Map<String, String> request) {
        String color = request.get("color");
        if (color == null || color.isEmpty()) {
            throw new IllegalArgumentException("Color is required");
        }
        
        SystemSettings updatedSettings = systemSettingsService.updateSidebarColor(color);
        return ResponseEntity.ok(updatedSettings);
    }

    @PutMapping("/sidebar-logo")
    public ResponseEntity<SystemSettings> updateSidebarLogo(@RequestBody Map<String, String> request) {
        String logoUrl = request.get("logoUrl");
        // Allow empty string to clear the logo
        if (logoUrl == null) {
            throw new IllegalArgumentException("Logo URL is required");
        }
        
        SystemSettings updatedSettings = systemSettingsService.updateSidebarLogo(logoUrl);
        return ResponseEntity.ok(updatedSettings);
    }

    // Organization-specific settings endpoints
    @GetMapping("/organization/{organizationId}")
    public ResponseEntity<SystemSettings> getOrganizationSettings(@PathVariable Long organizationId) {
        SystemSettings settings = systemSettingsService.getSettingsForOrganization(organizationId);
        return ResponseEntity.ok(settings);
    }

    @PutMapping("/organization/{organizationId}")
    public ResponseEntity<SystemSettings> updateOrganizationSettings(
            @PathVariable Long organizationId,
            @RequestBody SystemSettings newSettings) {
        SystemSettings updatedSettings = systemSettingsService.updateOrganizationSettings(organizationId, newSettings);
        return ResponseEntity.ok(updatedSettings);
    }

    @PutMapping("/organization/{organizationId}/sidebar-color")
    public ResponseEntity<SystemSettings> updateOrganizationSidebarColor(
            @PathVariable Long organizationId,
            @RequestBody Map<String, String> request) {
        String color = request.get("color");
        if (color == null || color.isEmpty()) {
            throw new IllegalArgumentException("Color is required");
        }
        
        SystemSettings updatedSettings = systemSettingsService.updateOrganizationSidebarColor(organizationId, color);
        return ResponseEntity.ok(updatedSettings);
    }

    @PutMapping("/organization/{organizationId}/sidebar-logo")
    public ResponseEntity<SystemSettings> updateOrganizationSidebarLogo(
            @PathVariable Long organizationId,
            @RequestBody Map<String, String> request) {
        String logoUrl = request.get("logoUrl");
        // Allow empty string to clear the logo
        if (logoUrl == null) {
            throw new IllegalArgumentException("Logo URL is required");
        }
        
        SystemSettings updatedSettings = systemSettingsService.updateOrganizationSidebarLogo(organizationId, logoUrl);
        return ResponseEntity.ok(updatedSettings);
    }

    // Exception handler for better error responses
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgumentException(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneralException(Exception ex) {
        return ResponseEntity.internalServerError()
                .body(Map.of("error", "An unexpected error occurred: " + ex.getMessage()));
    }
}