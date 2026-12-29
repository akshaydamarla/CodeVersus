package com.codeversus.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.model.ProblemTestSuite;

public interface ProblemTestSuiteRepository extends JpaRepository<ProblemTestSuite, Long>
{
	Optional<ProblemTestSuite> findByProblemIdAndStatus(Long problemId, SuiteStatus status);
	
	Optional<ProblemTestSuite> findByProblemIdAndVersion(Long problemId, int version);

	// Keep the public catalog independent of match eligibility. Reject a partially
	// authored suite even if it also contains a valid example and a private case.
	@Query(value = """
			select s.* from problem_test_suites s
			join problems p on p.id = s.problem_id
			join problem_test_cases c on c.suite_id = s.id
			where p.enabled and p.difficulty = :difficulty
			  and p.statement_markdown ~ '[^[:space:]]' and s.status = 'ACTIVE'
			group by s.id
			having bool_or(c.is_sample) and bool_or(not c.is_sample)
			   and bool_and(c.input_data ~ '[^[:space:]]' and c.expected_output ~ '[^[:space:]]')
			order by s.id
			""", nativeQuery = true)
	List<ProblemTestSuite> findPlayable(String difficulty);
}
