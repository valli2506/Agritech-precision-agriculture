
package com.agriculture.farm.controller;

import com.agriculture.farm.entity.Farm;
import com.agriculture.farm.service.FarmService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/farms")
public class FarmController {

    private final FarmService farmService;

    public FarmController(FarmService farmService) {
        this.farmService = farmService;
    }

    // ADMIN only
    @PostMapping
    public ResponseEntity<Farm> createFarm(
            @RequestBody Farm farm,
            @RequestHeader("X-Authenticated-Role") String role) {

        requireAdmin(role);

        Farm createdFarm = farmService.createFarm(farm);

        return new ResponseEntity<>(createdFarm, HttpStatus.CREATED);
    }

    // ADMIN: All farms
    // FARMER: Own farms only
    @GetMapping
    public ResponseEntity<List<Farm>> getAllFarms(
            @RequestHeader("X-Authenticated-Role") String role,
            @RequestHeader("X-Authenticated-User-Id") Long userId) {

        if (isAdmin(role)) {
            return ResponseEntity.ok(farmService.getAllFarms());
        }

        return ResponseEntity.ok(
                farmService.getFarmsByFarmerId(userId)
        );
    }

    // ADMIN: Any farm
    // FARMER: Own farm only
    @GetMapping("/{id}")
    public ResponseEntity<Farm> getFarmById(
            @PathVariable Long id,
            @RequestHeader("X-Authenticated-Role") String role,
            @RequestHeader("X-Authenticated-User-Id") Long userId) {

        Farm farm = farmService.getFarmById(id);

        if (!isAdmin(role)) {
            requireFarmer(role);

            if (!farm.getFarmerId().equals(userId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You cannot access another farmer's farm"
                );
            }
        }

        return ResponseEntity.ok(farm);
    }

    // ADMIN: Any farmer's farms
    // FARMER: Own farmer ID only
    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<Farm>> getFarmsByFarmerId(
            @PathVariable Long farmerId,
            @RequestHeader("X-Authenticated-Role") String role,
            @RequestHeader("X-Authenticated-User-Id") Long userId) {

        if (!isAdmin(role)) {
            requireFarmer(role);

            if (!farmerId.equals(userId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You cannot access another farmer's farms"
                );
            }
        }

        return ResponseEntity.ok(
                farmService.getFarmsByFarmerId(farmerId)
        );
    }

    // ADMIN only
    @PutMapping("/{id}")
    public ResponseEntity<Farm> updateFarm(
            @PathVariable Long id,
            @RequestBody Farm farm,
            @RequestHeader("X-Authenticated-Role") String role) {

        requireAdmin(role);

        return ResponseEntity.ok(
                farmService.updateFarm(id, farm)
        );
    }

    // ADMIN only
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteFarm(
            @PathVariable Long id,
            @RequestHeader("X-Authenticated-Role") String role) {

        requireAdmin(role);

        farmService.deleteFarm(id);

        return ResponseEntity.ok("Farm deleted successfully");
    }

    private boolean isAdmin(String role) {
        return "ADMIN".equalsIgnoreCase(role);
    }

    private void requireAdmin(String role) {
        if (!isAdmin(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin access required"
            );
        }
    }

    private void requireFarmer(String role) {
        if (!"FARMER".equalsIgnoreCase(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid user role"
            );
        }
    }
}
