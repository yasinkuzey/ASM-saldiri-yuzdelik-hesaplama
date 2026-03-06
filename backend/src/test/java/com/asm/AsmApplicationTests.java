package com.asm;

import com.asm.entity.Domain;
import com.asm.entity.Finding;
import com.asm.service.DiffEngine;
import com.asm.service.ScoreCalculator;
import com.asm.dto.Dtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AsmApplicationTests {

    @Autowired
    private ScoreCalculator scoreCalculator;

    @Autowired
    private DiffEngine diffEngine;

    // -------------------------------------------------------
    // 1. Score: no findings -> 100
    // -------------------------------------------------------
    @Test
    void score_noFindings_returns100() {
        int score = scoreCalculator.calculate(Domain.Classification.EXTERNAL, Collections.emptyList());
        assertThat(score).isEqualTo(100);
    }

    // -------------------------------------------------------
    // 2. Score: one CRITICAL -> 75
    // -------------------------------------------------------
    @Test
    void score_oneCritical_returns75() {
        Finding f = new Finding();
        f.setSeverity(Finding.Severity.CRITICAL);
        int score = scoreCalculator.calculate(Domain.Classification.EXTERNAL, List.of(f));
        assertThat(score).isEqualTo(75);
    }

    // -------------------------------------------------------
    // 3. Score: floor at 0
    // -------------------------------------------------------
    @Test
    void score_manyFindings_floorsAtZero() {
        Finding c1 = new Finding(); c1.setSeverity(Finding.Severity.CRITICAL);
        Finding c2 = new Finding(); c2.setSeverity(Finding.Severity.CRITICAL);
        Finding c3 = new Finding(); c3.setSeverity(Finding.Severity.CRITICAL);
        Finding c4 = new Finding(); c4.setSeverity(Finding.Severity.CRITICAL);
        Finding c5 = new Finding(); c5.setSeverity(Finding.Severity.CRITICAL);
        // 5 x CRITICAL = -125, floor to 0
        int score = scoreCalculator.calculate(Domain.Classification.EXTERNAL, List.of(c1, c2, c3, c4, c5));
        assertThat(score).isEqualTo(0);
    }

    // -------------------------------------------------------
    // 4. Score: mixed severities
    // -------------------------------------------------------
    @Test
    void score_mixedSeverities() {
        // 1 HIGH(-10) + 1 MEDIUM(-4) + 1 LOW(-1) = 85
        Finding h = new Finding(); h.setSeverity(Finding.Severity.HIGH);
        Finding m = new Finding(); m.setSeverity(Finding.Severity.MEDIUM);
        Finding l = new Finding(); l.setSeverity(Finding.Severity.LOW);
        int score = scoreCalculator.calculate(Domain.Classification.EXTERNAL, List.of(h, m, l));
        assertThat(score).isEqualTo(85);
    }

    // -------------------------------------------------------
    // 5. Diff: new finding detected
    // -------------------------------------------------------
    @Test
    void diff_newFindingDetected() {
        Finding prev = new Finding(); prev.setFindingType("MISSING_HSTS");
        Finding curr1 = new Finding(); curr1.setFindingType("MISSING_HSTS");
        Finding curr2 = new Finding(); curr2.setFindingType("MISSING_CSP");

        Dtos.DiffSummary diff = diffEngine.compute(List.of(prev), List.of(curr1, curr2));
        assertThat(diff.getNewFindings()).containsExactly("MISSING_CSP");
        assertThat(diff.getResolvedFindings()).isEmpty();
    }

    // -------------------------------------------------------
    // 6. Diff: resolved finding detected
    // -------------------------------------------------------
    @Test
    void diff_resolvedFindingDetected() {
        Finding prev1 = new Finding(); prev1.setFindingType("MISSING_HSTS");
        Finding prev2 = new Finding(); prev2.setFindingType("MISSING_CSP");
        Finding curr = new Finding(); curr.setFindingType("MISSING_HSTS");

        Dtos.DiffSummary diff = diffEngine.compute(List.of(prev1, prev2), List.of(curr));
        assertThat(diff.getResolvedFindings()).containsExactly("MISSING_CSP");
        assertThat(diff.getNewFindings()).isEmpty();
    }

    // -------------------------------------------------------
    // 7. Diff: no change
    // -------------------------------------------------------
    @Test
    void diff_noChange() {
        Finding f1 = new Finding(); f1.setFindingType("MISSING_HSTS");
        Finding f2 = new Finding(); f2.setFindingType("MISSING_HSTS");

        Dtos.DiffSummary diff = diffEngine.compute(List.of(f1), List.of(f2));
        assertThat(diff.getNewFindings()).isEmpty();
        assertThat(diff.getResolvedFindings()).isEmpty();
    }

    // -------------------------------------------------------
    // 8. Diff: first scan (no previous) - all are "new"
    // -------------------------------------------------------
    @Test
    void diff_firstScan_allFindingsAreNew() {
        Finding f = new Finding(); f.setFindingType("MISSING_HSTS");
        Dtos.DiffSummary diff = diffEngine.compute(Collections.emptyList(), List.of(f));
        assertThat(diff.getNewFindings()).containsExactly("MISSING_HSTS");
    }
}
