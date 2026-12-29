package com.codeversus.backend.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.codeversus.backend.judge.JavaJudge.Verdict;

@Repository
public class ReceiptRepository {
	public record Receipt(int seat, UUID requestId, String verdict) {}

	private final JdbcTemplate db;

	public ReceiptRepository(JdbcTemplate db) {
		this.db = db;
	}

	public List<Receipt> ordered(UUID id) {
		return db.query("""
				select seat, request_id, verdict from duel_receipts where duel_id = ? order by sequence
				""", (rs, row) -> new Receipt(rs.getInt(1), rs.getObject(2, UUID.class), rs.getString(3)), id);
	}

	public void insert(UUID duel, int seat, UUID request, Instant now) {
		db.update("insert into duel_receipts(duel_id,seat,request_id,received_at) values (?,?,?,?)",
				duel, seat, request, Timestamp.from(now));
	}

	public void complete(UUID duel, int seat, UUID request, Verdict verdict) {
		db.update("""
				update duel_receipts set verdict = ?
				where duel_id = ? and seat = ? and request_id = ? and verdict is null
				""", verdict.name(), duel, seat, request);
	}

	public void expireStalled(UUID id, Instant cutoff) {
		db.update("""
				update duel_receipts set verdict = 'INFRASTRUCTURE_ERROR'
				where duel_id = ? and received_at <= ? and verdict is null
				""", id, Timestamp.from(cutoff));
	}
}
