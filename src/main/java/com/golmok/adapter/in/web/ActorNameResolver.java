package com.golmok.adapter.in.web;

import com.golmok.application.port.in.GetCouncilNamesUseCase;
import com.golmok.domain.model.JournalEntry;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ActorNameResolver {

  private final GetCouncilNamesUseCase councilNames;

  Map<String, String> namesOf(Collection<JournalEntry> entries) {
    return councilNames.displayNames(
        entries.stream()
            .flatMap(entry -> Stream.of(entry.getRecordedBy(), entry.getApprovedBy()))
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(TreeSet::new)));
  }

  Map<String, String> namesOf(JournalEntry entry) {
    return namesOf(List.of(entry));
  }
}
