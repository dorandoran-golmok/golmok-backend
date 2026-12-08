package com.golmok.application.port.out;

import java.util.List;

public interface AlleyQueryPort {

  boolean exists(long alleyId);

  List<AlleySummary> findAll();

  record AlleySummary(long id, String name) {}
}
