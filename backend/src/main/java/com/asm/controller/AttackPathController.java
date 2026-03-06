package com.asm.controller;

import com.asm.repository.graph.AssetNodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/attack-paths")
@RequiredArgsConstructor
public class AttackPathController {

    private final AssetNodeRepository assetNodeRepository;

    @GetMapping
    public List<Object> getAttackPaths() {
        return assetNodeRepository.findAttackPathsToInternal();
    }
}
