package com.codeversus.backend.service;

import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.codeversus.backend.dto.DuelSnapshot;
import com.codeversus.backend.judge.JavaJudge;
import com.codeversus.backend.judge.JavaJudge.Verdict;
import com.codeversus.backend.judge.JudgeJobs;

@Service
public class SubmissionService {
	private final DuelService duels;
	private final JudgeJobs jobs;
	private final ObjectProvider<JavaJudge> worker;

	public SubmissionService(DuelService duels, JudgeJobs jobs, ObjectProvider<JavaJudge> worker) {
		this.duels = duels;
		this.jobs = jobs;
		this.worker = worker;
	}

	// No transaction or row lock is held while the worker runs.
	public DuelSnapshot submit(UUID id, String player, UUID request, String source) {
		var duel = duels.receive(id, player, request, source);
		if (duel == null) return duels.snapshot(id, player);
		Verdict verdict = Verdict.INFRASTRUCTURE_ERROR;
		try {
			var judge = worker.getIfAvailable();
			if (judge != null) {
				var job = jobs.prepare(request, duel.problemId(), duel.suiteVersion(), source);
				verdict = judge.evaluate(job);
			}
		} catch (RuntimeException ignored) {
			// Worker diagnostics could contain private streams. Only persist the safe verdict.
		}
		return duels.complete(id, player, request, verdict);
	}
}
