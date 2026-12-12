package com.golmok.adapter.in.cli;

import com.golmok.application.port.in.ManageCouncilUseCase;
import com.golmok.domain.exception.DomainException;
import com.golmok.domain.model.member.CouncilMember;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("admin-cli")
public class CouncilAdminRunner implements ApplicationRunner, ExitCodeGenerator {

  static final String GRANT = "grant-council";
  static final String REVOKE = "revoke-council";

  private final ManageCouncilUseCase manageCouncil;
  private int exitCode;

  public CouncilAdminRunner(ManageCouncilUseCase manageCouncil) {
    this.manageCouncil = manageCouncil;
  }

  @Override
  public void run(ApplicationArguments args) {
    exitCode = execute(args);
  }

  public int execute(ApplicationArguments args) {
    boolean grant = args.containsOption(GRANT);
    boolean revoke = args.containsOption(REVOKE);
    if (grant == revoke) {
      log.error("--{} 또는 --{} 중 하나만 지정하세요.", GRANT, REVOKE);
      return 2;
    }
    try {
      if (grant) {
        String memberId = single(args, "member-id");
        String code = single(args, "code");
        String name = single(args, "name");
        if (memberId == null || code == null || name == null) {
          log.error("--{} 에는 --member-id, --code, --name 이 모두 필요합니다.", GRANT);
          return 2;
        }
        CouncilMember granted = manageCouncil.grant(Long.parseLong(memberId.trim()), code.trim(), name);
        log.info("지정 완료 memberId={} code={} name={}", granted.memberId(), granted.publicCode(), granted.displayName());
      } else {
        String code = single(args, "code");
        if (code == null) {
          log.error("--{} 에는 --code 가 필요합니다.", REVOKE);
          return 2;
        }
        CouncilMember revoked = manageCouncil.revoke(code.trim());
        log.info("해임 완료 code={}", revoked.publicCode());
      }
      return 0;
    } catch (NumberFormatException e) {
      log.error("--member-id 는 숫자여야 합니다.");
      return 2;
    } catch (DomainException e) {
      log.error("{}: {}", e.getCode(), e.getMessage());
      return 1;
    }
  }

  private static String single(ApplicationArguments args, String name) {
    List<String> values = args.getOptionValues(name);
    if (values == null || values.size() != 1 || values.get(0).isBlank()) {
      return null;
    }
    return values.get(0);
  }

  @Override
  public int getExitCode() {
    return exitCode;
  }
}
