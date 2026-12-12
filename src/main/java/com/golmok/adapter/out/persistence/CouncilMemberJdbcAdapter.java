package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.CouncilMemberRepositoryPort;
import com.golmok.domain.exception.CouncilCodeTakenException;
import com.golmok.domain.model.member.CouncilMember;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class CouncilMemberJdbcAdapter implements CouncilMemberRepositoryPort {

  private static final String COLUMNS = "member_id, public_code, display_name, active";

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  public Optional<CouncilMember> findByCode(String publicCode) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM council_member WHERE public_code = :code",
            Map.of("code", publicCode),
            CouncilMemberJdbcAdapter::map)
        .stream()
        .findFirst();
  }

  @Override
  public Optional<CouncilMember> findByMemberId(long memberId) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM council_member WHERE member_id = :memberId",
            Map.of("memberId", memberId),
            CouncilMemberJdbcAdapter::map)
        .stream()
        .findFirst();
  }

  @Override
  public void insert(CouncilMember councilMember) {
    Map<String, Object> params = new HashMap<>();
    params.put("memberId", councilMember.memberId());
    params.put("code", councilMember.publicCode());
    params.put("name", councilMember.displayName());
    params.put("active", councilMember.active());
    try {
      jdbc.update(
          "INSERT INTO council_member (member_id, public_code, display_name, active) "
              + "VALUES (:memberId, :code, :name, :active)",
          params);
    } catch (DuplicateKeyException e) {
      throw new CouncilCodeTakenException("이미 쓰였던 공개 코드이거나 이미 위원인 회원입니다: " + councilMember.publicCode());
    }
  }

  @Override
  public void updateActive(String publicCode, boolean active) {
    jdbc.update(
        "UPDATE council_member SET active = :active, updated_at = now() WHERE public_code = :code",
        Map.of("code", publicCode, "active", active));
  }

  @Override
  public Map<String, String> displayNames(Collection<String> publicCodes) {
    Map<String, String> names = new LinkedHashMap<>();
    jdbc.query(
        "SELECT public_code, display_name FROM council_member WHERE public_code IN (:codes) "
            + "ORDER BY public_code",
        Map.of("codes", publicCodes),
        (ResultSet rs) -> {
          names.put(rs.getString("public_code"), rs.getString("display_name"));
        });
    return names;
  }

  private static CouncilMember map(ResultSet rs, int rowNum) throws SQLException {
    long memberId = rs.getLong("member_id");
    return new CouncilMember(
        rs.wasNull() ? null : memberId,
        rs.getString("public_code"),
        rs.getString("display_name"),
        rs.getBoolean("active"));
  }
}
