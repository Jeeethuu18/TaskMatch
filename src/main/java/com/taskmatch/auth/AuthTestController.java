package com.taskmatch.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("!prod")
@RequestMapping("/api/test")
public class AuthTestController {

    @GetMapping("/candidate")
    public ResponseEntity<Map<String, String>> candidateEndpoint() {
        return ResponseEntity.ok(Map.of(
                "message", "Candidate endpoint",
                "role", "CANDIDATE"
        ));
    }

    @GetMapping("/employee")
    public ResponseEntity<Map<String, String>> employeeEndpoint() {
        return ResponseEntity.ok(Map.of(
                "message", "Employee endpoint",
                "role", "EMPLOYEE"
        ));
    }

    @GetMapping("/hr")
    public ResponseEntity<Map<String, String>> hrEndpoint() {
        return ResponseEntity.ok(Map.of(
                "message", "HR endpoint",
                "role", "HR"
        ));
    }

    @GetMapping("/manager")
    public ResponseEntity<Map<String, String>> managerEndpoint() {
        return ResponseEntity.ok(Map.of(
                "message", "Manager endpoint",
                "role", "MANAGER"
        ));
    }

    @GetMapping("/admin")
    public ResponseEntity<Map<String, String>> adminEndpoint() {
        return ResponseEntity.ok(Map.of(
                "message", "Admin endpoint",
                "role", "ADMIN"
        ));
    }
}
