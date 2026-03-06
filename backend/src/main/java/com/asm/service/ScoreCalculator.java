package com.asm.service;
 
import com.asm.entity.Domain;
import com.asm.entity.Finding;
import org.springframework.stereotype.Service;
import java.util.List;
 
/**
 * Scoring logic:
 * Start at 100.
 * CRITICAL finding: -25
 * HIGH:             -10
 * MEDIUM:           -4
 * LOW:              -1
 * 
 * Weights based on Asset Classification:
 * PRODUCTION: x1.5 impact
 * STAGING:    x1.0 impact
 * EXTERNAL:   x1.0 impact
 * INTERNAL:   x0.7 impact
 * 
 * Score floored at 0.
 */
@Service
public class ScoreCalculator {
 
    public int calculate(Domain.Classification classification, List<Finding> findings) {
        double penalty = 0;
        for (Finding f : findings) {
            // Special handling for scanner-related issues to avoid massive score drops
            String type = f.getFindingType();
            
            int base = switch (f.getSeverity()) {
                case CRITICAL -> {
                    // If it's just connectivity, treat as HIGH
                    if ("HOST_UNREACHABLE".equals(type)) yield 10;
                    yield 25;
                }
                case HIGH     -> 10;
                case MEDIUM   -> 4;
                case LOW      -> 1;
            };
            
            double weight = switch (classification) {
                case PRODUCTION -> 1.5;
                case STAGING    -> 1.0;
                case INTERNAL   -> 0.7;
                case EXTERNAL   -> 1.0;
            };
            
            penalty += base * weight;
        }
        return (int) Math.max(0, 100 - penalty);
    }
}
