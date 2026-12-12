package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.MeResponse;
import com.golmok.application.port.in.GetCurrentMemberUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
