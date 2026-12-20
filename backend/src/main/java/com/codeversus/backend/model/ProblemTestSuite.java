package com.codeversus.backend.model;

import java.time.Instant;

import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.enums.SuiteStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "problem_test_suites")
public class ProblemTestSuite {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private Long problemId;
	private int version;
	@Enumerated(EnumType.STRING)
	private SuiteStatus status;
	private int timeLimitMs;
	private int memoryLimitMb;
	
	@Enumerated(EnumType.STRING)
	private ComparisonMode comparisonMode;
	
	@Column(insertable = false, updatable = false)
	private Instant createdAt;
	
	protected ProblemTestSuite() {
		
	}

	public ProblemTestSuite(Long id, Long problemId, int version, SuiteStatus status, int timeLimitMs,
			int memoryLimitMb, ComparisonMode comparisonMode, Instant createdAt) {
		this.id = id;
		this.problemId = problemId;
		this.version = version;
		this.status = status;
		this.timeLimitMs = timeLimitMs;
		this.memoryLimitMb = memoryLimitMb;
		this.comparisonMode = comparisonMode;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Long getProblemId() {
		return problemId;
	}

	public int getVersion() {
		return version;
	}

	public SuiteStatus getStatus() {
		return status;
	}

	public int getTimeLimitMs() {
		return timeLimitMs;
	}

	public int getMemoryLimitMb() {
		return memoryLimitMb;
	}

	public ComparisonMode getComparisonMode() {
		return comparisonMode;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
	
	
	
	

}
