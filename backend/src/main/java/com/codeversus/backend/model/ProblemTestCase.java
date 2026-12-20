package com.codeversus.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "problem_test_cases")
public class ProblemTestCase {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	
	private Long suiteId;
	private int caseNumber;
	private String inputData;
	private String expectedOutput;
	
	@Column(name = "is_sample")
	private boolean sample;
	
	protected ProblemTestCase() {
		
	}

	public ProblemTestCase(Long id, Long suiteId, int caseNumber, String inputData, String expectedOutput,
			boolean sample) {
		this.id = id;
		this.suiteId = suiteId;
		this.caseNumber = caseNumber;
		this.inputData = inputData;
		this.expectedOutput = expectedOutput;
		this.sample = sample;
	}

	public Long getId() {
		return id;
	}

	public Long getSuiteId() {
		return suiteId;
	}

	public int getCaseNumber() {
		return caseNumber;
	}

	public String getInputData() {
		return inputData;
	}

	public String getExpectedOutput() {
		return expectedOutput;
	}

	public boolean isSample() {
		return sample;
	}
	
	
	
	

}
