package com.golmok.domain.model;

public enum ApprovalStatus {
  PENDING,
  APPROVED,
  REJECTED;

  public boolean canTransitionTo(ApprovalStatus target) {
    return this == PENDING && (target == APPROVED || target == REJECTED);
  }
}
