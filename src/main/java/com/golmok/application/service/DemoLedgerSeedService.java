package com.golmok.application.service;

import com.golmok.application.port.in.DecideApprovalUseCase;
import com.golmok.application.port.in.GetCouncilNamesUseCase;
import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.application.port.in.RequestExpenseUseCase;
import com.golmok.application.port.in.RequestExpenseUseCase.RequestExpenseCommand;
import com.golmok.application.port.in.RequestReversalUseCase;
import com.golmok.application.port.in.SeedDemoLedgerUseCase;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.LedgerCalendar;
import com.golmok.domain.model.Money;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemoLedgerSeedService implements SeedDemoLedgerUseCase {

  public static final String DRAFTER = "council-01";
  public static final String APPROVER = "council-02";

  static final List<YearMonth> MONTHS =
      List.of(
          YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12));
  static final List<Long> ALLEYS = List.of(1L, 2L);

  private final RecordDepositUseCase recordDepositUseCase;
  private final RequestExpenseUseCase requestExpenseUseCase;
  private final RequestReversalUseCase requestReversalUseCase;
  private final DecideApprovalUseCase decideApprovalUseCase;
  private final ChainTailPort chainTailPort;
  private final GetCouncilNamesUseCase councilNames;
  private final Clock clock;

  record Deposit(int day, Account account, long amount, String memo) {}

  record Expense(int day, Account account, long amount, String memo) {}

  @Override
  public SeedResult seed() {
    if (chainTailPort.read().lastSeq() > 0) {
      log.info("장부에 전표가 있어 데모 시드를 건너뜁니다.");
      return new SeedResult(true, 0, 0, 0);
    }
    if (councilNames.displayNames(List.of(DRAFTER, APPROVER)).size() < 2) {
      throw new IllegalStateException("데모 시드에 필요한 협의체 위원 council-01, council-02가 등록되지 않았습니다.");
    }
    LocalDate today = LocalDate.now(clock.withZone(LedgerCalendar.ZONE));
    int deposits = 0;
    int expenses = 0;
    int reversals = 0;
    for (int monthIndex = 0; monthIndex < MONTHS.size(); monthIndex++) {
      YearMonth month = MONTHS.get(monthIndex);
      for (long alleyId : ALLEYS) {
        for (Deposit deposit : deposits(alleyId, monthIndex)) {
          LocalDate date = month.atDay(deposit.day());
          if (date.isAfter(today)) {
            continue;
          }
          recordDepositUseCase.recordDeposit(
              new RecordDepositCommand(
                  alleyId,
                  deposit.account(),
                  Money.won(deposit.amount()),
                  "%d월 %s".formatted(month.getMonthValue(), deposit.memo()),
                  null,
                  date,
                  DRAFTER));
          deposits++;
        }
        for (Expense expense : expenses(alleyId, monthIndex)) {
          LocalDate date = month.atDay(expense.day());
          if (date.isAfter(today)) {
            continue;
          }
          JournalEntry entry = spend(alleyId, expense, date);
          expenses++;
          if (alleyId == 1L && monthIndex == 1 && expense.account() == Account.CLEANING) {
            long requestId =
                requestReversalUseCase
                    .requestReversal(
                        entry.getSeq(), "금액 오기입: 180,000원을 1,800,000원으로 기록", DRAFTER)
                    .getId();
            decideApprovalUseCase.approve(requestId, APPROVER);
            reversals++;
            spend(
                alleyId,
                new Expense(expense.day(), Account.CLEANING, 180_000L, "골목 야간 청소 (금액 정정)"),
                date);
            expenses++;
          }
        }
      }
    }
    log.info("데모 시드 완료 deposits={} expenses={} reversals={}", deposits, expenses, reversals);
    return new SeedResult(false, deposits, expenses, reversals);
  }

  private JournalEntry spend(long alleyId, Expense expense, LocalDate date) {
    long requestId =
        requestExpenseUseCase
            .requestExpense(
                new RequestExpenseCommand(
                    alleyId,
                    expense.account(),
                    Money.won(expense.amount()),
                    expense.memo(),
                    null,
                    date,
                    DRAFTER))
            .getId();
    return decideApprovalUseCase.approve(requestId, APPROVER).entry();
  }

  static List<Deposit> deposits(long alleyId, int monthIndex) {
    long merchant = (alleyId == 1L ? 300_000L : 360_000L) + monthIndex * 20_000L;
    long bank = alleyId == 1L ? 500_000L : 450_000L;
    long seoul = (alleyId == 1L ? 300_000L : 360_000L) + monthIndex * 20_000L;
    return List.of(
        new Deposit(3, Account.MERCHANT_CONTRIBUTION, merchant, "상인 분담금"),
        new Deposit(5, Account.FINANCIAL_INSTITUTION_CONTRIBUTION, bank, "금융기관 출연금"),
        new Deposit(8, Account.SEOUL_MATCHING, seoul, "서울시 매칭"));
  }

  static List<Expense> expenses(long alleyId, int monthIndex) {
    boolean first = alleyId == 1L;
    return switch (monthIndex) {
      case 0 ->
          List.of(new Expense(20, Account.CLEANING, first ? 160_000L : 150_000L, "골목 야간 청소"));
      case 1 ->
          List.of(
              new Expense(
                  14, Account.OPEN_RESTROOM, first ? 220_000L : 240_000L, "개방화장실 운영 지원"),
              new Expense(
                  21, Account.CLEANING, first ? 1_800_000L : 170_000L, "골목 야간 청소"));
      case 2 ->
          List.of(
              new Expense(
                  10, Account.OPEN_RESTROOM, first ? 220_000L : 240_000L, "개방화장실 운영 지원"),
              new Expense(18, Account.CLEANING, first ? 180_000L : 170_000L, "골목 야간 청소"),
              new Expense(
                  25, Account.SOUNDPROOFING, first ? 650_000L : 820_000L, "주점 출입문 방음재 설치"));
      default ->
          List.of(new Expense(9, Account.CLEANING, first ? 180_000L : 170_000L, "골목 야간 청소"));
    };
  }
}
