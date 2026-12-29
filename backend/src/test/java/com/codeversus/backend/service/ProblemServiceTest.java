package com.codeversus.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.exception.ProblemNotFoundException;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemDetail;
import com.codeversus.backend.model.ProblemDetail.Sample;
import com.codeversus.backend.model.ProblemTestCase;
import com.codeversus.backend.model.ProblemTestSuite;
import com.codeversus.backend.repository.ProblemRepository;
import com.codeversus.backend.repository.ProblemTestCaseRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;

@ExtendWith(MockitoExtension.class)
class ProblemServiceTest {

    @Mock
    private ProblemRepository repository;

    @Mock
    private ProblemTestSuiteRepository suites;

    @Mock
    private ProblemTestCaseRepository cases;

    @InjectMocks
    private ProblemService service;

    @Test
    void getProblems_withoutDifficulty_returnsAllEnabledProblems() {
        List<Problem> enabled = List.of(
                problem(1L, Difficulty.EASY),
                problem(2L, Difficulty.HARD));
        given(repository.findByEnabledTrue()).willReturn(enabled);

        List<Problem> result = service.getProblems(null);

        assertThat(result).hasSize(2);
        verify(repository).findByEnabledTrue();
        verifyNoInteractions(suites, cases);
    }

    @Test
    void getProblems_withDifficulty_filtersByDifficulty() {
        List<Problem> easy = List.of(problem(1L, Difficulty.EASY));
        given(repository.findByDifficultyAndEnabledTrue(Difficulty.EASY)).willReturn(easy);

        List<Problem> result = service.getProblems(Difficulty.EASY);

        assertThat(result).containsExactlyElementsOf(easy);
        verify(repository).findByDifficultyAndEnabledTrue(Difficulty.EASY);
    }

    @Test
    void getProblemById_withoutActiveSuite_returnsProblemWithEmptySamples() {
        Problem problem = problem(1L, Difficulty.EASY);
        given(repository.findProblemByIdAndEnabledTrue(1L)).willReturn(Optional.of(problem));
        given(suites.findByProblemIdAndStatus(1L, SuiteStatus.ACTIVE)).willReturn(Optional.empty());

        ProblemDetail result = service.getProblemById(1L);

        assertThat(result.problem()).isSameAs(problem);
        assertThat(result.samples()).isEmpty();
        verifyNoInteractions(cases);
    }

    @Test
    void getProblemById_filtersOutNonSamplesEvenIfReturnedByTheRepository() {
        ProblemTestSuite suite = mock(ProblemTestSuite.class);
        given(suite.getId()).willReturn(7L);
        given(repository.findProblemByIdAndEnabledTrue(1L)).willReturn(Optional.of(problem(1L, Difficulty.EASY)));
        given(suites.findByProblemIdAndStatus(1L, SuiteStatus.ACTIVE)).willReturn(Optional.of(suite));
        given(cases.findBySuiteIdAndSampleTrueOrderByCaseNumberAsc(7L)).willReturn(List.of(
                new ProblemTestCase(7L, 1, "public input", "public output", true),
                new ProblemTestCase(7L, 2, "hidden input", "hidden output", false)));

        ProblemDetail result = service.getProblemById(1L);

        assertThat(result.samples()).containsExactly(new Sample("public input", "public output"));
    }

    @Test
    void getProblemById_whenMissingOrDisabled_throwsProblemNotFoundException() {
        given(repository.findProblemByIdAndEnabledTrue(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProblemById(99L))
                .isInstanceOf(ProblemNotFoundException.class)
                .hasMessageContaining("99");
        verifyNoInteractions(suites, cases);
    }

    private Problem problem(Long id, Difficulty difficulty) {
        return new Problem(id, "Title " + id, "slug-" + id, difficulty,
                List.of("array"), "CODEVERSUS", null, true);
    }
}
