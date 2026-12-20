package com.codeversus.backend.repository;


import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeversus.backend.model.ProblemTestCase;

public interface ProblemTestCaseRepository extends JpaRepository<ProblemTestCase, Long>{
	List<ProblemTestCase> findBySuiteIdOrderByCaseNumberAsc(Long suiteId);
	
	List<ProblemTestCase> findBySuiteIdAndSampleTrueOrderByCaseNumberAsc(Long suiteId);

}
