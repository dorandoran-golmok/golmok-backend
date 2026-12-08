package com.golmok.adapter.out.persistence;

import java.time.LocalDate;

interface AlleyEntryStats {

  Long getEntryCount();

  LocalDate getLastTransactedOn();
}
