package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.MeResponse;
import com.golmok.application.port.in.GetCurrentMemberUseCase;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "me")
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

  private final GetCurrentMemberUseCase currentMember;

  @GetMapping
  public MeResponse me() {
    return MeResponse.from(currentMember.me());
  }
}
