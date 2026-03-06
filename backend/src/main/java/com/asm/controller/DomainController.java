package com.asm.controller;

import com.asm.dto.Dtos;
import com.asm.service.DomainService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/domains")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DomainController {

    private final DomainService domainService;

    @PostMapping
    public ResponseEntity<Dtos.DomainResponse> addDomain(@Valid @RequestBody Dtos.AddDomainRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(domainService.addDomain(request));
    }

    @GetMapping
    public ResponseEntity<List<Dtos.DomainResponse>> listDomains() {
        return ResponseEntity.ok(domainService.listDomains());
    }
}
