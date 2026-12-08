package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.EntrySide;

interface AccountSideSum {

  Account getAccount();

  EntrySide getSide();

  Long getTotal();
}
