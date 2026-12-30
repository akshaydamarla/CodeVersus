package com.codeversus.backend.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.codeversus.backend.model.Duel;
import com.codeversus.backend.model.ProblemTestSuite;

@Repository
public class DuelRepository {
	private final JdbcTemplate db;

	public DuelRepository(JdbcTemplate db) {
		this.db = db;
	}

	public void create(UUID id, String host, String invitation, Instant expires, ProblemTestSuite suite,
			int durationSeconds) {
		db.update("""
				insert into duels (id, host_hash, invitation_hash, expires_at, problem_id, suite_version, duration_seconds)
				values (?, ?, ?, ?, ?, ?, ?)
				""", id, host, invitation, Timestamp.from(expires), suite.getProblemId(), suite.getVersion(), durationSeconds);
	}

	public boolean reserve(UUID id, String player) {
		return db.update("insert into active_duel_seats values (?, ?) on conflict do nothing", player, id) == 1;
	}

	public Optional<UUID> active(String player) {
		return db.queryForList("select duel_id from active_duel_seats where player_hash = ?", UUID.class, player)
				.stream().findFirst();
	}

	public Optional<Duel> lock(UUID id) {
		return db.query("select * from duels where id = ? for update", this::read, id).stream().findFirst();
	}

	public Optional<Duel> lockInvitation(String hash) {
		return db.query("select * from duels where invitation_hash = ? for update", this::read, hash)
				.stream().findFirst();
	}

	public void join(UUID id, String guest) {
		db.update("update duels set guest_hash = ?, invitation_hash = null where id = ?", guest, id);
	}

	public void ready(UUID id, boolean host, boolean guest, Instant start) {
		db.update("update duels set host_ready = ?, guest_ready = ?, starts_at = ? where id = ?",
				host, guest, start == null ? null : Timestamp.from(start), id);
	}

	public void finish(UUID id, String outcome, Integer winner) {
		if (db.update("""
				update duels set outcome = ?, winner = ?, invitation_hash = null
				where id = ? and outcome is null
				""", outcome, winner, id) == 1) {
			db.update("delete from active_duel_seats where duel_id = ?", id);
		}
	}

	private Duel read(ResultSet rs, int row) throws SQLException {
		var start = rs.getTimestamp("starts_at");
		return new Duel(rs.getObject("id", UUID.class), rs.getString("host_hash"), rs.getString("guest_hash"),
				rs.getLong("problem_id"), rs.getInt("suite_version"), rs.getTimestamp("expires_at").toInstant(),
				rs.getBoolean("host_ready"), rs.getBoolean("guest_ready"), start == null ? null : start.toInstant(),
				rs.getInt("duration_seconds"), rs.getString("outcome"), rs.getObject("winner", Integer.class));
	}
}
