package com.codeversus.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.model.ProblemTestSuite;

public interface ProblemTestSuiteRepository extends JpaRepository<ProblemTestSuite, Long>
{
	Optional<ProblemTestSuite> findByProblemIdAndStatus(Long problemId, SuiteStatus status);
	
	Optional<ProblemTestSuite> findByProblemIdAndVersion(Long problemId, int version);
}
