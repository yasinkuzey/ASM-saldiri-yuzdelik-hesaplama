package com.asm.service;

import com.asm.dto.Dtos;
import com.asm.entity.Finding;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Diff engine: compares current scan findings with previous scan findings.
 * Returns:
 *  - newFindings: finding_types that appear in current but NOT in previous
 *  - resolvedFindings: finding_types that appeared in previous but NOT in current
 */
@Service
public class DiffEngine {

    public Dtos.DiffSummary compute(List<Finding> previous, List<Finding> current) {
        Set<String> previousTypes = previous.stream()
            .map(Finding::getFindingType)
            .collect(Collectors.toSet());

        Set<String> currentTypes = current.stream()
            .map(Finding::getFindingType)
            .collect(Collectors.toSet());

        List<String> newFindings = currentTypes.stream()
            .filter(t -> !previousTypes.contains(t))
            .sorted()
            .collect(Collectors.toList());

        List<String> resolvedFindings = previousTypes.stream()
            .filter(t -> !currentTypes.contains(t))
            .sorted()
            .collect(Collectors.toList());

        return Dtos.DiffSummary.builder()
            .newFindings(newFindings)
            .resolvedFindings(resolvedFindings)
            .build();
    }
}
