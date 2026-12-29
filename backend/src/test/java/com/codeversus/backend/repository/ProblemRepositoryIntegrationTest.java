package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.model.Problem;

import jakarta.persistence.EntityManager;

@SpringBootTest
@Transactional
public class ProblemRepositoryIntegrationTest {
	
	@Autowired
	private ProblemRepository repository;
	
	@Autowired
	private EntityManager entityManager;
	
	private Problem newProblem (String slug, Difficulty diff, boolean enabled) {
		return new Problem(null, "Titlle "+slug,slug,diff,List.of("array","hash-map"),"CODEVERSUS",null,enabled);
	}
	
	@Test
	void findBySlug_readsSeededPairStatement() {
		Problem problem = repository.findBySlug("pair-with-target-sum").orElseThrow();

		assertThat(problem.getStatementMarkdown())
				.isNotBlank()
				.contains("## Input", "## Output", "## Constraints", "i < j");
	}

	@Test
	void findByEnabledTrue_excludesDisabledProblems() {
		repository.save(newProblem("it-enabled", Difficulty.EASY, true));
		repository.save(newProblem("it-disabled", Difficulty.EASY, false));
		
		List<String> slugs = repository.findByEnabledTrue().stream()
				.map(Problem::getSlug)
				.toList();
		
		assertThat(slugs).contains("it-enabled");
		assertThat(slugs).doesNotContain("it-disabled");
		
	}
	
	@Test
	void findByIdAndEnabledTrue_returnsEmptyForDisabledProblems() {
		 Problem enabled = repository.save(newProblem("it-enabled", Difficulty.MEDIUM, true));
	     Problem disabled = repository.save(newProblem("it-disabled", Difficulty.MEDIUM, false));
	     
	     assertThat(repository.findProblemByIdAndEnabledTrue(enabled.getId())).isPresent();
	     assertThat(repository.findProblemByIdAndEnabledTrue(disabled.getId())).isEmpty();

	}
	
	@Test
	void savedProblem_roundTripsTopicsAndDifficultyThroughDatabase() {
		Problem saved = repository.save(newProblem("it-roundtrip",Difficulty.HARD,true));
		entityManager.flush();
		entityManager.clear();
		
		Problem loaded = repository.findById(saved.getId()).orElseThrow();
		
		assertThat(loaded).isNotSameAs(saved);
		assertThat(loaded.getTopics()).containsExactly("array","hash-map");
		assertThat(loaded.getDifficulty()).isEqualTo(Difficulty.HARD);
		assertThat(loaded.getEnabled()).isTrue();
		
	}
	@Test
	void findByDifficultyAndEnabledTrue_filtersByDifficultyAndEnabled() {
		repository.save(newProblem("it-enabled-easy",Difficulty.EASY,true));
		repository.save(newProblem("it-disabled-easy", Difficulty.EASY ,false));
		repository.save(newProblem("it-enabled-hard",Difficulty.HARD,true));
		List<String> slugs = repository.findByDifficultyAndEnabledTrue(Difficulty.EASY).stream()
				.map(Problem::getSlug)
				.toList();
		assertThat(slugs).contains("it-enabled-easy");
		assertThat(slugs).doesNotContain("it-disabled-easy","it-enabled-hard");
	}
	
	

}
