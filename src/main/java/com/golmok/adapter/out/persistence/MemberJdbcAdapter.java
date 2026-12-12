package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.MemberRepositoryPort;
import com.golmok.domain.model.member.Member;
import com.golmok.domain.model.member.MemberRole;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class MemberJdbcAdapter implements MemberRepositoryPort {

  private static final String COLUMNS = "id, kakao_id, role, created_at, last_login_at";

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  public Member create(MemberRole role) {
    return jdbc.queryForObject(
        "INSERT INTO member (role) VALUES (:role) RETURNING " + COLUMNS,
        Map.of("role", role.name()),
        MemberJdbcAdapter::map);
  }

  @Override
  public Optional<Member> findById(long id) {
    return jdbc
        .query("SELECT " + COLUMNS + " FROM member WHERE id = :id", Map.of("id", id), MemberJdbcAdapter::map)
        .stream()
        .findFirst();
  }

  @Override
  public void updateRole(long id, MemberRole role) {
    jdbc.update(
        "UPDATE member SET role = :role WHERE id = :id", Map.of("id", id, "role", role.name()));
  }

  private static Member map(ResultSet rs, int rowNum) throws SQLException {
    Timestamp lastLogin = rs.getTimestamp("last_login_at");
    return new Member(
        rs.getLong("id"),
        rs.getString("kakao_id"),
        MemberRole.valueOf(rs.getString("role")),
        rs.getTimestamp("created_at").toInstant(),
        lastLogin == null ? null : lastLogin.toInstant());
  }
}
