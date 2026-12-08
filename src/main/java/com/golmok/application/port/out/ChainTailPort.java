package com.golmok.application.port.out;

import com.golmok.domain.model.ChainTail;

public interface ChainTailPort {

  ChainTail lockForAppend();

  ChainTail read();

  void advance(ChainTail tail);
}
